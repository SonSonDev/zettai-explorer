package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.canCreateTag
import com.sonson.zettaiexplorer.domain.filterTags
import com.sonson.zettaiexplorer.domain.newTagName
import com.sonson.zettaiexplorer.domain.tagNamespace
import com.sonson.zettaiexplorer.domain.tagNamespaces
import com.sonson.zettaiexplorer.domain.tagValue
import com.sonson.zettaiexplorer.ui.theme.LocalUiStyle
import com.sonson.zettaiexplorer.ui.theme.ModalSheet
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.styledRow

/**
 * Tags of the selection, in a panel from the bottom: one field that filters the tags in use as it is typed and, when nothing matches
 * exactly, offers a "Create" row (the keyboard's Done key creates too). Each tag has a check (all selected items carry it), a dash (some
 * do) or nothing, and with several items selected how many carry it ("3/5"); a tap adds or removes it on the whole selection. The caller
 * passes live values, so a change is visible at once; the explorer, the Gallery and the media viewer share this panel. Closing it leaves
 * selection mode, which the caller does.
 */
@Composable
fun TagDialog(
    allTags: List<String>,
    checkOf: (String) -> ToggleableState,
    onToggle: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDone: () -> Unit,
    selectedCount: Int = 1,
    carrying: (String) -> Int = { 0 },
    title: Int = R.string.tags_title,
    /** Off when the panel only narrows a list: nothing can be made there. */
    canMake: Boolean = true,
    /** Replaces the count after a tag, "3/5" by default. */
    note: ((String) -> String?)? = null,
    /** Rows of the caller's own, above the tags in use. */
    header: LazyListScope.() -> Unit = {},
) {
    var typed by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<String?>(null) }
    val query = typed.trim()
    val namespaces = tagNamespaces(allTags)
    // The chip of a namespace that no longer exists is let go.
    val namespace = chosen?.takeIf { it in namespaces }
    val shown = filterTags(if (namespace == null) allTags else allTags.filter { tagNamespace(it) == namespace }, query)
    val made = newTagName(typed, namespace)
    val canCreate = canMake && made != null && canCreateTag(allTags, made)
    fun create() {
        made?.let(onCreate)
        typed = ""
    }
    // With no tag yet the only thing to do is to type one, so the keyboard opens; with tags in use, ticking them comes first.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (allTags.isEmpty() && canMake) focus.requestFocus() }
    ModalSheet(onDismiss = onDone) {
        // The sheet grows by the keyboard's height rather than hiding behind it; its list keeps a fixed share of the screen otherwise.
        Column(Modifier.imePadding().fillMaxHeight(0.7f)) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(if (canMake) R.string.tags_filter_hint else R.string.tags_search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canCreate) create() }),
            )
            if (namespaces.isNotEmpty()) NamespaceChips(namespaces, namespace) { chosen = it }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(Modifier.weight(1f)) {
                if (canCreate) {
                    item(key = "create") { CreateRow(made.orEmpty(), onClick = ::create) }
                }
                header()
                items(shown, key = { it }) { name ->
                    val count = note?.invoke(name)
                        ?: if (selectedCount > 1) carrying(name).takeIf { it > 0 }?.let { "$it/$selectedCount" } else null
                    // Under its own chip a tag is written without the namespace it shares with every row.
                    TagRow(if (namespace == null) name else tagValue(name), checkOf(name), count) { onToggle(name) }
                }
                if (shown.isEmpty() && !canCreate) {
                    item(key = "none") {
                        Text(
                            stringResource(R.string.tags_none),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Spacer(Modifier.weight(1f))
                PrimaryButton(onClick = onDone) { Text(stringResource(R.string.tags_done)) }
            }
        }
    }
}

/** "All", then one chip per namespace in use, to narrow the list to it. */
@Composable
private fun NamespaceChips(namespaces: List<String>, chosen: String?, onChoose: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = chosen == null, onClick = { onChoose(null) }, label = { Text(stringResource(R.string.tags_all_namespaces)) })
        namespaces.forEach { name ->
            FilterChip(selected = chosen == name, onClick = { onChoose(if (chosen == name) null else name) }, label = { Text(name) })
        }
    }
}

/** A tag in use: its check state, its name and, with several items selected, how many carry it. On the explorer's own row look. */
@Composable
private fun TagRow(name: String, check: ToggleableState, count: String?, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Row(
        Modifier
            .styledRow(selected = check == ToggleableState.On)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) { TriStateCheckbox(state = check, onClick = null) }
        Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The row that makes the tag being typed: shown only when no tag in use has that name. */
@Composable
private fun CreateRow(name: String, onClick: () -> Unit) {
    val style = LocalUiStyle.current
    Row(
        Modifier
            .styledRow(selected = false)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = style.rowHorizontalPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(style.badgeSize), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        }
        Text(stringResource(R.string.tags_create, name), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}
