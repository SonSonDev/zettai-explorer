package com.sonson.zettaiexplorer.ui.batchrename

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.domain.BatchItem
import com.sonson.zettaiexplorer.domain.BatchPlan
import com.sonson.zettaiexplorer.domain.BatchProblem
import com.sonson.zettaiexplorer.domain.BatchRow
import com.sonson.zettaiexplorer.domain.NumberStyle
import com.sonson.zettaiexplorer.domain.RenamePart
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/** The batch rename page: the form on top, the result for every item below, the button at the foot. [onClose] says whether any name changed. */
@Composable
fun BatchRenameScreen(viewModel: BatchRenameViewModel, onClose: (changed: Boolean) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val phase = state.phase
    // Back is refused while the names are being changed: the work goes on either way, this only keeps the report in view.
    BackHandler(enabled = phase is BatchPhase.Applying) {}
    BatchRenameContent(
        state = state,
        onEdit = viewModel::edit,
        onApply = viewModel::apply,
        onBack = { onClose(false) },
    )
    when (phase) {
        BatchPhase.Editing -> Unit
        is BatchPhase.Applying -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.batch_applying, phase.done, phase.total)) },
            text = { LinearProgressIndicator(progress = { if (phase.total == 0) 0f else phase.done.toFloat() / phase.total }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
        is BatchPhase.Done -> AlertDialog(
            onDismissRequest = { onClose(phase.renamed > 0) },
            title = { Text(stringResource(R.string.batch_done_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pluralStringResource(R.plurals.batch_done_body, phase.renamed, phase.renamed))
                    if (phase.failed.isNotEmpty()) {
                        Text(stringResource(R.string.batch_done_failed), color = MaterialTheme.colorScheme.error)
                        phase.failed.take(MaxFailuresShown).forEach { Text("• $it", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            },
            confirmButton = { QuietButton(onClick = { onClose(phase.renamed > 0) }) { Text(stringResource(R.string.batch_done_close)) } },
        )
    }
}

private const val MaxFailuresShown = 8

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BatchRenameContent(state: BatchRenameState, onEdit: ((BatchForm) -> BatchForm) -> Unit, onApply: () -> Unit, onBack: () -> Unit) {
    val count = state.plan.rows.size
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(pluralStringResource(R.plurals.batch_title, count, count)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up)) }
                },
            )
        },
        bottomBar = { ApplyBar(state, onApply) },
        modifier = Modifier.imePadding(),
    ) { padding ->
        // One scrolling list for the form and the result, so a large font or the keyboard never hides the result for good.
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            item("form") { FormSection(state.form, onEdit) }
            item("divider") { HorizontalDivider(Modifier.padding(top = 8.dp)) }
            items(state.plan.rows, key = { it.item.path }) { row -> ResultRow(row) }
        }
    }
}

@Composable
private fun ApplyBar(state: BatchRenameState, onApply: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (state.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 8.dp))
            } else {
                val bad = state.plan.problemCount > 0
                Text(
                    stringResource(R.string.batch_summary, state.plan.changeCount, state.plan.problemCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (bad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            PrimaryButton(onClick = onApply, enabled = state.canApply, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(pluralStringResource(R.plurals.batch_apply, state.plan.changeCount, state.plan.changeCount))
            }
        }
    }
}

@Composable
private fun FormSection(form: BatchForm, onEdit: ((BatchForm) -> BatchForm) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val modes = listOf(
            BatchMode.Replace to R.string.batch_mode_replace,
            BatchMode.Add to R.string.batch_mode_add,
            BatchMode.Format to R.string.batch_mode_format,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = form.mode == mode,
                    onClick = { onEdit { it.copy(mode = mode) } },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                ) { Text(stringResource(label), maxLines = 1) }
            }
        }
        when (form.mode) {
            BatchMode.Replace -> {
                Field(form.find, R.string.batch_find) { v -> onEdit { it.copy(find = v) } }
                Field(form.replaceWith, R.string.batch_replace_with) { v -> onEdit { it.copy(replaceWith = v) } }
                Chips(
                    selected = form.part,
                    options = listOf(
                        RenamePart.Name to R.string.batch_part_name,
                        RenamePart.Extension to R.string.batch_part_extension,
                        RenamePart.Both to R.string.batch_part_both,
                    ),
                ) { v -> onEdit { it.copy(part = v) } }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.batch_ignore_case), Modifier.weight(1f))
                    Switch(checked = form.ignoreCase, onCheckedChange = { v -> onEdit { it.copy(ignoreCase = v) } })
                }
            }
            BatchMode.Add -> {
                Field(form.addText, R.string.batch_add_text) { v -> onEdit { it.copy(addText = v) } }
                Chips(
                    selected = form.addAtEnd,
                    options = listOf(false to R.string.batch_add_before, true to R.string.batch_add_after),
                ) { v -> onEdit { it.copy(addAtEnd = v) } }
            }
            BatchMode.Format -> {
                Field(form.formatName, R.string.batch_format_name) { v -> onEdit { it.copy(formatName = v) } }
                Chips(
                    selected = form.formatStyle,
                    options = listOf(
                        NumberStyle.Index to R.string.batch_style_index,
                        NumberStyle.Counter to R.string.batch_style_counter,
                        NumberStyle.Date to R.string.batch_style_date,
                        NumberStyle.DateTime to R.string.batch_style_datetime,
                    ),
                ) { v -> onEdit { it.copy(formatStyle = v) } }
                if (form.formatStyle == NumberStyle.Index || form.formatStyle == NumberStyle.Counter) {
                    Field(form.formatStart, R.string.batch_start, KeyboardType.Number) { v ->
                        onEdit { it.copy(formatStart = v.filter(Char::isDigit).take(MaxStartDigits)) }
                    }
                }
                Chips(
                    selected = form.formatNumberAtEnd,
                    options = listOf(true to R.string.batch_number_after, false to R.string.batch_number_before),
                ) { v -> onEdit { it.copy(formatNumberAtEnd = v) } }
            }
        }
    }
}

private const val MaxStartDigits = 6

@Composable
private fun Field(value: String, label: Int, keyboard: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A row of exclusive choices; chips rather than radio buttons so four of them fit one line on a phone, and wrap beyond. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun <T> Chips(selected: T, options: List<Pair<T, Int>>, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
        }
    }
}

@Composable
private fun ResultRow(row: BatchRow) {
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.Center) {
        Text(
            row.item.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        when {
            row.problem != null -> {
                Text(row.newName, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(stringResource(row.problem.message()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            row.changed -> Text("→ " + row.newName, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            else -> Text(stringResource(R.string.batch_unchanged), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun BatchProblem.message(): Int = when (this) {
    BatchProblem.Empty -> R.string.rename_error_empty
    BatchProblem.InvalidChars -> R.string.rename_error_chars
    BatchProblem.ReservedDots -> R.string.rename_error_dots
    BatchProblem.TooLong -> R.string.rename_error_long
    BatchProblem.Taken -> R.string.rename_error_taken
    BatchProblem.Duplicate -> R.string.batch_error_duplicate
}

private val previewItems = listOf("IMG_0001.jpg", "IMG_0002.jpg", "Notes.txt").map { BatchItem("/d/$it", it, false, 0L) }

private val previewState = BatchRenameState(
    form = BatchForm(mode = BatchMode.Format, formatName = "Trip"),
    plan = BatchPlan(
        listOf(
            BatchRow(previewItems[0], "Trip 01.jpg", null),
            BatchRow(previewItems[1], "Trip 02.jpg", null),
            BatchRow(previewItems[2], "Notes.txt", BatchProblem.Taken),
        ),
    ),
    loading = false,
)

@Preview(showBackground = true)
@Composable
private fun BatchRenamePreview() {
    ZettaiExplorerTheme(darkTheme = false) { BatchRenameContent(previewState, {}, {}, {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun BatchRenameDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { BatchRenameContent(previewState, {}, {}, {}) }
}
