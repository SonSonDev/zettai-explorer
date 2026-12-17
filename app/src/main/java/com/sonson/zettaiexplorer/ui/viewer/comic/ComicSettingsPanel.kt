package com.sonson.zettaiexplorer.ui.viewer.comic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import com.sonson.zettaiexplorer.domain.ComicFill
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicSide
import com.sonson.zettaiexplorer.domain.ComicTurn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.ComicReading

/** What the panel shows. [alone] lists, for the pages on screen that can be marked, whether each one is. */
class ComicPanelState(
    val layout: ComicLayout,
    val reading: ComicReading,
    val landscape: ComicLandscape,
    val pages: ComicPages,
    val turn: ComicTurn,
    val firstAlone: Boolean,
    /** The pages of the screen that a spread does not already fill, in reading order. */
    val markable: List<Int>,
    val alone: Set<Int>,
    val side: ComicSide,
    /** The own colour of this comic for the plain page beside a page alone; null follows [fillDefault]. */
    val fill: ComicFill?,
    /** Whether this comic sets some reading choice apart from the defaults of the Settings. */
    val hasOwnReading: Boolean,
    /** The page on screen when it can be taken out of the comic (one page on screen, comic not in the vault); null hides the button. */
    val removablePage: Int? = null,
    /** The page on screen when it is alone and not a double page, else null. */
    val pageAlone: Int?,
    val pageSide: Map<Int, ComicSide>,
)

class ComicPanelActions(
    val onReading: (ComicReading) -> Unit,
    val onLandscape: (ComicLandscape) -> Unit,
    val onPages: (ComicPages) -> Unit,
    val onTurn: (ComicTurn) -> Unit,
    val onFirstAlone: (Boolean) -> Unit,
    val onAlone: (page: Int, alone: Boolean) -> Unit,
    val onSide: (ComicSide) -> Unit,
    val onFill: (ComicFill?) -> Unit,
    val onUseDefaults: () -> Unit,
    val onRemovePage: () -> Unit = {},
    val onPageSide: (page: Int, ComicSide) -> Unit,
)

/**
 * How the comic is read, changed while the page stays readable behind: the direction (top to bottom is the vertical scroll),
 * one page or two facing pages, and what a screen wider than tall shows. Every choice is applied and kept at once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComicSettingsPanel(state: ComicPanelState, actions: ComicPanelActions, modifier: Modifier = Modifier) {
    val sideways = state.layout == ComicLayout.Sideways
    Column(modifier.padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(6.dp)) {
        Caption(R.string.comic_reading_direction)
        Choice(
            values = ComicReading.entries,
            selected = state.reading,
            label = {
                when (it) {
                    ComicReading.TopToBottom -> R.string.comic_direction_top_to_bottom
                    ComicReading.LeftToRight -> R.string.comic_left_to_right
                    ComicReading.RightToLeft -> R.string.comic_right_to_left
                }
            },
            // The horizontal strip only goes sideways: a vertical scroll would change nothing on screen.
            enabled = { !sideways || it != ComicReading.TopToBottom },
            onSelect = actions.onReading,
        )
        Caption(R.string.comic_pages)
        Choice(
            values = ComicPages.entries,
            selected = state.pages,
            label = { if (it == ComicPages.Single) R.string.comic_pages_one else R.string.comic_pages_two },
            // Facing pages are a page-by-page layout: neither strip has them.
            enabled = { state.layout == ComicLayout.Paged || state.layout == ComicLayout.Double },
            onSelect = actions.onPages,
        )
        Caption(R.string.comic_turn)
        Choice(
            values = ComicTurn.entries,
            selected = state.turn,
            label = {
                when (it) {
                    ComicTurn.None -> R.string.comic_turn_none
                    ComicTurn.Slide -> R.string.comic_turn_slide
                    ComicTurn.Fade -> R.string.comic_turn_fade
                    ComicTurn.Curl -> R.string.comic_turn_curl
                }
            },
            // The strips scroll: there is no page to turn.
            enabled = { state.layout == ComicLayout.Paged || state.layout == ComicLayout.Double },
            onSelect = actions.onTurn,
        )
        if (state.layout == ComicLayout.Double) {
            Toggle(R.string.comic_first_alone, state.firstAlone, actions.onFirstAlone)
            Caption(R.string.comic_alone_pages)
            // A fixed line, so the panel keeps its height when the screen shows one page, two, or a spread.
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                state.markable.forEach { page ->
                    FilterChip(
                        selected = page in state.alone,
                        onClick = { actions.onAlone(page, page !in state.alone) },
                        label = { Text(stringResource(R.string.comic_alone_page, page + 1)) },
                    )
                }
            }
            Caption(R.string.comic_side)
            Choice(
                values = ComicSide.entries,
                selected = state.side,
                label = {
                    when (it) {
                        ComicSide.Natural -> R.string.comic_side_natural
                        ComicSide.Left -> R.string.comic_side_left
                        ComicSide.Right -> R.string.comic_side_right
                    }
                },
                onSelect = actions.onSide,
            )
            state.pageAlone?.let { page ->
                Text(
                    stringResource(R.string.comic_page_side, page + 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Choice(
                    values = ComicSide.entries,
                    selected = state.pageSide[page] ?: ComicSide.Natural,
                    label = {
                        when (it) {
                            ComicSide.Natural -> R.string.comic_side_follow
                            ComicSide.Left -> R.string.comic_side_left
                            ComicSide.Right -> R.string.comic_side_right
                        }
                    },
                    onSelect = { actions.onPageSide(page, it) },
                )
            }
            Caption(R.string.comic_fill_this)
            FillRow(state.fill, actions.onFill, withDefault = true)
        }
        Caption(R.string.comic_in_landscape)
        Choice(
            values = ComicLandscape.entries,
            selected = state.landscape,
            label = {
                when (it) {
                    ComicLandscape.SameAsPortrait -> R.string.comic_landscape_same
                    ComicLandscape.Strip -> R.string.comic_landscape_strip
                }
            },
            onSelect = actions.onLandscape,
        )
        androidx.compose.material3.TextButton(
            onClick = actions.onUseDefaults,
            enabled = state.hasOwnReading,
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.comic_use_defaults)) }
        state.removablePage?.let { page ->
            androidx.compose.material3.TextButton(
                onClick = actions.onRemovePage,
                colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.comic_remove_this_page, page + 1)) }
        }
    }
}

@Composable
private fun Toggle(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
        Switch(checked, null)
    }
}

@Composable
internal fun <T> Choice(
    values: List<T>,
    selected: T,
    label: (T) -> Int,
    onSelect: (T) -> Unit,
    enabled: (T) -> Boolean = { true },
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        values.forEachIndexed { index, value ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, values.size, MaterialTheme.shapes.small),
                enabled = enabled(value),
                // One height whatever the labels: a name that does not fit is cut, not wrapped.
                modifier = Modifier.height(48.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                icon = {},
            ) {
                Text(
                    stringResource(label(value)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun Caption(text: Int) = Text(
    stringResource(text).uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** The colours of the plain page as round swatches; [withDefault] adds a first chip that follows the default. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FillRow(selected: ComicFill?, onSelect: (ComicFill?) -> Unit, withDefault: Boolean) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (withDefault) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.comic_fill_follow_default)) },
                modifier = Modifier.heightIn(min = 48.dp).padding(end = 4.dp),
            )
        }
        ComicFill.entries.forEach { fill ->
            val name = stringResource(
                when (fill) {
                    ComicFill.White -> R.string.comic_fill_white
                    ComicFill.Black -> R.string.comic_fill_black
                    ComicFill.Paper -> R.string.comic_fill_paper
                    ComicFill.Gray -> R.string.comic_fill_gray
                },
            )
            val on = fill == selected
            Box(
                Modifier
                    .size(48.dp)
                    .selectable(on, role = Role.RadioButton, onClick = { onSelect(fill) })
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(fill.argb))
                        .border(
                            if (on) 3.dp else 1.dp,
                            if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            CircleShape,
                        ),
                )
            }
        }
    }
}

internal fun readingLabel(reading: ComicReading) = when (reading) {
    ComicReading.TopToBottom -> R.string.comic_direction_top_to_bottom
    ComicReading.LeftToRight -> R.string.comic_left_to_right
    ComicReading.RightToLeft -> R.string.comic_right_to_left
}

internal fun pagesLabel(pages: ComicPages) = if (pages == ComicPages.Single) R.string.comic_pages_one else R.string.comic_pages_two

internal fun turnLabel(turn: ComicTurn) = when (turn) {
    ComicTurn.None -> R.string.comic_turn_none
    ComicTurn.Slide -> R.string.comic_turn_slide
    ComicTurn.Fade -> R.string.comic_turn_fade
    ComicTurn.Curl -> R.string.comic_turn_curl
}

internal fun landscapeLabel(choice: ComicLandscape) = when (choice) {
    ComicLandscape.SameAsPortrait -> R.string.comic_landscape_same
    ComicLandscape.Strip -> R.string.comic_landscape_strip
}
