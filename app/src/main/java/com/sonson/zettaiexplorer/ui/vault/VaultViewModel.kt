package com.sonson.zettaiexplorer.ui.vault

import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.domain.FolderSection
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.files.CreateFolderResult
import com.sonson.zettaiexplorer.data.files.FileOperations
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.ListResult
import com.sonson.zettaiexplorer.data.files.RenameResult
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.vault.VaultArchive
import com.sonson.zettaiexplorer.data.vault.VaultImport
import com.sonson.zettaiexplorer.data.vault.VaultSession
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.movesInto
import com.sonson.zettaiexplorer.domain.naturalOrder
import com.sonson.zettaiexplorer.ui.browser.RenamePrompt
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import java.io.File
import java.io.IOException
import java.nio.channels.SeekableByteChannel
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultUiState(
    val dir: File,
    val atRoot: Boolean = true,
    /** Null while the folder is read. */
    val entries: List<FileEntry>? = null,
    val selection: Set<String> = emptySet(),
    val job: VaultJob = VaultJob.None,
    /** The "Rename" dialog, when open. */
    val rename: RenamePrompt? = null,
    val message: VaultMessage? = null,
)

sealed interface VaultJob {
    data object None : VaultJob
    data class Exporting(val done: Int, val total: Int) : VaultJob
    data object Importing : VaultJob
}

sealed interface VaultMessage {
    data class Exported(val name: String) : VaultMessage
    data object ExportFailed : VaultMessage
    data class Imported(val files: Int) : VaultMessage
    data object ImportFailed : VaultMessage
    data object RenameFailed : VaultMessage
    data object IntoItself : VaultMessage
}

/**
 * The vault page and the two ways in and out of it. The moves themselves are the explorer's background paste: this only says
 * what goes where. Export and import run on [operationScope], so leaving the page does not stop them.
 */
class VaultViewModel(
    private val session: VaultSession,
    private val archive: VaultArchive,
    private val source: FileSource,
    private val operations: FileOperations,
    volumes: VolumeSource,
    rootLabel: String,
    private val operationScope: CoroutineScope,
    io: CoroutineDispatcher,
    /** Goes up when a background move ends. */
    moved: StateFlow<Int>,
    private val sectionFolders: SectionFolderStore,
    /** Tells the libraries that files of the vault are gone. */
    private val onErased: () -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(VaultUiState(session.root))
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    /** Chooses where files leaving the vault go, or where an export is written. */
    val outside = FolderPickerModel(volumes, source, viewModelScope, io, operations::createFolder)

    /** Chooses where files entering the vault go: it sees the vault only. */
    val inside = FolderPickerModel(
        object : VolumeSource {
            override fun roots() = listOf(StorageRoot(session.root.path, rootLabel, primary = false))
        },
        source, viewModelScope, io, operations::createFolder,
    )

    private var entering: List<String> = emptyList()

    /** The library the picker of the vault is choosing a folder for, null when it chooses where files go. */
    private var forLibrary: FolderSection? = null

    /** The vault folders chosen for each library. */
    val libraryFolders: StateFlow<Map<FolderSection, List<String>>> =
        sectionFolders.vaultFolders.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun addLibraryFolder(section: FolderSection) {
        entering = emptyList()
        forLibrary = section
        inside.open()
    }

    fun removeLibraryFolder(section: FolderSection, path: String) {
        operationScope.launch { sectionFolders.remove(section, path) }
    }

    /** What the picker outside is choosing a folder for; the password is only held until the folder is chosen. */
    private var exportPassword: CharArray? = null

    init {
        viewModelScope.launch { moved.collect { if (session.open.value) reload() } }
        viewModelScope.launch {
            session.open.collect { open ->
                if (open) {
                    reload()
                } else {
                    // Nothing of the vault stays on screen or in memory once it is closed.
                    entering = emptyList()
                    exportPassword = null
                    inside.close()
                    outside.close()
                    _state.update { VaultUiState(session.root, job = it.job) }
                }
            }
        }
    }

    fun reload() {
        val dir = _state.value.dir
        viewModelScope.launch {
            val entries = (source.list(dir, showHidden = true) as? ListResult.Success)?.entries.orEmpty()
                .sortedWith(compareByDescending<FileEntry> { it.isDirectory }.then { a, b -> naturalOrder.compare(a.name, b.name) })
            if (!session.open.value) return@launch
            _state.update { state ->
                if (state.dir != dir) state else state.copy(entries = entries, selection = state.selection.intersect(entries.mapTo(HashSet()) { it.path }))
            }
        }
    }

    private fun show(dir: File) {
        _state.update { it.copy(dir = dir, atRoot = dir == session.root, entries = null, selection = emptySet()) }
        reload()
    }

    fun openFolder(path: String) = show(File(path))

    /** One folder up; false at the root. */
    fun up(): Boolean {
        val current = _state.value
        if (current.atRoot) return false
        show(current.dir.parentFile ?: session.root)
        return true
    }

    fun toggle(path: String) = _state.update { it.copy(selection = if (path in it.selection) it.selection - path else it.selection + path) }

    fun selectAll() = _state.update { state -> state.copy(selection = state.entries.orEmpty().mapTo(LinkedHashSet()) { it.path }) }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun lock() = session.lock()

    suspend fun createFolder(name: String): CreateFolderResult {
        val result = operations.createFolder(_state.value.dir, name.trim())
        reload()
        return result
    }

    /** Deletes the picked items for good: the trash lies outside the vault. */
    fun erase() {
        val picked = _state.value.selection.toList()
        clearSelection()
        viewModelScope.launch {
            operations.erase(picked)
            onErased()
            reload()
        }
    }

    // --- in and out ---

    /** Asks where in the vault [paths] go. */
    fun moveIn(paths: List<String>) {
        entering = paths
        forLibrary = null
        inside.open()
    }

    /** Asks in which folder of the vault the picked items go. */
    fun askMove() {
        entering = _state.value.selection.toList()
        forLibrary = null
        clearSelection()
        inside.open()
    }

    /** The folder shown is chosen: what to move where. */
    fun takeMoveIn(): Map<String, File> {
        val dir = inside.state.value?.dir ?: return emptyMap()
        forLibrary?.let { section ->
            forLibrary = null
            inside.close()
            operationScope.launch { sectionFolders.set(section, dir.path, included = true) }
            return emptyMap()
        }
        val asked = movesInto(entering, dir)
        entering = emptyList()
        inside.close()
        if (asked.intoItself) _state.update { it.copy(message = VaultMessage.IntoItself) }
        return asked.moves
    }

    // --- rename ---

    fun askRename() {
        val path = _state.value.selection.singleOrNull() ?: return
        val name = File(path).name
        _state.update { it.copy(rename = RenamePrompt(path, name, name)) }
    }

    fun setRenameText(text: String) = _state.update { it.copy(rename = it.rename?.copy(name = text, problem = null)) }

    fun dismissRename() = _state.update { it.copy(rename = null) }

    fun confirmRename() {
        val prompt = _state.value.rename ?: return
        viewModelScope.launch {
            when (val result = operations.rename(prompt.path, prompt.name.trim())) {
                is RenameResult.Invalid -> _state.update { it.copy(rename = prompt.copy(problem = result.problem)) }
                is RenameResult.Renamed -> _state.update { it.copy(rename = null, selection = emptySet()) }
                RenameResult.SourceMissing, RenameResult.Failed -> _state.update { it.copy(rename = null, message = VaultMessage.RenameFailed) }
            }
            reload()
        }
    }

    fun askTakeOut() {
        exportPassword = null
        outside.open()
    }

    fun askExport(password: CharArray) {
        exportPassword = password
        outside.open()
    }

    /** The folder shown outside is chosen: either an export is written there, or the picked items are to be moved there. */
    fun chooseOutside(): Map<String, File> {
        val dir = outside.state.value?.dir ?: return emptyMap()
        outside.close()
        val password = exportPassword
        exportPassword = null
        if (password != null) {
            export(dir, password)
            return emptyMap()
        }
        val moves = _state.value.selection.associateWith { dir }
        clearSelection()
        return moves
    }

    // --- export and import ---

    private fun export(folder: File, password: CharArray) {
        if (_state.value.job != VaultJob.None) return
        _state.update { it.copy(job = VaultJob.Exporting(0, 0)) }
        operationScope.launch {
            val message = try {
                val file = archive.export(folder, LocalDate.now().toString(), password) { done, total ->
                    _state.update { it.copy(job = VaultJob.Exporting(done, total)) }
                }
                VaultMessage.Exported(file.name)
            } catch (_: IOException) {
                VaultMessage.ExportFailed
            } finally {
                password.fill(' ')
            }
            _state.update { it.copy(job = VaultJob.None, message = message) }
        }
    }

    fun import(open: () -> SeekableByteChannel, password: CharArray) {
        if (_state.value.job != VaultJob.None) return
        _state.update { it.copy(job = VaultJob.Importing) }
        operationScope.launch {
            val result = archive.import(open, password)
            password.fill(' ')
            val message = if (result is VaultImport.Done) VaultMessage.Imported(result.files) else VaultMessage.ImportFailed
            _state.update { it.copy(job = VaultJob.None, message = message) }
            reload()
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
