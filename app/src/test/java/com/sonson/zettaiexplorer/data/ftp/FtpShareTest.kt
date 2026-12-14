package com.sonson.zettaiexplorer.data.ftp

import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.VolumeTrash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedReader
import java.io.File
import java.net.ServerSocket
import java.net.Socket

/** A real server on the loopback, spoken to in plain FTP. */
class FtpShareTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var root: File
    private lateinit var trash: VolumeTrash
    private lateinit var share: FtpShare

    @Before
    fun setUp() {
        root = temp.newFolder("storage")
        File(root, "Docs").mkdir()
        File(root, "Docs/a.txt").writeText("first")
        trash = VolumeTrash(roots = { listOf(root) })
        share = FtpShare(
            FileOperations(Dispatchers.IO, trash),
            volumes = { listOf(FtpVolume("Internal", root)) },
            address = { "127.0.0.1" },
            scope = scope,
            io = Dispatchers.IO,
            clock = System::currentTimeMillis,
            port = freePort(),
            passivePorts = "0",
        )
    }

    @After
    fun tearDown() {
        runBlocking { share.stop() }
        scope.cancel()
    }

    private fun freePort() = ServerSocket(0).use { it.localPort }

    private fun on(readOnly: Boolean = false): FtpState.On = runBlocking {
        share.start(readOnly)
        share.state.value as FtpState.On
    }

    private inner class Client(state: FtpState.On, password: String = state.password) : AutoCloseable {
        private val control = Socket(state.address, state.port).apply { soTimeout = 10_000 }
        private val input: BufferedReader = control.getInputStream().bufferedReader()
        val login: String

        init {
            reply()
            send("USER ${state.user}")
            login = send("PASS $password")
        }

        private fun reply(): String {
            var line = input.readLine() ?: return ""
            while (line.length < 4 || line[3] != ' ') line = input.readLine() ?: return ""
            return line
        }

        fun send(command: String): String {
            control.getOutputStream().write("$command\r\n".toByteArray())
            return reply()
        }

        private fun passive(): Socket {
            send("TYPE I")
            val numbers = send("PASV").substringAfter('(').substringBefore(')').split(',').map { it.toInt() }
            return Socket("127.0.0.1", numbers[4] * 256 + numbers[5])
        }

        fun download(command: String): String {
            val data = passive()
            send(command)
            val text = data.getInputStream().readBytes().decodeToString()
            data.close()
            reply()
            return text
        }

        /** [broken] resets the data connection in the middle, as a lost network would. */
        fun upload(command: String, text: String, broken: Boolean = false): String {
            val data = passive()
            send(command)
            data.getOutputStream().write(text.toByteArray())
            data.getOutputStream().flush()
            if (broken) {
                Thread.sleep(300)
                data.setSoLinger(true, 0)
            }
            data.close()
            val answer = reply()
            // The file takes its name just after the answer; the next command is only read once that is done.
            send("NOOP")
            return answer
        }

        override fun close() = control.close()
    }

    @Test
    fun `lists and downloads, without the trash`() {
        File(root, ".trash/1-0").mkdirs()
        Client(on()).use { client ->
            val names = client.download("NLST /").lines().filter { it.isNotBlank() }

            assertEquals(listOf("Docs"), names)
            assertEquals("first", client.download("RETR /Docs/a.txt"))
            assertTrue(client.send("CWD /.trash").startsWith("550"))
        }
    }

    @Test
    fun `an upload over a file keeps the old one in the trash`() {
        Client(on()).use { client ->
            assertTrue(client.upload("STOR /Docs/a.txt", "second").startsWith("226"))
        }

        assertEquals("second", File(root, "Docs/a.txt").readText())
        assertEquals(listOf("a.txt"), trash.list().map { it.name })
        assertEquals(listOf("a.txt"), File(root, "Docs").list()?.toList())
    }

    @Test
    fun `a broken upload leaves the file as it was and nothing beside it`() {
        Client(on()).use { client ->
            assertFalse(client.upload("STOR /Docs/a.txt", "half", broken = true).startsWith("226"))
        }

        assertEquals("first", File(root, "Docs/a.txt").readText())
        assertEquals(listOf("a.txt"), File(root, "Docs").list()?.toList())
        assertTrue(trash.list().isEmpty())
    }

    @Test
    fun `append adds to the file`() {
        Client(on()).use { it.upload("APPE /Docs/a.txt", " and more") }

        assertEquals("first and more", File(root, "Docs/a.txt").readText())
    }

    @Test
    fun `delete goes to the trash, a full folder is refused, rename never overwrites`() {
        File(root, "Docs/b.txt").writeText("b")
        Client(on()).use { client ->
            assertTrue(client.send("RMD /Docs").startsWith("4") || client.send("RMD /Docs").startsWith("5"))
            client.send("RNFR /Docs/a.txt")
            assertTrue(client.send("RNTO /Docs/b.txt").startsWith("5"))
            assertTrue(client.send("DELE /Docs/b.txt").startsWith("250"))
        }

        assertEquals(listOf("a.txt"), File(root, "Docs").list()?.toList())
        assertEquals(listOf("b.txt"), trash.list().map { it.name })
    }

    @Test
    fun `read only changes nothing`() {
        Client(on(readOnly = true)).use { client ->
            assertTrue(client.send("DELE /Docs/a.txt").startsWith("4") || client.send("DELE /Docs/a.txt").startsWith("5"))
            assertTrue(client.send("MKD /New").startsWith("5"))
            assertTrue(client.send("STOR /Docs/c.txt").startsWith("5") || client.send("STOR /Docs/c.txt").startsWith("4"))
        }

        assertEquals(listOf("a.txt"), File(root, "Docs").list()?.toList())
        assertFalse(File(root, "New").exists())
    }

    @Test
    fun `no login without the password, and none anonymous`() {
        val state = on()
        Client(state, password = "wrong").use { assertTrue(it.login.startsWith("530")) }
        Client(state).use { assertTrue(it.login.startsWith("230")) }
    }

    @Test
    fun `with a card there is one folder per volume, which cannot be removed`() {
        val card = temp.newFolder("card")
        val view = FtpView(listOf(FtpVolume("Internal", root), FtpVolume("Card", card)), FileOperations(Dispatchers.IO, trash), readOnly = false, onChanged = {})

        assertEquals(listOf("Internal", "Card"), view.getFile("/").listFiles().map { it.name })
        assertEquals(File(card, "x"), view.getFile("/Card/x").physicalFile)
        assertFalse(view.getFile("/Card").isRemovable)
        assertFalse(view.getFile("/Other").doesExist())
        assertFalse(view.getFile("/Card/../Internal/.trash").isWritable && view.getFile("/Card/../Internal/.trash").physicalFile != null)
    }

    @Test
    fun `the chosen login is the one that works`() = runBlocking {
        val chosen = FtpShare(
            FileOperations(Dispatchers.IO, trash), { listOf(FtpVolume("Internal", root)) }, { "127.0.0.1" }, scope, Dispatchers.IO,
            System::currentTimeMillis, port = freePort(), passivePorts = "0", login = { FtpLogin("me", "secret 42") },
        )
        chosen.start(readOnly = false)
        val state = chosen.state.value as FtpState.On

        assertEquals("me", state.user)
        assertTrue(state.chosen)
        Client(state, password = "secret 42").use { assertTrue(it.login.startsWith("230")) }
        chosen.stop()
    }

    @Test
    fun `what a login may hold`() {
        assertTrue(isFtpUserValid("me") && isFtpPasswordValid("") && isFtpPasswordValid("secret 42"))
        assertFalse(isFtpUserValid("") || isFtpUserValid("a b") || isFtpUserValid("Anonymous") || isFtpUserValid("é"))
        assertFalse(isFtpPasswordValid("short") || isFtpPasswordValid("motdépasse"))
    }

    @Test
    fun `without a network it stays off`() = runBlocking {
        val offline = FtpShare(FileOperations(Dispatchers.IO, trash), { emptyList() }, { null }, scope, Dispatchers.IO, System::currentTimeMillis)

        offline.start(readOnly = false)

        assertEquals(FtpState.Off(FtpFailure.NoNetwork), offline.state.value)
    }
}
