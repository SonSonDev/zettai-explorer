package com.sonson.zettaiexplorer.ui.browser

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.backup.DataTransfer
import com.sonson.zettaiexplorer.data.backup.ImportResult
import com.sonson.zettaiexplorer.data.backup.MaxImportBytes
import kotlinx.coroutines.launch
import java.io.File

/** The two menu entries "Export data" and "Import data", wired to the share sheet and the system file picker. */
class DataTransferActions(val onExport: () -> Unit, val onImport: () -> Unit)

@Composable
fun rememberDataTransferActions(transfer: DataTransfer, snackbar: SnackbarHostState): DataTransferActions {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val message = when (val result = transfer.import { readCapped(context, uri) }) {
                is ImportResult.Done -> resources.getString(R.string.import_done, result.favourites, result.tags, result.rules, result.excluded, result.collections, result.sectionFolders, result.comics, result.tidyRules)
                ImportResult.Invalid -> resources.getString(R.string.import_invalid)
                ImportResult.TooNew -> resources.getString(R.string.import_too_new)
            }
            snackbar.showSnackbar(message)
        }
    }
    return DataTransferActions(
        onExport = {
            scope.launch {
                val file = runCatching { transfer.writeExport(File(context.cacheDir, "backup")) }.getOrNull()
                if (file == null || !shareFiles(context, listOf(file))) {
                    snackbar.showSnackbar(resources.getString(R.string.export_failed))
                }
            }
        },
        onImport = { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
    )
}

/** The file's text, or null when it cannot be read or is bigger than [MaxImportBytes]. */
private fun readCapped(context: Context, uri: Uri): String? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val bytes = input.readNBytes(MaxImportBytes + 1)
        if (bytes.size > MaxImportBytes) null else bytes.toString(Charsets.UTF_8)
    }
} catch (_: java.io.IOException) {
    null
} catch (_: SecurityException) {
    null
}
