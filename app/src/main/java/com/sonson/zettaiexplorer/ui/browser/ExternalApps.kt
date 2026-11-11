package com.sonson.zettaiexplorer.ui.browser

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.commonMimeType
import java.io.File

private const val ApkMimeType = "application/vnd.android.package-archive"

private fun uriFor(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

/**
 * Hands [file] to another app (ACTION_VIEW): the system installer for an APK, whatever is installed for other types.
 * Returns false when nothing can open it. An APK also needs the user to allow "install unknown apps" for this app;
 * the system asks on first use.
 */
fun openWithExternalApp(context: Context, file: File): Boolean {
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uriFor(context, file), mimeTypeOf(file))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(view)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

/** Puts [text] on the system clipboard. Android 13 and later show their own confirmation, so the app adds none. */
fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(null, text))
}

/** Opens the system share sheet for [files] (plain files only). Returns false when nothing can receive them. */
fun shareFiles(context: Context, files: List<File>): Boolean {
    if (files.isEmpty()) return false
    val uris = files.map { uriFor(context, it) }
    val mime = commonMimeType(files.map(::mimeTypeOf))
    val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = mime
        if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.first())
        else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
        // The ClipData is what lets the chooser grant read access to every file, not only the first.
        clipData = ClipData.newRawUri(null, uris.first()).also { clip -> uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) } }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return try {
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser_title)))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun mimeTypeOf(file: File): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
        ?: if (file.extension.equals("apk", ignoreCase = true)) ApkMimeType else "application/octet-stream"
