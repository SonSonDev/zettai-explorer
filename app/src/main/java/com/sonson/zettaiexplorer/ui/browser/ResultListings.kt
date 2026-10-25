package com.sonson.zettaiexplorer.ui.browser

import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.domain.SearchQuery
import com.sonson.zettaiexplorer.domain.exclusionsFor
import com.sonson.zettaiexplorer.domain.sortedWith
import com.sonson.zettaiexplorer.domain.taggedPaths

/**
 * Listings that come from stored data, not from a folder or a walk: the favourites, and a search naming tags. Split from the
 * ViewModel to keep it small.
 */
internal class ResultListings(private val source: FileSource) {
    /** The starred paths, missing ones included (greyed). Hidden files are listed: they were starred on purpose. */
    suspend fun favourites(request: BrowserState): Listing {
        val query = SearchQuery.of(request.query).takeIf { request.searchActive }
        val entries = source.entriesOf(request.favourites.toList()).filter {
            query == null || (query.matchesName(it.name) && query.tagsMatch(request.tags[it.path].orEmpty()))
        }
        return listingOf(entries, request)
    }

    /**
     * A search with "#tag" words: read from the tag table (items under the folder being browsed, or under every volume in a
     * type view), no walk. Items that no longer exist are left out; a type view keeps only files of its type.
     */
    suspend fun tagged(request: BrowserState): Listing {
        val query = SearchQuery.of(request.query)
        val scopes = if (request.typeFilter != null) request.roots.map { it.dir } else listOf(request.dir)
        val filter = request.typeFilter
        val excluded = exclusionsFor(scopes, request.excluded)
        val entries = source.entriesOf(taggedPaths(request.tags, query, scopes, request.showHidden, excluded))
            .filter { !it.missing && (filter == null || (!it.isDirectory && filter.matches(it.type))) }
        return listingOf(entries, request)
    }

    private fun listingOf(entries: List<com.sonson.zettaiexplorer.domain.FileEntry>, request: BrowserState): Listing =
        if (entries.isEmpty()) Listing.Empty else Listing.Content(entries.sortedWith(request.sort))
}
