package com.sonson.zettaiexplorer.data.html

import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import com.sonson.zettaiexplorer.domain.isTextResource
import com.sonson.zettaiexplorer.domain.looksUtf8
import com.sonson.zettaiexplorer.domain.mimeTypeOfResource
import com.sonson.zettaiexplorer.domain.servedFile
import java.io.ByteArrayInputStream
import java.io.File

private const val SampleBytes = 64 * 1024

/**
 * Serves the files of one [folder] to a page shown in a `WebView`, under a virtual address (see `WebViewAssetLoader`): the page itself, and
 * whatever it refers to by a relative address (styles, scripts, pictures, fonts). Only files inside the folder are served (`servedFile`), and
 * a file that is not there gets a plain 404 so the WebView never falls back to the network for an address of ours. Read-only.
 */
class FolderPathHandler(private val folder: File) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse {
        val file = servedFile(folder, path) ?: return notFound()
        val mime = mimeTypeOfResource(file.name)
        return try {
            WebResourceResponse(mime, charsetOf(file, mime), file.inputStream())
        } catch (_: java.io.IOException) {
            notFound()
        }
    }

    /**
     * "utf-8" for a text file whose start is well-formed UTF-8 (Claude's exports are, and carry no `charset`: without it the WebView would read
     * "É" as two odd letters), nothing otherwise, so a page in another encoding keeps its own `charset` declaration.
     */
    private fun charsetOf(file: File, mime: String): String? {
        if (!isTextResource(mime)) return null
        val sample = ByteArray(SampleBytes)
        val read = try {
            file.inputStream().use { it.read(sample) }
        } catch (_: java.io.IOException) {
            return null
        }
        return if (read <= 0 || looksUtf8(sample, read)) "utf-8" else null
    }

    private fun notFound() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}
