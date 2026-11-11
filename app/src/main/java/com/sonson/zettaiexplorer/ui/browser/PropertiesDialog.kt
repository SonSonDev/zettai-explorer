package com.sonson.zettaiexplorer.ui.browser

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.QuietButton
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * What the explorer knows about one file or folder. A folder's size and contents appear once its tree has been measured; until
 * then the dialog says it is counting.
 */
@Composable
fun PropertiesDialog(info: PropertiesInfo, onClose: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val dateTime = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    val entry = info.entry
    val counting = resources.getString(R.string.properties_calculating)
    val rows = buildList {
        add(R.string.properties_name to entry.name)
        add(R.string.details_size to (info.size?.let { Formatter.formatFileSize(context, it.sizeBytes) } ?: if (entry.isDirectory) counting else Formatter.formatFileSize(context, entry.sizeBytes)))
        if (entry.isDirectory) {
            val contents = info.size?.let {
                resources.getQuantityString(R.plurals.properties_files, it.files, it.files) + " · " +
                    resources.getQuantityString(R.plurals.properties_folders, it.folders, it.folders)
            } ?: counting
            add(R.string.properties_contents to contents)
        }
        add(R.string.details_modified to dateTime.format(Date(entry.modifiedMillis)))
        add(R.string.details_folder to (File(entry.path).parent ?: ""))
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.properties_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                rows.forEach { (label, value) ->
                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
                }
            }
        },
        confirmButton = { QuietButton(onClick = onClose) { Text(stringResource(R.string.details_close)) } },
    )
}
