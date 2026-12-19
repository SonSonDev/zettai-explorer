package com.sonson.zettaiexplorer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.foldTags
import com.sonson.zettaiexplorer.domain.noTagOf
import com.sonson.zettaiexplorer.domain.tagNamespace
import com.sonson.zettaiexplorer.domain.tagValue

// The tag filter of a library panel: the fold state, the namespace rows and the tag chips.

/** Which namespace is open in a panel, which one shows all its tags, and what is typed to find one. */
@Stable
class TagFoldState(private val opened: MutableState<String?>, private val all: MutableState<String?>, private val typed: MutableState<String>) {
    val open: String? get() = opened.value
    val expanded: String? get() = all.value
    var query: String
        get() = typed.value
        set(value) {
            typed.value = value
        }

    fun toggle(namespace: String) {
        opened.value = if (opened.value == namespace) null else namespace
        all.value = null
        typed.value = ""
    }

    fun expand(namespace: String) {
        all.value = namespace
        typed.value = ""
    }
}

@Composable
fun rememberTagFoldState(): TagFoldState {
    val opened = rememberSaveable { mutableStateOf<String?>(null) }
    val all = rememberSaveable { mutableStateOf<String?>(null) }
    val typed = rememberSaveable { mutableStateOf("") }
    return remember { TagFoldState(opened, all, typed) }
}

/** Low on purpose: a panel in landscape shows few lines. */
private val TagRowHeight = 40.dp

/** A dashed outline: what stands for the absence of a tag, told apart from the tags without a colour of its own. */
private fun Modifier.dashedOutline(color: Color): Modifier = drawBehind {
    val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
    drawRoundRect(color, cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = dashes))
}

/**
 * The tags that narrow a library: the plain ones as chips, then one line per namespace that opens onto its values, as chips
 * when they are short and one per line when they are not (see [foldTags]). A namespace holding a chosen tag stays open.
 * [without] gives how many items carry no tag of a namespace; when it is there, "None" is offered first.
 */
fun LazyListScope.tagFilterChips(
    tags: List<String>,
    chosen: (String) -> Boolean,
    fold: TagFoldState,
    onToggle: (String) -> Unit,
    count: (String) -> String? = { null },
    usage: (String) -> Int = { 0 },
    without: ((String) -> Int)? = null,
) {
    if (tags.isEmpty()) return
    val byNamespace = tags.groupBy(::tagNamespace).toSortedMap()
    fun name(tag: String, short: String) = short + count(tag)?.let { "  $it" }.orEmpty()
    byNamespace[""]?.let { plain ->
        panelChips("tags") { plain.forEach { tag -> PanelChip(name(tag, "#$tag"), chosen(tag)) { onToggle(tag) } } }
    }
    byNamespace.keys.filter { it.isNotEmpty() }.forEach { namespace ->
        val values = byNamespace.getValue(namespace)
        val none = noTagOf(namespace)
        val shown = namespace == fold.open || values.any(chosen) || chosen(none)
        item(key = "ns:$namespace") { NamespaceRow(namespace, values.size, shown) { fold.toggle(namespace) } }
        if (!shown) return@forEach
        val folded = foldTags(values, usage, chosen, expanded = fold.expanded == namespace, query = fold.query)
        val missing = without?.invoke(namespace) ?: 0
        val offerNone = missing > 0 || chosen(none)
        if (folded.searchable) {
            item(key = "ns-search:$namespace") {
                OutlinedTextField(
                    value = fold.query,
                    onValueChange = { fold.query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.tag_search_in, namespace)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
        if (folded.asList) {
            if (offerNone) item(key = "ns-none:$namespace") { TagRow(stringResource(R.string.tag_none), missing.toString(), chosen(none), dashed = true) { onToggle(none) } }
            items(folded.tags, key = { "tag:$it" }) { tag -> TagRow(tagValue(tag), count(tag), chosen(tag)) { onToggle(tag) } }
        } else {
            panelChips("ns-values:$namespace") {
                if (offerNone) NoneChip(missing, chosen(none)) { onToggle(none) }
                folded.tags.forEach { tag -> PanelChip(name(tag, tagValue(tag)), chosen(tag)) { onToggle(tag) } }
            }
        }
        if (folded.hidden > 0) item(key = "ns-more:$namespace") { MoreRow(folded.hidden) { fold.expand(namespace) } }
    }
}

@Composable
private fun NamespaceRow(namespace: String, values: Int, open: Boolean, onClick: () -> Unit) {
    val state = stringResource(if (open) R.string.fold_open else R.string.fold_closed)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).semantics { stateDescription = state }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(namespace, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(values.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(
            if (open) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.padding(start = 12.dp).size(24.dp),
        )
    }
}

@Composable
private fun TagRow(name: String, count: String?, on: Boolean, dashed: Boolean = false, onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = if (dashed) 2.dp else 0.dp)
            .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .then(if (dashed) Modifier.dashedOutline(outline) else Modifier)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
            .heightIn(min = TagRowHeight)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (on) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "None" among chips: a chip in outline, dashed, a little brighter than the tags. */
@Composable
private fun NoneChip(missing: Int, on: Boolean, onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    Box(Modifier.heightIn(min = 48.dp).toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() }), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.tag_none) + "  $missing",
            modifier = Modifier
                .background(if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .dashedOutline(outline)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MoreRow(hidden: Int, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = TagRowHeight).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
        Text(pluralStringResource(R.plurals.tag_more, hidden, hidden), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
