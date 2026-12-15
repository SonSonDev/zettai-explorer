package com.sonson.zettaiexplorer.ui.library

import com.sonson.zettaiexplorer.domain.foldTags
import com.sonson.zettaiexplorer.domain.noTagOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.Switch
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
class LibraryLinks(
    val layout: HomeLayout,
    val onOpenLibrary: (HomeEntry) -> Unit,
    val onExplorer: () -> Unit,
    val inPanel: Boolean = true,
    /** The vault, after unlocking it, and the Settings: reachable from the foot of every panel. */
    val onVault: () -> Unit = {},
    val onSettings: () -> Unit = {},
)

/** Two quiet rows at the foot of a panel, above the section bar: the vault and the Settings. */
@Composable
fun PanelFooter(onVault: () -> Unit, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        FooterRow(stringResource(R.string.vault_title), Glyphs.Padlock, onVault)
        FooterRow(stringResource(R.string.settings_title), Glyphs.Sliders, onSettings)
    }
}

@Composable
private fun FooterRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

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
        PanelFooter(links.onVault, links.onSettings)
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

/** A row with a switch for an on/off choice of the library, such as showing only the vault. */
fun LazyListScope.panelSwitch(key: String, label: Int, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    item(key = key) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(checked, role = Role.Switch, onValueChange = onChange)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Switch(checked, null)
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
