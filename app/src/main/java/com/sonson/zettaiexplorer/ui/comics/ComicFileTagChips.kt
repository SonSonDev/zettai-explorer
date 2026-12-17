package com.sonson.zettaiexplorer.ui.comics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.sonson.zettaiexplorer.ui.browser.TagChips
import com.sonson.zettaiexplorer.ui.browser.styledTag

/** What the picked comics' files write about themselves and they do not carry yet: one tag at a time. */
internal fun LazyListScope.fileTags(content: ComicLibraryState.Content, onTake: (String) -> Unit) {
    val offered = content.offered
    if (offered.isEmpty()) return
    item(key = "file-tags") {
        Column {
            TagChips {
                // With several comics a tag goes to those whose file proposes it, and the count says how many.
                val perTag = offered.values.flatten().groupingBy { it }.eachCount()
                // Tags already in use on other comics first (the most used first), with their number of uses; new ones after, alphabetical.
                val used = perTag.keys.associateWith(content::usedBy)
                val order = compareByDescending<String> { used.getValue(it) > 0 }.thenByDescending { used.getValue(it) }.thenBy { it.lowercase() }
                perTag.keys.sortedWith(order).forEach { tag ->
                    val known = used.getValue(tag) > 0
                    val several = if (content.selection.size > 1) " (${perTag.getValue(tag)})" else ""
                    val accent = MaterialTheme.colorScheme.primary
                    FilterChip(
                        selected = false,
                        onClick = { onTake(tag) },
                        // The number in the accent colour is how many comics carry the tag already; it is only there for a tag in use.
                        label = {
                            Text(
                                buildAnnotatedString {
                                    append(styledTag(tag, before = "+ ", after = several))
                                    if (known) withStyle(SpanStyle(color = accent)) { append(" · ${used.getValue(tag)}") }
                                },
                            )
                        },
                    )
                }
            }
        }
    }
}
