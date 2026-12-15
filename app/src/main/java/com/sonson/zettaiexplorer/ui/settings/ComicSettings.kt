package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.ComicDefaults
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicReading
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.ui.viewer.comic.Choice
import com.sonson.zettaiexplorer.ui.viewer.comic.FillRow
import com.sonson.zettaiexplorer.ui.viewer.comic.landscapeLabel
import com.sonson.zettaiexplorer.ui.viewer.comic.pagesLabel
import com.sonson.zettaiexplorer.ui.viewer.comic.readingLabel
import com.sonson.zettaiexplorer.ui.viewer.comic.turnLabel

/** The reading defaults of every comic; the reading panel of a comic can set its own apart from them. */
@Composable
internal fun ComicDefaultsSection(defaults: ComicDefaults, viewModel: SettingsViewModel) {
    Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(6.dp)) {
        Label(R.string.comic_reading_direction)
        Choice(ComicReading.entries, defaults.reading, ::readingLabel, viewModel::setComicReading)
        Label(R.string.comic_pages)
        Choice(ComicPages.entries, defaults.pages, ::pagesLabel, viewModel::setComicPages)
        Label(R.string.comic_turn)
        Choice(ComicTurn.entries, defaults.turn, ::turnLabel, viewModel::setComicTurn)
        Label(R.string.comic_in_landscape)
        Choice(ComicLandscape.entries, defaults.landscape, ::landscapeLabel, viewModel::setComicLandscape)
        Label(R.string.comic_fill_default)
        FillRow(defaults.fill, { fill -> if (fill != null) viewModel.setComicFill(fill) }, withDefault = false)
    }
    SwitchRow(R.string.comic_first_alone, defaults.firstAlone, viewModel::setComicFirstAlone)
}

@Composable
private fun Label(text: Int) = Text(
    stringResource(text).uppercase(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
