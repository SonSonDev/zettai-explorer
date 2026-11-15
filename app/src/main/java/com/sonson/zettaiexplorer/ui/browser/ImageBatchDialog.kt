package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.BatchFormat
import com.sonson.zettaiexplorer.domain.BatchSize
import com.sonson.zettaiexplorer.domain.ImageBatchOptions
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton

/**
 * Asks what a batch of [count] pictures should do: their size, their format, and whether the place they were taken is left out. The copies are
 * made next to the originals, which are never touched; the button stays off until something is asked (otherwise the batch would only copy).
 */
@Composable
fun ImageBatchDialog(count: Int, onConfirm: (ImageBatchOptions) -> Unit, onDismiss: () -> Unit) {
    var size by rememberSaveable { mutableStateOf(BatchSize.Original) }
    var format by rememberSaveable { mutableStateOf(BatchFormat.Keep) }
    var withoutLocation by rememberSaveable { mutableStateOf(false) }
    val options = ImageBatchOptions(size, format, withoutLocation)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.imagebatch_title, count, count)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.imagebatch_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Section(R.string.imagebatch_size) {
                    BatchSize.entries.forEach { choice ->
                        FilterChip(selected = size == choice, onClick = { size = choice }, label = { Text(sizeLabel(choice)) })
                    }
                }
                Section(R.string.imagebatch_format) {
                    BatchFormat.entries.forEach { choice ->
                        FilterChip(selected = format == choice, onClick = { format = choice }, label = { Text(formatLabel(choice)) })
                    }
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Switch) { withoutLocation = !withoutLocation },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.imagebatch_no_location), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = withoutLocation, onCheckedChange = null)
                }
            }
        },
        confirmButton = {
            SecondaryButton(onClick = { onConfirm(options) }, enabled = !options.isNoop) { Text(stringResource(R.string.imagebatch_confirm)) }
        },
        dismissButton = { QuietButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Section(title: Int, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 2.dp),
        ) { chips() }
    }
}

@Composable
private fun sizeLabel(size: BatchSize): String = when {
    size.percent != null -> stringResource(R.string.imagebatch_percent, size.percent)
    size.longSide != null -> stringResource(R.string.imagebatch_pixels, size.longSide)
    else -> stringResource(R.string.imagebatch_original)
}

@Composable
private fun formatLabel(format: BatchFormat): String = stringResource(
    when (format) {
        BatchFormat.Keep -> R.string.imagebatch_format_keep
        BatchFormat.Jpeg -> R.string.imagebatch_format_jpeg
        BatchFormat.Png -> R.string.imagebatch_format_png
        BatchFormat.Webp -> R.string.imagebatch_format_webp
    },
)
