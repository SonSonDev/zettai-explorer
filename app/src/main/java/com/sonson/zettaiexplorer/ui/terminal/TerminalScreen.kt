package com.sonson.zettaiexplorer.ui.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/**
 * The terminal page: the log of command lines and output (selectable, to copy), and under it a field that runs a line. The shell is
 * a plain Android shell without a terminal (see [TerminalViewModel]), so there is no full-screen program and no colour.
 */
@Composable
fun TerminalScreen(viewModel: TerminalViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TerminalContent(
        state = state,
        onSubmit = viewModel::submit,
        onOlder = viewModel::olderCommand,
        onNewer = viewModel::newerCommand,
        onStop = viewModel::stop,
        onClear = viewModel::clear,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalContent(
    state: TerminalState,
    onSubmit: (String) -> Unit,
    onOlder: () -> String?,
    onNewer: () -> String?,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val olderLabel = stringResource(R.string.terminal_older)
    val newerLabel = stringResource(R.string.terminal_newer)
    val listState = rememberLazyListState()
    // The newest line stays in view while the output grows.
    LaunchedEffect(state.lines.lastOrNull()?.id) {
        if (state.lines.isNotEmpty()) listState.scrollToItem(state.lines.lastIndex)
    }
    fun send() {
        if (input.isBlank() || state.running) return
        onSubmit(input)
        input = ""
    }
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.terminal_title))
                        Text(
                            state.dir,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    QuietButton(onClick = onClear, enabled = state.lines.isNotEmpty()) { Text(stringResource(R.string.terminal_clear)) }
                },
            )
        },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.terminal_hint)) },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    // Recall a command run before in this session, inside the field so it keeps the width; the field keeps what was typed when there is nothing to recall.
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { onOlder()?.let { input = it } }) {
                                Text("↑", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { contentDescription = olderLabel })
                            }
                            IconButton(onClick = { onNewer()?.let { input = it } }) {
                                Text("↓", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { contentDescription = newerLabel })
                            }
                        }
                    },
                )
                // The one button is "Stop" while a command runs and "Run" otherwise.
                if (state.running) {
                    QuietButton(onClick = onStop) { Text(stringResource(R.string.terminal_stop)) }
                } else {
                    QuietButton(onClick = ::send, enabled = input.isNotBlank()) { Text(stringResource(R.string.terminal_send)) }
                }
            }
        },
    ) { inner ->
        if (state.lines.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner).padding(24.dp)) {
                Text(
                    stringResource(R.string.terminal_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            SelectionContainer(Modifier.fillMaxSize().padding(inner)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(state.lines, key = { it.id }) { line ->
                        Text(
                            line.text.ifEmpty { " " },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = when (line.kind) {
                                LineKind.Command -> MaterialTheme.colorScheme.primary
                                LineKind.Output -> MaterialTheme.colorScheme.onSurface
                                LineKind.Status -> MaterialTheme.colorScheme.error
                            },
                        )
                    }
                }
            }
        }
    }
}

private val previewState = TerminalState(
    dir = "/storage/emulated/0/Download",
    lines = listOf(
        TerminalLine(0, "Download $ ls", LineKind.Command),
        TerminalLine(1, "notes.txt", LineKind.Output),
        TerminalLine(2, "[exit 1]", LineKind.Status),
    ),
)

@Preview(showBackground = true)
@Composable
private fun TerminalPreview() {
    ZettaiExplorerTheme(darkTheme = false) { TerminalContent(previewState, {}, { null }, { null }, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun TerminalDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { TerminalContent(previewState, {}, { null }, { null }, {}, {}, {}) }
}
