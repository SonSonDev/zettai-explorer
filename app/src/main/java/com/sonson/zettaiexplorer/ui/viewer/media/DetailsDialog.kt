package com.sonson.zettaiexplorer.ui.viewer.media

import android.text.format.DateUtils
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
import com.sonson.zettaiexplorer.domain.MediaDetails
import com.sonson.zettaiexplorer.domain.formatCoordinates
import java.io.File
import java.text.DateFormat
import java.util.Date

/** What the file says about itself: only the lines it has an answer for, so a screenshot shows few and a camera picture many. */
@Composable
internal fun DetailsDialog(details: MediaDetails, onClose: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val dateTime = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
    val rows = buildList {
        add(R.string.details_size to Formatter.formatFileSize(context, details.sizeBytes))
        if (details.width != null && details.height != null) {
            add(R.string.details_dimensions to resources.getString(R.string.details_dimensions_value, details.width, details.height))
        }
        details.durationMillis?.let { add(R.string.details_duration to DateUtils.formatElapsedTime(it / 1000)) }
        details.takenMillis?.let { add(R.string.details_taken to dateTime.format(Date(it))) }
        add(R.string.details_modified to dateTime.format(Date(details.modifiedMillis)))
        details.camera?.let { add(R.string.details_camera to it) }
        details.exposure?.let { add(R.string.details_exposure to it) }
        details.location?.let { add(R.string.details_location to formatCoordinates(it)) }
        add(R.string.details_folder to (File(details.path).parent ?: ""))
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.viewer_details)) },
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
