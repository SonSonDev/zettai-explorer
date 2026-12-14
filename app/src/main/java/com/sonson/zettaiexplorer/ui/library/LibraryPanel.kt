package com.sonson.zettaiexplorer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.libraries
import com.sonson.zettaiexplorer.domain.tagNamespace
import com.sonson.zettaiexplorer.domain.tagValue
import com.sonson.zettaiexplorer.ui.browser.glyph
import com.sonson.zettaiexplorer.ui.browser.label
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** Opens the panel of the library on screen; null when the panel is already there (a wide window). */
val LocalSectionMenu = staticCompositionLocalOf<(() -> Unit)?> { null }

/** The top bar's menu button of a library. Nothing when its panel is fixed beside the page. */
@Composable
fun SectionMenuButton() {
    val open = LocalSectionMenu.current ?: return
    IconButton(onClick = open) { Icon(Glyphs.Menu, contentDescription = stringResource(R.string.library_menu)) }
}

/**
 * Where the section bar leads: the other libraries, in the home page's order ([layout]), and back to the explorer. [inPanel] is false
 * when the bar sits at the bottom of the screen instead.
 */
class LibraryLinks(val layout: HomeLayout, val onOpenLibrary: (HomeEntry) -> Unit, val onExplorer: () -> Unit, val inPanel: Boolean = true)

/** The bar that switches between the explorer ([current] null) and the libraries. */
@Composable
fun SectionBar(links: LibraryLinks, current: HomeEntry?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth()) {
            SectionTab(stringResource(R.string.library_explorer), Glyphs.Home, current == null, Modifier.weight(1f), links.onExplorer)
            links.layout.libraries(current).forEach { other ->
                SectionTab(stringResource(other.label()), other.glyph(), other == current, Modifier.weight(1f)) {
                    if (other != current) links.onOpenLibrary(other)
                }
            }
        }
    }
}

/**
 * The frame of a library's panel: its name, its own rows ([content]), then the [SectionBar], which stays in place at the bottom. The shape of a control says what it does: a tall row changes the view, chips
 * narrow it, a row of joined buttons sets how it looks, the bottom bar changes library.
 */
@Composable
fun LibraryPanel(library: HomeEntry, links: LibraryLinks, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    Column(modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "title") {
                Text(stringResource(library.label()), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp))
            }
            content()
        }
        if (links.inPanel) SectionBar(links, library)
    }
}

@Composable
private fun SectionTab(label: String, icon: ImageVector, current: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val color = if (current) accent else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = current }
            .drawBehind { if (current) drawRect(accent, size = Size(size.width, 2.dp.toPx())) }
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A view of the library: a tall row with its icon; the one on screen has the accent bar and tint. */
fun LazyListScope.panelView(key: String, label: Int, icon: ImageVector, current: Boolean, onClick: () -> Unit) {
    item(key = key) {
        val accent = MaterialTheme.colorScheme.primary
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Tab, onClick = onClick)
                .semantics { selected = current }
                .background(if (current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                .drawBehind { if (current) drawRect(accent, size = Size(3.dp.toPx(), size.height)) }
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val color = if (current) accent else MaterialTheme.colorScheme.onSurfaceVariant
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A rule and a title in spaced capitals above a group of controls; [detail] names what is chosen when the controls only show icons. */
fun LazyListScope.panelHeading(key: String, text: Int, detail: Int? = null) {
    item(key = key) {
        val chosen = detail?.let { " · " + stringResource(it) }.orEmpty()
        Column {
            HorizontalDivider(Modifier.padding(top = 12.dp))
            Text(
                (stringResource(text) + chosen).uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
            )
        }
    }
}

/** One choice among a few, as joined buttons: their name, or [icon] alone when names would not fit (then read out by name). */
fun <T> LazyListScope.panelChoice(
    key: String,
    values: List<T>,
    current: T?,
    label: (T) -> Int,
    icon: ((T) -> ImageVector)? = null,
    onChoose: (T) -> Unit,
) {
    item(key = key) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            values.forEachIndexed { index, value ->
                val name = stringResource(label(value))
                SegmentedButton(
                    selected = value == current,
                    onClick = { onChoose(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, values.size, MaterialTheme.shapes.small),
                    icon = {},
                ) {
                    if (icon != null) {
                        Icon(icon(value), contentDescription = null, modifier = Modifier.size(24.dp).semantics { contentDescription = name })
                    } else {
                        Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** On/off filters, side by side and wrapping. */
@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.panelChips(key: String, chips: @Composable () -> Unit) {
    item(key = key) {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

@Composable
fun PanelChip(label: String, on: Boolean, icon: ImageVector? = null, onClick: () -> Unit) {
    FilterChip(
        selected = on,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null, modifier = Modifier.size(18.dp)) } },
    )
}

/**
 * The tags that narrow a library, as chips: the plain ones together, then one chip per namespace that opens onto its values.
 * [open] is the namespace shown open; a namespace holding a chosen tag stays open.
 */
fun LazyListScope.tagFilterChips(
    tags: List<String>,
    chosen: (String) -> Boolean,
    open: String?,
    onOpen: (String?) -> Unit,
    onToggle: (String) -> Unit,
    count: (String) -> String? = { null },
) {
    if (tags.isEmpty()) return
    val byNamespace = tags.groupBy(::tagNamespace).toSortedMap()
    val namespaces = byNamespace.keys.filter { it.isNotEmpty() }
    fun name(tag: String, short: String) = short + count(tag)?.let { "  $it" }.orEmpty()
    panelChips("tags") {
        byNamespace[""].orEmpty().forEach { tag -> PanelChip(name(tag, "#$tag"), chosen(tag)) { onToggle(tag) } }
        namespaces.forEach { namespace ->
            val shown = namespace == open || byNamespace.getValue(namespace).any(chosen)
            PanelChip("$namespace ${if (shown) "▾" else "▸"}", false) { onOpen(if (open == namespace) null else namespace) }
        }
    }
    namespaces.forEach { namespace ->
        val values = byNamespace.getValue(namespace)
        if (namespace == open || values.any(chosen)) {
            item(key = "ns-title:$namespace") {
                Text(
                    "$namespace:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                )
            }
            panelChips("ns:$namespace") {
                values.forEach { tag -> PanelChip(name(tag, tagValue(tag)), chosen(tag)) { onToggle(tag) } }
            }
        }
    }
}
