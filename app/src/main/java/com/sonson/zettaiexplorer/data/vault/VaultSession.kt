package com.sonson.zettaiexplorer.data.vault

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The vault closes after this long outside the app. */
const val VaultRelockMillis = 5 * 60_000L

/**
 * Whether the vault is open. Its files are in [root], a folder of the app's private storage that no other app can read;
 * being open is only ever kept in memory, so a new process starts closed. [clock] must count while the screen is off.
 */
class VaultSession(val root: File, private val clock: () -> Long) {
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open.asStateFlow()

    private var leftAt: Long? = null

    /** To call once the user has proved who they are. */
    fun unlock() {
        root.mkdirs()
        leftAt = null
        _open.value = true
    }

    fun lock() {
        _open.value = false
    }

    /** The app is no longer on screen. */
    fun left() {
        leftAt = clock()
    }

    /** The app is back: closes when it was away too long. */
    fun returned() {
        leftAt?.let { if (clock() - it >= VaultRelockMillis) lock() }
        leftAt = null
    }

    /** Whether [path] lies in the vault (or is its root). */
    fun holds(path: String): Boolean = path == root.path || path.startsWith(root.path + "/") || path.startsWith(root.path + File.separator)
}
