package com.sonson.zettaiexplorer.domain

import kotlinx.serialization.Serializable

/** The sizes the batch offers: a share of the original, or a longest side in pixels (never enlarged, as in the image editor). */
@Serializable
enum class BatchSize(val percent: Int? = null, val longSide: Int? = null) {
    Original,
    Percent75(percent = 75),
    Percent50(percent = 50),
    Percent25(percent = 25),
    Side2048(longSide = 2048),
    Side1280(longSide = 1280),
    Side800(longSide = 800),
}

/** The format of the copies: [Keep] writes what the editor would (PNG and WebP stay, anything else becomes JPEG). */
@Serializable
enum class BatchFormat { Keep, Jpeg, Png, Webp }

/**
 * What a batch does to every picture: its [size], its [format], and whether the place it was taken is left out (only a JPEG carries one). Kept
 * serializable because the background job reads it from a file.
 */
@Serializable
data class ImageBatchOptions(
    val size: BatchSize = BatchSize.Original,
    val format: BatchFormat = BatchFormat.Keep,
    val withoutLocation: Boolean = false,
) {
    /** Nothing is asked: the batch would only copy the pictures. */
    val isNoop: Boolean get() = size == BatchSize.Original && format == BatchFormat.Keep && !withoutLocation

    /** The editor's edit for these options: a resize only. */
    fun edit(): ImageEdit = ImageEdit(
        resize = when {
            size.percent != null -> ResizeSpec.Percent(size.percent)
            size.longSide != null -> ResizeSpec.LongSide(size.longSide)
            else -> ResizeSpec.Original
        },
    )

    /** The format the copy of [name] is written in. */
    fun formatFor(name: String): SaveFormat = when (format) {
        BatchFormat.Keep -> saveFormatFor(name)
        BatchFormat.Jpeg -> SaveFormat.Jpeg
        BatchFormat.Png -> SaveFormat.Png
        BatchFormat.Webp -> SaveFormat.Webp
    }

    /** Whether the location is really left out of the copy of [name]: a PNG or a WebP never carries one, so there is nothing to say. */
    fun dropsLocation(name: String): Boolean = withoutLocation && formatFor(name) == SaveFormat.Jpeg

    /**
     * The name of the copy of [original], next to it: the tags of what changed ("photo-1280px-nogps.jpg"). A change of format alone is told
     * by the new extension ("photo.heic" gives "photo.jpg"), with no tag, since the name already differs.
     */
    fun resultName(original: String): String {
        val format = formatFor(original)
        val renamed = editedFileName(original, format)
        val tags = imageNameTags(edit(), dropsLocation(original))
        if (tags.isEmpty() && renamed != original) return renamed
        return taggedFileName(renamed, tags)
    }
}

/** A picture the batch can process: a still image (a GIF is animated, and the editor does not take it either). */
fun isBatchImage(name: String): Boolean = fileTypeOf(name, false) == FileType.Image
