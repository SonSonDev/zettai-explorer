package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R

/**
 * Tags of the selection: every tag in use with a check (all selected items carry it), a dash (some do) or nothing; a tap
 * adds or removes it on the whole selection. The field creates a new tag. The dialog shows the live [state], so a change
 * is visible at once.
 */
@Composable
fun TagDialog(state: BrowserState, onToggle: (String) -> Unit, onCreate: (String) -> Unit, onDone: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.tags_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val tags = state.allTags
                if (tags.isEmpty()) {
                    Text(stringResource(R.string.tags_none), style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                        tags.forEach { name ->
                            val carrying = state.selection.count { name in state.tags[it].orEmpty() }
                            val check = when (carrying) {
                                0 -> ToggleableState.Off
                                state.selection.size -> ToggleableState.On
                                else -> ToggleableState.Indeterminate
                            }
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onToggle(name) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TriStateCheckbox(state = check, onClick = null)
                                Text(name, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text(stringResource(R.string.tags_new_hint)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        enabled = typed.isNotBlank(),
                        onClick = {
                            onCreate(typed)
                            typed = ""
                        },
                    ) { Text(stringResource(R.string.tags_add)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.tags_done)) } },
    )
}
