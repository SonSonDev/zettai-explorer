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
import androidx.compose.ui.semantics.Role
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicTurn
import androidx.compose.foundation.layout.fillMaxWidth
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
)

class ComicPanelActions(
    val onReading: (ComicReading) -> Unit,
    val onLandscape: (ComicLandscape) -> Unit,
    val onPages: (ComicPages) -> Unit,
    val onTurn: (ComicTurn) -> Unit,
    val onFirstAlone: (Boolean) -> Unit,
    val onAlone: (page: Int, alone: Boolean) -> Unit,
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
                    ComicTurn.Flip -> R.string.comic_turn_flip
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
private fun <T> Choice(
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
                modifier = Modifier.heightIn(min = 48.dp),
                icon = {},
            ) {
                Text(stringResource(label(value)), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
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
