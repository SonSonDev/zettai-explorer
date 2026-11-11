package com.sonson.zettaiexplorer.ui.gallery

import com.sonson.zettaiexplorer.data.collections.CollectionStore
import com.sonson.zettaiexplorer.domain.GalleryView
import com.sonson.zettaiexplorer.domain.cleanCollectionName
import com.sonson.zettaiexplorer.ui.settings.FolderPickerModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/** The dialogs the Gallery can show over its content. */
sealed interface GalleryDialog {
    /** Choose a collection, or make one, for the folders selected in the Folders view. */
    data object AddToCollection : GalleryDialog

    /** Ask for the name of a new, empty collection. */
    data object NewCollection : GalleryDialog

    /** Rename a collection, take folders out of it, add some, or delete it. [renameRefused]: the last new name was empty or taken. */
    data class Manage(val id: Long, val renameRefused: Boolean = false) : GalleryDialog

    data class ConfirmDelete(val id: Long) : GalleryDialog
}

/**
 * The collections of the Gallery, split from the ViewModel: keeps the list in step with the database, selects folders to add to
 * one, and runs the dialogs that make, rename and delete them. Writes run on [operationScope] so they finish if the screen goes.
 */
internal class GalleryCollectionsController(
    private val state: MutableStateFlow<GalleryState>,
    private val events: Channel<GalleryEvent>,
    private val store: CollectionStore,
    private val picker: FolderPickerModel,
    scope: CoroutineScope,
    private val operationScope: CoroutineScope,
    private val republish: () -> Unit,
) {
    init {
        scope.launch {
            store.collections.collect { collections ->
                state.update { it.copy(collections = collections) }
                republish()
            }
        }
        scope.launch { picker.state.collect { picked -> state.update { it.copy(picker = picked) } } }
    }

    // Folders selected in the Folders view ------------------------------------------------------------------------------

    fun toggleFolder(path: String) = state.update {
        it.copy(folderSelection = if (path in it.folderSelection) it.folderSelection - path else it.folderSelection + path)
    }

    fun clearFolders() = state.update { it.copy(folderSelection = emptySet(), dialog = null) }

    fun openAddDialog() = state.update { if (it.selectingFolders) it.copy(dialog = GalleryDialog.AddToCollection) else it }

    /** The selected folders join [id]. Leaves selection mode. */
    fun addSelectionTo(id: Long) {
        val current = state.value
        val folders = current.folderSelection
        val name = current.collections.firstOrNull { it.id == id }?.name ?: return
        state.update { it.copy(folderSelection = emptySet(), dialog = null) }
        operationScope.launch {
            store.addFolders(id, folders)
            events.send(GalleryEvent.AddedToCollection(name))
        }
    }

    /** A collection named [typed] holds the selected folders (an existing one with that name gets them). Leaves selection mode. */
    fun createWithSelection(typed: String) {
        val name = cleanCollectionName(typed) ?: return
        val folders = state.value.folderSelection
        state.update { it.copy(folderSelection = emptySet(), dialog = null) }
        operationScope.launch {
            store.createOrAdd(name, folders)
            events.send(GalleryEvent.AddedToCollection(name))
        }
    }

    // The Collections view ----------------------------------------------------------------------------------------------

    fun openNewDialog() = state.update { it.copy(dialog = GalleryDialog.NewCollection) }

    /** Makes an empty collection named [typed] and opens it, ready for folders to be added. */
    fun createEmpty(typed: String) {
        if (cleanCollectionName(typed) == null) return
        state.update { it.copy(dialog = null) }
        operationScope.launch {
            val id = store.createOrAdd(typed, emptyList()) ?: return@launch
            // The screen's own list may not hold the new collection yet, and an unknown collection cannot be opened: wait for it.
            val known = store.collections.first { list -> list.any { it.id == id } }
            state.update { it.copy(collections = known, view = GalleryView.Collections, collection = id, folder = null) }
            republish()
        }
    }

    fun openManage(id: Long) = state.update { it.copy(dialog = GalleryDialog.Manage(id)) }

    fun rename(id: Long, typed: String) {
        operationScope.launch {
            val done = store.rename(id, typed)
            state.update { it.copy(dialog = GalleryDialog.Manage(id, renameRefused = !done)) }
        }
    }

    fun removeFolder(id: Long, path: String) {
        operationScope.launch { store.removeFolder(id, path) }
    }

    fun requestDelete(id: Long) = state.update { it.copy(dialog = GalleryDialog.ConfirmDelete(id)) }

    fun confirmDelete(id: Long) {
        state.update { it.copy(dialog = null, collection = if (it.collection == id) null else it.collection) }
        operationScope.launch { store.delete(id) }
    }

    fun dismissDialog() {
        picker.close()
        state.update { it.copy(dialog = null) }
    }

    // The folder picker, to add a folder of any kind to the collection being managed ------------------------------------

    fun openPicker() = picker.open()

    fun closePicker() = picker.close()

    fun pickerOpen(folder: File) = picker.openFolder(folder)

    fun pickerUp() = picker.up()

    fun pickerCreateFolder(name: String) = picker.createFolder(name)

    fun pickerCreateEdited() = picker.clearCreateProblem()

    /** Adds the folder being shown to the managed collection, or takes it out when it is already there. Nothing from the storages list. */
    fun pickerToggleCurrent() {
        val current = state.value
        val dir = current.picker?.dir ?: return
        val id = (current.dialog as? GalleryDialog.Manage)?.id ?: return
        val inside = current.collections.firstOrNull { it.id == id }?.folders.orEmpty()
        operationScope.launch { if (dir.path in inside) store.removeFolder(id, dir.path) else store.addFolders(id, listOf(dir.path)) }
    }
}
