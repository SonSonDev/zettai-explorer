package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.canCreateTag
import com.sonson.zettaiexplorer.domain.filterTags
import com.sonson.zettaiexplorer.domain.newTagName
import com.sonson.zettaiexplorer.domain.tagGroups
import com.sonson.zettaiexplorer.domain.tagUsage
import com.sonson.zettaiexplorer.domain.tagValue
import com.sonson.zettaiexplorer.ui.tags.LocalOpenTagManager
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.SideSheet

/** How many tags a group shows before "n more". */
private const val GroupPreview = 8

/** The focus value of the "File" tab: no namespace can be named like this. */
private const val FileTab = "\u0000file"

/**
 * Tags of the selection, in a panel on the right. One field filters the tags in use and, when nothing matches exactly, offers to
 * create what is typed (the keyboard's Done key does too). What the selection carries comes first: a tap takes it off, or, for a tag
 * only some items carry ("3/5"), puts it on all of them. Then the tags in use as chips, one group per namespace, the most used first.
 * A row of tabs (All, then one per namespace, with its count) shows one namespace alone, and what is then typed is created in it; a tap on a group's title does the same. The caller passes live values, so a change
 * is visible at once; the explorer, the Gallery, the media viewer and the comics share this panel. Closing it leaves selection mode,
 * which the caller does.
 */
@Composable
fun TagDialog(
    allTags: List<String>,
    checkOf: (String) -> ToggleableState,
    onToggle: (String) -> Unit,
    onCreate: (String) -> Unit,
    onDone: () -> Unit,
    /** The tags of every tagged item: the most used are offered first. */
    tagged: Collection<List<String>>,
    selectedCount: Int = 1,
    carrying: (String) -> Int = { 0 },
    /** How many tags the items' own files propose; above zero, a "File" tab shows [fileTags]. */
    fileTagCount: Int = 0,
    /** The rows of the "File" tab. */
    fileTags: LazyListScope.() -> Unit = {},
) {
    var typed by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(emptySet<String>()) }
    // Counted once: counts that followed each tap would move the chips under the finger.
    val usage = remember { tagUsage(tagged) }
    val query = typed.trim()
    val hasFile = fileTagCount > 0
    // The "File" tab opens by itself when the files propose something (they are read a moment after the panel opens), unless a tab was
    // chosen already; it goes away when everything was taken. Typing leaves it, to filter or create among the tags in use.
    var chose by remember { mutableStateOf(false) }
    LaunchedEffect(hasFile) {
        if (hasFile && !chose) focused = FileTab
        if (!hasFile && focused == FileTab) focused = null
    }
    val onFile = focused == FileTab && query.isEmpty()
    val namespace = focused.takeIf { it != FileTab }
    val groups = if (onFile) emptyList() else tagGroups(filterTags(allTags, query), usage).filter { namespace == null || it.namespace == namespace }
    val tabs = remember(allTags) { tagGroups(allTags, usage) }
    val carried = allTags.filter { checkOf(it) != ToggleableState.Off }
    val showCarried = carried.isNotEmpty() && query.isEmpty() && focused == null
    val made = newTagName(typed, namespace)
    val canCreate = made != null && canCreateTag(allTags, made)
    fun create() {
        made?.let(onCreate)
        typed = ""
    }
    // With no tag yet the only thing to do is to type one, so the keyboard opens; with tags in use, ticking them comes first.
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (allTags.isEmpty()) focus.requestFocus() }
    SideSheet(onDismiss = onDone) {
        // The panel shrinks by the keyboard's height rather than hiding behind it.
        Column(Modifier.imePadding().fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.tags_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                )
                // Renaming, merging and deleting tags happens on its own page.
                LocalOpenTagManager.current?.let { open -> QuietButton(onClick = open) { Text(stringResource(R.string.manage_tags_manage)) } }
            }
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(stringResource(R.string.tags_filter_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canCreate) create() }),
            )
            // One tab per namespace, always in sight: a tap shows that namespace alone (everything of it, and what is typed is
            // created in it). Fixed by every tag in use, not by what the filter leaves, so the tabs do not jump while typing.
            if (tabs.size > 1 || hasFile) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (hasFile) {
                        val accent = MaterialTheme.colorScheme.primary
                        FilterChip(
                            selected = focused == FileTab,
                            onClick = { chose = true; focused = FileTab },
                            label = {
                                Text(buildAnnotatedString {
                                    append(stringResource(R.string.tags_tab_file) + " ")
                                    withStyle(SpanStyle(color = accent)) { append("$fileTagCount") }
                                }, maxLines = 1)
                            },
                        )
                    }
                    FilterChip(selected = focused == null, onClick = { chose = true; focused = null }, label = { Text(stringResource(R.string.tags_tab_all)) })
                    tabs.forEach { group ->
                        FilterChip(
                            selected = focused == group.namespace,
                            onClick = { chose = true; focused = group.namespace },
                            label = { Text("${group.namespace.ifEmpty { stringResource(R.string.tags_others) }} ${group.tags.size}", maxLines = 1) },
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(Modifier.weight(1f), contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                // Keeps the list at its top when rows arrive late (the tags read from a comic's file): a list holds on to the first
                // item it shows, which would otherwise be a group, leaving the new block above the screen.
                item(key = "top") { Spacer(Modifier.height(1.dp)) }
                if (canCreate) {
                    item(key = "create") {
                        TagChips {
                            FilterChip(
                                selected = false,
                                onClick = ::create,
                                label = { Text(stringResource(R.string.tags_create, made.orEmpty()), maxLines = 1) },
                                leadingIcon = { ChipIcon(Icons.Default.Add) },
                            )
                        }
                    }
                }
                if (showCarried) {
                    item(key = "carried") {
                        Column {
                            GroupTitle(pluralStringResource(R.plurals.tags_on_selection, selectedCount, selectedCount))
                            TagChips {
                                carried.forEach { tag ->
                                    val partial = checkOf(tag) == ToggleableState.Indeterminate
                                    InputChip(
                                        selected = !partial,
                                        onClick = { onToggle(tag) },
                                        label = {
                                            Text(styledTag(tag, if (partial) "  ${carrying(tag)}/$selectedCount" else ""), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        },
                                        trailingIcon = if (partial) null else ({ ChipIcon(Icons.Default.Close, R.string.tags_remove) }),
                                    )
                                }
                            }
                        }
                    }
                }
                if (onFile) fileTags()
                groups.forEachIndexed { index, group ->
                    item(key = "group:${group.namespace}") {
                        // Everything is shown while searching or looking at one group; otherwise the first few and "n more".
                        val all = query.isNotEmpty() || namespace != null || group.namespace in expanded
                        val shown = if (all) group.tags else group.tags.take(GroupPreview)
                        Column {
                            // The first group sits right under the tabs' own line: a second one would double it.
                            if (namespace == null && (index > 0 || canCreate || showCarried)) HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            GroupTitle(
                                group.namespace.ifEmpty { stringResource(R.string.tags_others) },
                                count = group.tags.size,
                                onClick = if (namespace == null) ({ chose = true; focused = group.namespace }) else null,
                            )
                            TagChips {
                                shown.forEach { tag ->
                                    TagChip(tag, checkOf(tag), carrying(tag).takeIf { selectedCount > 1 && it > 0 }, selectedCount) { onToggle(tag) }
                                }
                                val more = group.tags.size - shown.size
                                if (more > 0) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { expanded = expanded + group.namespace },
                                        label = { Text(pluralStringResource(R.plurals.tags_more, more, more)) },
                                    )
                                }
                            }
                        }
                    }
                }
                if (groups.isEmpty() && !canCreate && !onFile) {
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
        }
    }
}

/**
 * A whole tag as text: the namespace ("artist:") dimmed and the value in bold, so the value reads first. [before] is put in front
 * and [after] behind, in the plain style.
 */
@Composable
internal fun styledTag(tag: String, after: String = "", before: String = ""): AnnotatedString {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    return buildAnnotatedString {
        append(before)
        if (':' in tag) withStyle(SpanStyle(color = dim)) { append(tag.substringBefore(':') + ":") }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(tagValue(tag)) }
        append(after)
    }
}

/** A tag of a group, without the namespace its title says; checked when every selected item carries it, with "3/5" when only some do. */
@Composable
private fun TagChip(tag: String, check: ToggleableState, carried: Int?, selectedCount: Int, onClick: () -> Unit) {
    val name = tagValue(tag)
    FilterChip(
        selected = check == ToggleableState.On,
        onClick = onClick,
        label = {
            val partial = check == ToggleableState.Indeterminate && carried != null
            Text(if (partial) "$name  $carried/$selectedCount" else name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = if (check == ToggleableState.On) ({ ChipIcon(Icons.Default.Check) }) else null,
    )
}

@Composable
private fun ChipIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: Int? = null) {
    Icon(icon, contentDescription = description?.let { stringResource(it) }, modifier = Modifier.size(18.dp))
}

/** Chips side by side, wrapping. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TagChips(chips: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
}

/** A group's title in spaced capitals, with how many tags it holds; [onClick] shows that group alone. */
@Composable
internal fun GroupTitle(title: String, count: Int? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp) else Modifier.heightIn(min = 40.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp)
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(title.uppercase(), style = style, color = color, modifier = Modifier.weight(1f).semantics { heading() })
        if (count != null) Text(if (onClick != null) "$count  ›" else "$count", style = style, color = color)
    }
}
