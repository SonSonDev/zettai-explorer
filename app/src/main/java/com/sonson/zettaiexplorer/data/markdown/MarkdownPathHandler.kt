package com.sonson.zettaiexplorer.data.markdown

import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import com.sonson.zettaiexplorer.data.html.FolderPathHandler
import com.sonson.zettaiexplorer.domain.looksUtf8
import com.sonson.zettaiexplorer.domain.servedFile
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

private const val SampleBytes = 64 * 1024

/** Above this size a Markdown file is shown as plain text instead of being parsed (a pathological file must not freeze the viewer). */
private const val MaxRenderedBytes = 4L * 1024 * 1024

/**
 * Serves the folder of a Markdown file to the viewer's `WebView`. A Markdown file ([isMarkdownName]) is answered as a rendered page (so a link
 * to another `.md` of the folder opens rendered too) or, when [raw] or when it is too big, as its plain text. Every other file (a picture the
 * text refers to) is served as it is by [FolderPathHandler], from the folder and below only. Read-only.
 */
class MarkdownPathHandler(private val folder: File, private val raw: Boolean = false) : WebViewAssetLoader.PathHandler {
    private val files = FolderPathHandler(folder)

    override fun handle(path: String): WebResourceResponse {
        val file = servedFile(folder, path)
        if (file == null || !isMarkdownName(file.name)) return files.handle(path)
        return try {
            if (raw || file.length() > MaxRenderedBytes) plain(file) else html(renderMarkdownPage(file.readText(Charsets.UTF_8), file.name))
        } catch (_: IOException) {
            notFound()
        }
    }

    private fun plain(file: File): WebResourceResponse {
        val sample = ByteArray(SampleBytes)
        val read = file.inputStream().use { it.read(sample) }
        // A file that is not UTF-8 is read as Latin-1 rather than shown with replacement characters.
        val charset = if (read <= 0 || looksUtf8(sample, read)) "utf-8" else "iso-8859-1"
        return WebResourceResponse("text/plain", charset, file.inputStream())
    }

    private fun html(page: String) = WebResourceResponse("text/html", "utf-8", ByteArrayInputStream(page.toByteArray(Charsets.UTF_8)))

    private fun notFound() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}
