package com.sonson.zettaiexplorer.ui.tags

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.TagGroup
import com.sonson.zettaiexplorer.domain.fileTypeOf
import com.sonson.zettaiexplorer.ui.browser.TypeBadge
import com.sonson.zettaiexplorer.ui.browser.styledTag
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme
import java.io.File

@Composable
fun TagsScreen(viewModel: TagsViewModel, onBack: () -> Unit, onOpen: (String) -> Unit, onManage: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TagsContent(state, onBack, onOpen, viewModel::toggle, viewModel::clear, onManage)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TagsContent(
    state: TagsState,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    onManage: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tags_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = { QuietButton(onClick = onManage) { Text(stringResource(R.string.manage_tags_manage)) } },
            )
        },
    ) { padding ->
        when {
            !state.loaded -> Box(Modifier.fillMaxSize().padding(padding))
            state.groups.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.tags_browse_empty), style = MaterialTheme.typography.bodyLarge)
            }
            else -> LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 16.dp)) {
                item(key = "chips") {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        state.groups.forEach { group ->
                            group.tags.forEach { tag ->
                                FilterChip(
                                    selected = tag in state.picked,
                                    onClick = { onToggle(tag) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    leadingIcon = if (tag in state.picked) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                                    } else {
                                        null
                                    },
                                    label = { Text(styledTag(tag, "  ${state.counts[tag] ?: 0}"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }
                if (state.picked.isEmpty()) {
                    item(key = "hint") {
                        Text(
                            stringResource(R.string.tags_browse_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    item(key = "count") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (state.paths.isEmpty()) stringResource(R.string.tags_browse_none) else pluralStringResource(R.plurals.tags_browse_count, state.paths.size, state.paths.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            QuietButton(onClick = onClear) { Text(stringResource(R.string.tags_browse_clear)) }
                        }
                    }
                    items(state.paths, key = { it }) { path -> TagResultRow(path, onOpen) }
                }
            }
        }
    }
}

@Composable
private fun TagResultRow(path: String, onOpen: (String) -> Unit) {
    val name = path.substringAfterLast('/')
    val folder = path.substringBeforeLast('/').substringAfterLast('/')
    val isFolder = File(path).isDirectory
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onOpen(path) }.padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TypeBadge(FileEntry(path, name, fileTypeOf(name, isFolder), 0L, 0L), selected = false)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(folder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private val previewCounts = mapOf("artist:Aoi" to 12, "artist:Ann-Lee" to 3, "color" to 7, "language:fr" to 9)
private val previewGroups = listOf(TagGroup("artist", listOf("artist:Aoi", "artist:Ann-Lee")), TagGroup("language", listOf("language:fr")), TagGroup("", listOf("color")))

@Preview(showBackground = true, heightDp = 560)
@Composable
private fun TagsPreview() {
    ZettaiExplorerTheme(darkTheme = false) {
        TagsContent(TagsState(true, previewGroups, previewCounts, setOf("artist:Aoi"), listOf("/s/DCIM/Camera/holiday.jpg", "/s/Comics/volume-2.cbz")), {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212, heightDp = 560)
@Composable
private fun TagsDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { TagsContent(TagsState(true, previewGroups, previewCounts), {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 300)
@Composable
private fun TagsEmptyPreview() {
    ZettaiExplorerTheme(darkTheme = false) { TagsContent(TagsState(true), {}, {}, {}, {}, {}) }
}
