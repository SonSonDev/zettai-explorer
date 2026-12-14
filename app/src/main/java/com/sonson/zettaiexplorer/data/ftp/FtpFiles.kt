package com.sonson.zettaiexplorer.data.ftp

import com.sonson.zettaiexplorer.data.files.CreateFolderResult
import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.runBlocking
import org.apache.ftpserver.ftplet.FileSystemView
import org.apache.ftpserver.ftplet.FtpFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger

private const val TrashName = ".trash"
private const val PartSuffix = ".ftp.part"

/** A storage volume as a client sees it. */
data class FtpVolume(val name: String, val dir: File)

/**
 * What one connected client sees: the volume itself when there is one, else one folder per volume. The trash and the files
 * being received do not exist for it, nothing outside the volumes can be reached, and every change goes through
 * [FileOperations]. A received file is written under a hidden name and only takes its own on [commit].
 *
 * The server calls this from its own threads, hence the blocking bridge to the suspending operations.
 */
class FtpView(
    private val volumes: List<FtpVolume>,
    private val operations: FileOperations,
    private val readOnly: Boolean,
    private val onChanged: (List<String>) -> Unit,
) : FileSystemView {
    private var current = "/"
    private var pending: Pair<File, File>? = null

    /** The names of files received but that could not be put in place. */
    var failed = 0
        private set

    override fun getHomeDirectory(): FtpFile = node("/")

    override fun getWorkingDirectory(): FtpFile = node(current)

    override fun changeWorkingDirectory(dir: String): Boolean {
        val target = node(normalize(dir))
        if (!target.isDirectory) return false
        current = target.absolutePath
        return true
    }

    override fun getFile(file: String): FtpFile = node(normalize(file))

    override fun isRandomAccessible(): Boolean = true

    override fun dispose() = discard()

    /** The upload ended well: the received file takes its name. */
    fun commit() {
        val (part, target) = pending ?: return
        pending = null
        if (runBlocking { operations.commitReceived(part, target) }) {
            onChanged(listOf(target.path))
        } else {
            failed++
            part.delete()
        }
    }

    /** The upload failed or was never finished: nothing of it stays. */
    fun discard() {
        pending?.first?.delete()
        pending = null
    }

    /** The absolute virtual path of [path], which may be relative to the folder the client is in. */
    private fun normalize(path: String): String {
        val full = if (path.startsWith("/")) path else "$current/$path"
        val parts = ArrayDeque<String>()
        full.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts.addLast(part)
            }
        }
        return "/" + parts.joinToString("/")
    }

    private fun node(virtual: String): Node {
        val parts = virtual.split('/').filter { it.isNotEmpty() }
        val single = volumes.singleOrNull()
        if (single == null && parts.isEmpty()) return Node(virtual, null, null)
        val volume = single ?: volumes.firstOrNull { it.name == parts.first() } ?: return Node(virtual, null, null, missing = true)
        val below = if (single == null) parts.drop(1) else parts
        val file = below.fold(volume.dir) { dir, name -> File(dir, name) }
        // A link out of the volume, the trash and unfinished uploads are all treated as absent.
        val root = volume.dir.canonicalPath
        val canonical = file.canonicalPath
        val allowed = (canonical == root || canonical.startsWith(root + File.separator)) &&
            below.firstOrNull() != TrashName && below.none { it.startsWith(".") && it.endsWith(PartSuffix) }
        return Node(virtual, if (allowed) file else null, volume, missing = !allowed)
    }

    private inner class Node(
        private val virtual: String,
        /** Null for the list of volumes, and for what does not exist for a client. */
        private val file: File?,
        private val volume: FtpVolume?,
        private val missing: Boolean = false,
    ) : FtpFile {
        private val isList get() = file == null && !missing

        /** The list of volumes and the volumes themselves cannot be renamed, deleted or replaced. */
        private val isRoot get() = file == null || file.path == volume?.dir?.path

        override fun getAbsolutePath(): String = virtual
        override fun getName(): String = if (virtual == "/") "/" else virtual.substringAfterLast('/')
        override fun isHidden(): Boolean = file?.name?.startsWith(".") == true
        override fun isDirectory(): Boolean = isList || file?.isDirectory == true
        override fun isFile(): Boolean = file?.isFile == true
        override fun doesExist(): Boolean = isList || file?.exists() == true
        override fun isReadable(): Boolean = isList || file?.canRead() == true
        override fun isWritable(): Boolean = !readOnly && !isRoot
        override fun isRemovable(): Boolean = !readOnly && !isRoot
        override fun getOwnerName(): String = "user"
        override fun getGroupName(): String = "user"
        override fun getLinkCount(): Int = if (isDirectory) 3 else 1
        override fun getLastModified(): Long = file?.lastModified() ?: 0L
        override fun setLastModified(time: Long): Boolean = isWritable && file?.setLastModified(time) == true
        override fun getSize(): Long = if (file?.isFile == true) file.length() else 0L
        override fun getPhysicalFile(): Any? = file

        override fun mkdir(): Boolean {
            val target = file ?: return false
            val parent = target.parentFile ?: return false
            if (!isWritable) return false
            return runBlocking { operations.createFolder(parent, target.name) } is CreateFolderResult.Created
        }

        /** A file goes to the trash; a folder is only removed once empty, so it never takes content with it. */
        override fun delete(): Boolean {
            val target = file ?: return false
            if (!isRemovable) return false
            val done = if (target.isDirectory) {
                target.delete()
            } else {
                runBlocking { operations.delete(listOf(target.path)) }.isNotEmpty()
            }
            if (done) onChanged(listOf(target.path))
            return done
        }

        override fun move(destination: FtpFile): Boolean {
            val source = file ?: return false
            val target = (destination as? Node)?.file ?: return false
            if (!isRemovable || !destination.isWritable) return false
            return runBlocking { operations.move(source.path, target.path) }.also { if (it) onChanged(listOf(source.path, target.path)) }
        }

        override fun listFiles(): List<FtpFile> {
            if (isList) return volumes.map { node("/" + it.name) }
            val names = file?.list() ?: return emptyList()
            val prefix = if (virtual == "/") "" else virtual
            return names.sorted().map { node("$prefix/$it") }.filter { it.doesExist() }
        }

        override fun createOutputStream(offset: Long): OutputStream {
            val target = file ?: throw IOException("Not allowed")
            if (!isWritable || target.isDirectory) throw IOException("Not allowed")
            discard()
            val part = File(target.parentFile, ".${target.name}.${partNumber.incrementAndGet()}$PartSuffix")
            try {
                // A resumed or appended upload starts from what the file already holds.
                if (offset > 0) {
                    if (target.length() < offset) throw IOException("Nothing to resume from")
                    target.inputStream().use { input -> part.outputStream().use { output -> copy(input, output, offset) } }
                }
                return FileOutputStream(part, offset > 0).also { pending = part to target }
            } catch (e: IOException) {
                part.delete()
                throw e
            }
        }

        override fun createInputStream(offset: Long): InputStream {
            val source = file ?: throw IOException("Not found")
            return FileInputStream(source).also { it.channel.position(offset) }
        }
    }

    private companion object {
        val partNumber = AtomicInteger()

        fun copy(input: InputStream, output: OutputStream, length: Long) {
            val buffer = ByteArray(64 * 1024)
            var left = length
            while (left > 0) {
                val read = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (read < 0) throw IOException("The file got shorter")
                output.write(buffer, 0, read)
                left -= read
            }
        }
    }
}
