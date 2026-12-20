package com.sonson.zettaiexplorer.data.vault

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.sonson.zettaiexplorer.data.backup.BackupStore
import com.sonson.zettaiexplorer.data.favourites.AppDatabase
import com.sonson.zettaiexplorer.data.favourites.AppDatabase_Impl
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.data.tidy.TidyRuleStore
import com.sonson.zettaiexplorer.domain.TidyRule
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.movesInto
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private var database: AppDatabase? = null

    private fun database(): AppDatabase = database ?: Room.databaseBuilder<AppDatabase>(File(tmp.root, "v.db").path) { AppDatabase_Impl() }
        .setDriver(BundledSQLiteDriver()).build().also { database = it }

    @After
    fun close() {
        database?.close()
    }

    private fun archive(root: File) = VaultArchive(root, database().backup(), Dispatchers.Unconfined)

    private fun read(file: File) = { Files.newByteChannel(file.toPath(), StandardOpenOption.READ) }

    @Test
    fun `closes only after five minutes away`() {
        var now = 0L
        val session = VaultSession(tmp.newFolder("vault")) { now }
        session.unlock()
        session.left()
        now += VaultRelockMillis - 1
        session.returned()
        assertTrue(session.open.value)
        session.left()
        now += VaultRelockMillis
        session.returned()
        assertFalse(session.open.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `closes by itself while the app stays away`() = runTest {
        val session = VaultSession(tmp.newFolder("vault"), backgroundScope) { testScheduler.currentTime }
        session.unlock()
        session.left()
        advanceTimeBy(VaultRelockMillis - 1)
        assertTrue(session.open.value)
        advanceTimeBy(2)
        assertFalse(session.open.value)
    }

    @Test
    fun `holds what is in its folder and nothing that only starts alike`() {
        val session = VaultSession(File("/p/vault")) { 0 }
        assertTrue(session.holds(File("/p/vault").path) && session.holds(File("/p/vault").path + "/a/b"))
        assertFalse(session.holds(File("/p/vault").path + "ed/a") || session.holds(File("/p").path))
    }

    @Test
    fun `an export reads back, keeps both on a taken name and carries the tags`() = runBlocking {
        val root = tmp.newFolder("vault")
        File(root, "album").mkdirs()
        File(root, "album/secret-name.txt").writeText("secret content")
        File(root, "empty").mkdirs()
        val tags = TagStore(database().tags())
        tags.add(listOf(File(root, "album/secret-name.txt").path), "holiday")
        val out = tmp.newFolder("out")

        val exported = archive(root).export(out, "2026-12-14", "correct horse".toCharArray())

        assertEquals("vault-2026-12-14.7z", exported.name)
        assertEquals(listOf(exported.name), out.list().orEmpty().toList())
        val raw = exported.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse("content readable", "secret content" in raw)
        assertFalse("name readable", "secret-name" in raw)

        // Back into the same vault: the folder taken keeps both, and the tag follows the renamed copy.
        val result = archive(root).import(read(exported), "correct horse".toCharArray())

        assertEquals(VaultImport.Done(1), result)
        assertEquals("secret content", File(root, "album (1)/secret-name.txt").readText())
        assertTrue(File(root, "empty (1)").isDirectory)
        assertEquals(listOf("holiday"), tags.tagsByPath.first()[File(root, "album (1)/secret-name.txt").path])
    }

    @Test
    fun `moving leaves what is already there and never puts a folder into itself`() {
        val album = File("/v/album")
        val moves = movesInto(listOf("/v/album", "/v/albums.txt", "/v/album/inside/kept.txt"), File("/v/album/inside"))

        assertTrue(moves.intoItself)
        assertEquals(setOf("/v/albums.txt"), moves.moves.keys)
        assertFalse(movesInto(listOf("/v/albums.txt"), album).intoItself)
    }

    @Test
    fun `the libraries see the chosen folders only while the vault is open`() = runBlocking {
        val session = VaultSession(tmp.newFolder("vault")) { 0 }
        File(session.root, "shown/.hidden").mkdirs()
        File(session.root, "other").mkdirs()
        listOf("shown/a.cbz", "shown/.hidden/b.cbz", "other/c.cbz").forEach { File(session.root, it).writeText("x") }
        val store = SectionFolderStore(database().sectionFolders(), session::holds)
        store.set(FolderSection.Comics, File(session.root, "shown").path, included = true)
        val library = VaultLibrary(session, store.vaultFolders, MutableStateFlow(0), Dispatchers.Unconfined)

        assertEquals(emptyList<File>(), library.files(FolderSection.Comics).first())
        session.unlock()
        assertEquals(listOf("a.cbz"), library.files(FolderSection.Comics).first().map { it.name })
        assertEquals(emptyList<File>(), library.files(FolderSection.Gallery).first())
        // The vault's folders do not narrow what the library reads on the storages.
        assertTrue(store.folders.first()[FolderSection.Comics].isEmpty)
    }

    @Test
    fun `a file deleted from the vault leaves the library lists once it is told`() = runBlocking {
        val session = VaultSession(tmp.newFolder("vault")) { 0 }
        val comic = File(session.root, "a.cbz").apply { writeText("x") }
        val store = SectionFolderStore(database().sectionFolders(), session::holds)
        store.set(FolderSection.Comics, session.root.path, included = true)
        val library = VaultLibrary(session, store.vaultFolders, MutableStateFlow(0), Dispatchers.Unconfined)
        session.unlock()
        val seen = mutableListOf<List<String>>()
        val job = launch(Dispatchers.Unconfined) { library.files(FolderSection.Comics).collect { seen += it.map(File::getName) } }

        // The fake database answers from another thread: wait for what is expected rather than for a fixed number of turns.
        kotlinx.coroutines.withTimeout(5000) { while (seen.isEmpty()) kotlinx.coroutines.delay(10) }
        comic.delete()
        library.touch()
        kotlinx.coroutines.withTimeout(5000) { while (seen.last().isNotEmpty()) kotlinx.coroutines.delay(10) }
        job.cancel()

        assertEquals(listOf("a.cbz"), seen.first())
        assertEquals(emptyList<String>(), seen.last())
    }

    @Test
    fun `the tags of vault files are listed only while it is open`() = runBlocking {
        val session = VaultSession(tmp.newFolder("vault")) { 0 }
        val path = File(session.root, "a.cbz").path
        val tags = TagStore(database().tags(), { !session.open.value && session.holds(it) }, session.open)
        tags.add(listOf(path), "secret")

        assertTrue(tags.tagsByPath.first().isEmpty())
        session.unlock()
        assertEquals(listOf("secret"), tags.tagsByPath.first()[path])
    }

    @Test
    fun `the data export names no vault folder`() = runBlocking {
        val session = VaultSession(tmp.newFolder("vault")) { 0 }
        TidyRuleStore(database().tidyRules()).save(TidyRule(0, listOf("cbz"), "/d/Download", File(session.root, "secret-folder").path))

        assertFalse("secret-folder" in BackupStore(database().backup(), hidden = session::holds).export())
    }

    @Test
    fun `a wrong password changes nothing`() = runBlocking {
        val root = tmp.newFolder("vault")
        File(root, "a.txt").writeText("x")
        val exported = archive(root).export(tmp.newFolder("out"), "d", "right password".toCharArray())

        assertEquals(VaultImport.Failed, archive(root).import(read(exported), "wrong password".toCharArray()))
        assertEquals(listOf("a.txt"), root.list().orEmpty().toList())
        assertFalse(File(root.parentFile, "vault-import.part").exists())
    }
}
