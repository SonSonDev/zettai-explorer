package com.sonson.zettaiexplorer.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.tags.TagStore
import com.sonson.zettaiexplorer.domain.TagGroup
import com.sonson.zettaiexplorer.domain.browseTags
import com.sonson.zettaiexplorer.domain.tagGroups
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class TagsState(
    /** False until the first list is known. */
    val loaded: Boolean = false,
    /** The tags offered, by namespace: all of them, or, once some are picked, those the matching items also carry. */
    val groups: List<TagGroup> = emptyList(),
    /** For each tag offered, how many items would match with it picked too. */
    val counts: Map<String, Int> = emptyMap(),
    val picked: Set<String> = emptySet(),
    /** The files (and folders) that carry every picked tag; empty while nothing is picked. */
    val paths: List<String> = emptyList(),
)

/** Browse the app by tag: pick tags to narrow, see what carries them all. The tags are only the app's own; no file is touched. */
class TagsViewModel(
    store: TagStore,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    private val picked = MutableStateFlow(emptySet<String>())

    val state: StateFlow<TagsState> = combine(store.tagsByPath, picked) { byPath, picked ->
        // A tag that is gone (renamed, deleted) leaves the picks.
        val known = byPath.values.flatten().toSet()
        val kept = picked.filter { it in known }.toSet()
        val browse = browseTags(byPath, kept)
        TagsState(
            loaded = true,
            groups = tagGroups((browse.counts.keys + kept).toList(), browse.counts),
            counts = browse.counts,
            picked = kept,
            // A file that was deleted since is not listed.
            paths = browse.paths.filter { File(it).exists() },
        )
    }.flowOn(io).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TagsState())

    /** Adds [tag] to the picks, or takes it off when it is picked already. */
    fun toggle(tag: String) = picked.update { if (tag in it) it - tag else it + tag }

    fun clear() = picked.update { emptySet() }
}
