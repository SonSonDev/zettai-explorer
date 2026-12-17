package com.sonson.zettaiexplorer.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.TagChange
import com.sonson.zettaiexplorer.domain.TagGroup
import com.sonson.zettaiexplorer.domain.cleanTagName
import com.sonson.zettaiexplorer.domain.filterTags
import com.sonson.zettaiexplorer.domain.planMerge
import com.sonson.zettaiexplorer.domain.planNamespaceRename
import com.sonson.zettaiexplorer.domain.planRename
import com.sonson.zettaiexplorer.domain.sameTag
import com.sonson.zettaiexplorer.domain.tagGroups
import com.sonson.zettaiexplorer.domain.tagUsage
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The question open on the page, with what confirming it would do. */
sealed interface ManageDialog {
    /** [change] is null while the name is empty or unchanged; its `merges` says the new name is a tag in use. */
    data class Rename(val from: String, val text: String, val items: Int, val change: TagChange?) : ManageDialog

    data class RenameNamespace(val namespace: String, val text: String, val changes: List<TagChange>) : ManageDialog

    data class Delete(val name: String, val items: Int) : ManageDialog

    /** [target] is the tag the others become, null while the typed name is empty. */
    data class Merge(val names: List<String>, val text: String, val target: String?, val items: Int) : ManageDialog
}

data class ManageTagsState(
    /** False until the first list is known. */
    val loaded: Boolean = false,
    val query: String = "",
    /** The tags kept by the filter, by namespace. */
    val groups: List<TagGroup> = emptyList(),
    /** How many items carry each tag. */
    val usage: Map<String, Int> = emptyMap(),
    /** Every tag in use, whatever the filter. */
    val total: Int = 0,
    val selection: Set<String> = emptySet(),
    val dialog: ManageDialog? = null,
)

/** Rename, merge and delete the tags in use, everywhere at once. Only the app's own tags change: no file is touched. */
class ManageTagsViewModel(
    private val store: TagStore,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val selection = MutableStateFlow(emptySet<String>())
    private val dialog = MutableStateFlow<ManageDialog?>(null)

    /** Every tag in use and how many items carry it, as last seen. */
    @Volatile private var usage: Map<String, Int> = emptyMap()

    val state: StateFlow<ManageTagsState> = combine(store.tagsByPath, query, selection, dialog) { byPath, query, picked, dialog ->
        usage = tagUsage(byPath.values)
        val names = usage.keys.toList()
        ManageTagsState(
            loaded = true,
            query = query,
            groups = tagGroups(filterTags(names, query), usage),
            usage = usage,
            total = names.size,
            // A tag that is gone (merged, deleted) leaves the selection.
            selection = picked.filter { it in usage }.toSet(),
            dialog = dialog,
        )
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ManageTagsState())

    fun setQuery(text: String) = query.update { text }

    fun toggle(name: String) = selection.update { if (name in it) it - name else it + name }

    fun clearSelection() = selection.update { emptySet() }

    fun dismiss() = dialog.update { null }

    private fun names() = usage.keys.toList()

    private fun itemsOf(names: Collection<String>) = names.sumOf { usage[it] ?: 0 }

    fun askRename(name: String) = dialog.update { ManageDialog.Rename(name, name, usage[name] ?: 0, null) }

    fun askRenameNamespace(namespace: String) = dialog.update { ManageDialog.RenameNamespace(namespace, namespace, emptyList()) }

    fun askDelete(name: String) = dialog.update { ManageDialog.Delete(name, usage[name] ?: 0) }

    fun askMerge() {
        val picked = selection.value.filter { it in usage }
        if (picked.size < 2) return
        // The most used of them is the natural survivor.
        val keep = picked.maxWith(compareBy<String> { usage[it] ?: 0 }.thenByDescending { it.lowercase() })
        dialog.update { merge(picked, keep) }
    }

    fun setText(text: String) = dialog.update { current ->
        when (current) {
            is ManageDialog.Rename -> current.copy(text = text, change = planRename(names(), current.from, text))
            is ManageDialog.RenameNamespace -> current.copy(text = text, changes = planNamespaceRename(names(), current.namespace, text))
            is ManageDialog.Merge -> merge(current.names, text)
            else -> current
        }
    }

    private fun merge(picked: List<String>, text: String): ManageDialog.Merge {
        val clean = cleanTagName(text)
        // A name that is one of the tags in use takes its spelling.
        val target = clean?.let { typed -> names().firstOrNull { sameTag(it, typed) } ?: typed }
        return ManageDialog.Merge(picked, text, target, itemsOf(picked))
    }

    /** Runs what the open question says; nothing when it has nothing to do (an empty or unchanged name). */
    fun confirm() {
        val current = dialog.value ?: return
        val changes = when (current) {
            is ManageDialog.Rename -> listOfNotNull(current.change)
            is ManageDialog.RenameNamespace -> current.changes
            is ManageDialog.Merge -> current.target?.let { planMerge(current.names, it) }.orEmpty()
            is ManageDialog.Delete -> emptyList()
        }
        dialog.update { null }
        selection.update { emptySet() }
        viewModelScope.launch(io) {
            if (current is ManageDialog.Delete) store.deleteEverywhere(current.name) else store.rename(changes)
        }
    }
}
