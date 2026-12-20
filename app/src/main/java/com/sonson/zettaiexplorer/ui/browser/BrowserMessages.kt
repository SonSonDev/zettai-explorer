package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.archive.archiveMessage

// The explorer's one-shot events (failures, results of a paste or an archive) shown as snackbars.

/** Turns one-shot events into snackbars. */
@Composable
internal fun BrowserMessages(viewModel: BrowserViewModel, host: SnackbarHostState, onEditText: (String) -> Unit) {
    val resources = LocalResources.current
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.DeleteFailed ->
                    host.showSnackbar(resources.getQuantityString(R.plurals.delete_failed, event.count, event.count))
                is BrowserEvent.PasteCancelled ->
                    host.showSnackbar(resources.getString(R.string.paste_cancelled, event.done, event.total))
                BrowserEvent.RenameFailed -> host.showSnackbar(resources.getString(R.string.rename_failed))
                BrowserEvent.AlreadyThere -> host.showSnackbar(resources.getString(R.string.gallery_already_there))
                BrowserEvent.NewFolderFailed -> host.showSnackbar(resources.getString(R.string.new_folder_failed))
                is BrowserEvent.NewFileCreated -> onEditText(event.path)
                is BrowserEvent.RuleSaved -> host.showSnackbar(resources.getString(R.string.rule_saved, event.name))
                is BrowserEvent.DestinationUnavailable ->
                    host.showSnackbar(resources.getString(R.string.rule_destination_failed, event.path))
                is BrowserEvent.FavouriteMissing -> {
                    val result = host.showSnackbar(
                        message = resources.getString(R.string.favourite_missing_message),
                        actionLabel = resources.getString(R.string.favourite_remove),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.removeFavourite(event.path)
                }
                is BrowserEvent.ArchiveFinished -> host.showSnackbar(archiveMessage(context, event.result))
                is BrowserEvent.Pasted -> {
                    val r = event.result
                    val message = if (r.failures.isEmpty()) {
                        resources.getString(R.string.paste_done, r.done, r.skipped)
                    } else {
                        resources.getString(R.string.paste_failed, r.done, r.skipped, r.failures.size)
                    }
                    host.showSnackbar(message)
                }
            }
        }
    }
}
