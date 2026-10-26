package com.sonson.zettaiexplorer.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.playback.PlayerController
import com.sonson.zettaiexplorer.playback.PlayerState
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/** A thin bar at the foot of the explorer while a queue is loaded: title, play or pause, close; a tap opens the player. Nothing when idle. */
@Composable
fun MiniPlayer(controller: PlayerController, onOpen: () -> Unit, padNavigationBar: Boolean = true, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    if (state.active) MiniPlayerContent(state, onOpen, controller::togglePlay, controller::close, modifier.then(if (padNavigationBar) Modifier.navigationBarsPadding() else Modifier))
}

@Composable
fun MiniPlayerContent(state: PlayerState, onOpen: () -> Unit, onTogglePlay: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    // The modifier goes inside the surface so a navigation-bar padding is painted in the surface colour too.
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(modifier) {
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClickLabel = stringResource(R.string.player_open), onClick = onOpen).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Glyphs.Audio, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(state.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.artist.isNotEmpty()) {
                        Text(
                            state.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        if (state.playing) Glyphs.Pause else Glyphs.Play,
                        contentDescription = stringResource(if (state.playing) R.string.video_pause else R.string.video_play),
                    )
                }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.player_close)) }
            }
        }
    }
}

private val previewState = PlayerState(active = true, playing = true, title = "Gymnopédie No. 1", artist = "Erik Satie")

@Preview(showBackground = true)
@Composable
private fun MiniPlayerPreview() {
    ZettaiExplorerTheme(darkTheme = false) { MiniPlayerContent(previewState, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun MiniPlayerDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { MiniPlayerContent(previewState, {}, {}, {}) }
}
