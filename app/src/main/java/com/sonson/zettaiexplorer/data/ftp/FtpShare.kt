package com.sonson.zettaiexplorer.data.ftp

import com.sonson.zettaiexplorer.data.files.FileOperations
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.ftpserver.ConnectionConfigFactory
import org.apache.ftpserver.DataConnectionConfigurationFactory
import org.apache.ftpserver.FtpServer
import org.apache.ftpserver.FtpServerFactory
import org.apache.ftpserver.ftplet.Authentication
import org.apache.ftpserver.ftplet.AuthenticationFailedException
import org.apache.ftpserver.ftplet.DefaultFtplet
import org.apache.ftpserver.ftplet.FileSystemFactory
import org.apache.ftpserver.ftplet.FtpReply
import org.apache.ftpserver.ftplet.FtpRequest
import org.apache.ftpserver.ftplet.FtpSession
import org.apache.ftpserver.ftplet.FtpletResult
import org.apache.ftpserver.ftplet.User
import org.apache.ftpserver.ftplet.UserManager
import org.apache.ftpserver.listener.ListenerFactory
import org.apache.ftpserver.usermanager.UsernamePasswordAuthentication
import org.apache.ftpserver.usermanager.impl.BaseUser
import org.apache.ftpserver.usermanager.impl.ConcurrentLoginPermission
import org.apache.ftpserver.usermanager.impl.TransferRatePermission
import org.apache.ftpserver.usermanager.impl.WritePermission
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

const val FtpPort = 2121

/** Without a command or a transfer for this long, the server stops by itself. */
const val FtpIdleStopMillis = 10 * 60 * 1000L

enum class FtpFailure { NoNetwork, CouldNotStart }

sealed interface FtpState {
    data class Off(val failure: FtpFailure? = null) : FtpState
    /** [chosen]: the password is the user's own, not one made for this time. */
    data class On(val address: String, val port: Int, val user: String, val password: String, val chosen: Boolean, val readOnly: Boolean) : FtpState
}

/**
 * The FTP server of the app, off until asked. It listens on the local network address only, with one user, whose password is the one chosen or
 * one made anew at each start; only passive mode, no anonymous login. FTP is not encrypted: the screen says so.
 */
class FtpShare(
    private val operations: FileOperations,
    private val volumes: () -> List<FtpVolume>,
    /** The address on the local network, null when there is none. */
    private val address: () -> String?,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
    private val clock: () -> Long,
    private val onChanged: (List<String>) -> Unit = {},
    private val port: Int = FtpPort,
    private val passivePorts: String = "40000-40019",
    private val login: suspend () -> FtpLogin = { FtpLogin() },
) {
    private val _state = MutableStateFlow<FtpState>(FtpState.Off())
    val state: StateFlow<FtpState> = _state.asStateFlow()

    private val lock = Mutex()
    private var server: FtpServer? = null
    private var watcher: Job? = null

    @Volatile
    private var lastUse = 0L

    /** The sessions in the middle of a transfer. */
    private val busy = ConcurrentHashMap.newKeySet<String>()

    suspend fun start(readOnly: Boolean) = lock.withLock {
        if (server != null) return@withLock
        val host = withContext(io) { address() }
        if (host == null) {
            _state.value = FtpState.Off(FtpFailure.NoNetwork)
            return@withLock
        }
        val wanted = login()
        val password = wanted.password.ifEmpty { newPassword() }
        val started = withContext(io) { runCatching { create(host, wanted.user, password, readOnly).also { it.start() } }.getOrNull() }
        if (started == null) {
            _state.value = FtpState.Off(FtpFailure.CouldNotStart)
            return@withLock
        }
        server = started
        lastUse = clock()
        _state.value = FtpState.On(host, port, wanted.user, password, wanted.password.isNotEmpty(), readOnly)
        watcher = scope.launch {
            while (true) {
                delay(15_000)
                val idle = busy.isEmpty() && clock() - lastUse >= FtpIdleStopMillis
                // The network it was opened on is gone: it must not follow the phone to another one.
                if (idle || withContext(io) { address() } != host) break
            }
            watcher = null
            stop()
        }
    }

    suspend fun stop() = lock.withLock {
        watcher?.cancel()
        watcher = null
        val running = server ?: return@withLock
        server = null
        busy.clear()
        // Disposes the connected sessions, and with them their unfinished uploads.
        withContext(io) { running.stop() }
        _state.value = FtpState.Off()
    }

    private fun create(host: String, user: String, password: String, readOnly: Boolean): FtpServer {
        val listener = ListenerFactory()
        listener.serverAddress = host
        listener.port = port
        listener.idleTimeout = (FtpIdleStopMillis / 1000).toInt()
        listener.dataConnectionConfiguration = DataConnectionConfigurationFactory().apply {
            isActiveEnabled = false
            passiveAddress = host
            passivePorts = this@FtpShare.passivePorts
        }.createDataConnectionConfiguration()

        val factory = FtpServerFactory()
        factory.addListener("default", listener.createListener())
        factory.connectionConfig = ConnectionConfigFactory().apply {
            isAnonymousLoginEnabled = false
            maxLogins = 8
            maxThreads = 8
            maxLoginFailures = 3
            loginFailureDelay = 1000
        }.createConnectionConfig()
        factory.userManager = SingleUser(user, password, readOnly)
        val roots = volumes()
        factory.fileSystem = FileSystemFactory { FtpView(roots, operations, readOnly, onChanged) }
        factory.ftplets = mutableMapOf<String, org.apache.ftpserver.ftplet.Ftplet>("share" to Watch())
        return factory.createServer()
    }

    /** Keeps the idle clock, and settles each upload once the server says how it went. */
    private inner class Watch : DefaultFtplet() {
        override fun beforeCommand(session: FtpSession, request: FtpRequest): FtpletResult {
            lastUse = clock()
            if (request.command.uppercase() in Transfers) busy.add(session.sessionId.toString())
            return FtpletResult.DEFAULT
        }

        override fun afterCommand(session: FtpSession, request: FtpRequest, reply: FtpReply?): FtpletResult {
            lastUse = clock()
            busy.remove(session.sessionId.toString())
            val command = request.command.uppercase()
            if (command in Uploads) {
                (session.fileSystemView as? FtpView)?.let { if (reply?.code == FtpReply.REPLY_226_CLOSING_DATA_CONNECTION) it.commit() else it.discard() }
            }
            return FtpletResult.DEFAULT
        }

        override fun onDisconnect(session: FtpSession): FtpletResult {
            busy.remove(session.sessionId.toString())
            (session.fileSystemView as? FtpView)?.discard()
            return FtpletResult.DEFAULT
        }
    }

    private class SingleUser(private val name: String, private val password: String, private val readOnly: Boolean) : UserManager {
        private fun user(): User = BaseUser().also {
            it.name = name
            it.homeDirectory = "/"
            it.enabled = true
            it.authorities = listOfNotNull(
                if (readOnly) null else WritePermission(),
                ConcurrentLoginPermission(8, 8),
                TransferRatePermission(0, 0),
            )
        }

        override fun authenticate(authentication: Authentication): User {
            val given = authentication as? UsernamePasswordAuthentication
            if (given?.username != name || given.password != password) throw AuthenticationFailedException("Wrong login")
            return user()
        }

        override fun getUserByName(username: String): User? = if (username == name) user() else null
        override fun getAllUserNames(): Array<String> = arrayOf(name)
        override fun doesExist(username: String): Boolean = username == name
        override fun getAdminName(): String = ""
        override fun isAdmin(username: String): Boolean = false
        override fun save(user: User) = Unit
        override fun delete(username: String) = Unit
    }

    private companion object {
        val Uploads = setOf("STOR", "STOU", "APPE")
        val Transfers = Uploads + "RETR"

        /** Without the characters read one for another (0 O, 1 l I). */
        fun newPassword(): String {
            val alphabet = "abcdefghijkmnpqrstuvwxyz23456789"
            val random = SecureRandom()
            return String(CharArray(8) { alphabet[random.nextInt(alphabet.length)] })
        }
    }
}
