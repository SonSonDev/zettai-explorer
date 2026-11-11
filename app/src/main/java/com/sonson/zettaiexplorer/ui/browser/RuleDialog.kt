package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.QuietButton

/** Save the current search as a sort rule: a name, and the destination folder typed relative to the volume. */
@Composable
fun RuleDialog(
    draft: RuleDraft,
    onName: (String) -> Unit,
    onDestination: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rule_save)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = onName,
                    label = { Text(stringResource(R.string.rule_name_hint)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = draft.destination,
                    onValueChange = onDestination,
                    label = { Text(stringResource(R.string.rule_destination_hint)) },
                    singleLine = true,
                    isError = draft.problem != null,
                    supportingText = { if (draft.problem != null) Text(stringResource(R.string.rule_destination_invalid)) },
                )
            }
        },
        confirmButton = {
            PrimaryButton(onClick = onConfirm, enabled = draft.name.isNotBlank() && draft.destination.isNotBlank()) {
                Text(stringResource(R.string.rule_save_confirm))
            }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
