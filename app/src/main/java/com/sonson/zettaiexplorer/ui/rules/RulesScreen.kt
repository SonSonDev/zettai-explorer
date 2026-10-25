package com.sonson.zettaiexplorer.ui.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.rules.RulePreview
import com.sonson.zettaiexplorer.domain.SortRule
import com.sonson.zettaiexplorer.ui.browser.label
import java.io.File

private const val PreviewNames = 5

/** The saved sort rules: a tap shows what the rule would move, then asks to confirm; the move itself is the explorer's paste. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(viewModel: RulesViewModel, onRun: (List<String>, File) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.rules_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val rules = state.rules
            when {
                rules == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                rules.isEmpty() -> Text(
                    stringResource(R.string.rules_empty),
                    Modifier.align(Alignment.Center).padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(rules, key = { it.id }) { rule -> RuleRow(rule, { viewModel.preview(rule) }, { viewModel.askDelete(rule) }) }
                }
            }
        }
    }
    when (val preview = state.preview) {
        null -> Unit
        is RunPreview.Loading -> AlertDialog(
            onDismissRequest = viewModel::dismissPreview,
            title = { Text(preview.rule.name) },
            text = { Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
            confirmButton = {},
            dismissButton = { TextButton(onClick = viewModel::dismissPreview) { Text(stringResource(R.string.action_cancel)) } },
        )
        is RunPreview.Ready -> PreviewDialog(
            preview = preview.preview,
            busy = viewModel.busy,
            onConfirm = {
                viewModel.dismissPreview()
                onRun(preview.preview.entries.map { it.path }, File(preview.preview.rule.destination))
            },
            onDismiss = viewModel::dismissPreview,
        )
    }
    state.confirmDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text(stringResource(R.string.rule_delete_title, rule.name)) },
            text = { Text(stringResource(R.string.rule_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = viewModel::dismissDelete) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun RuleRow(rule: SortRule, onRun: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClick = onRun).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(rule.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val type = rule.type?.let { stringResource(it.label()) + " · " }.orEmpty()
            Text(
                type + rule.query + " → " + File(rule.destination).name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PreviewDialog(preview: RulePreview, busy: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val count = preview.entries.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preview.rule.name) },
        text = {
            Column {
                if (count == 0) {
                    Text(stringResource(R.string.rule_preview_none))
                } else {
                    Text(pluralStringResource(R.plurals.rule_preview_count, count, count, preview.rule.destination))
                    preview.entries.take(PreviewNames).forEach {
                        Text("• " + it.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (count > PreviewNames) Text(pluralStringResource(R.plurals.rule_preview_more, count - PreviewNames, count - PreviewNames))
                    if (!preview.destinationExists) Text(stringResource(R.string.rule_destination_new), Modifier.padding(top = 8.dp))
                    if (busy) Text(stringResource(R.string.rule_busy), Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (count > 0) TextButton(onClick = onConfirm, enabled = !busy) { Text(stringResource(R.string.rule_move)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
