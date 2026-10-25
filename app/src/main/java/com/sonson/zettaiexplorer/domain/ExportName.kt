package com.sonson.zettaiexplorer.domain

/** A name carries at most this many tags: more would make it long, and the first ones say the most. */
const val MaxNameTags = 4

/** The longest a file name may be, in bytes, kept under the file systems' 255 with room for a " (1)" the collision rule may add. */
private const val MaxNameBytes = 240

/**
 * [fileName] with the [tags] added before its extension, joined with dashes: "clip.mp4" and ["cut", "2x"] give "clip-cut-2x.mp4". Without any tag the
 * name still changes ("clip-edit.mp4"), so a copy never has the original's name. A base that would make the name too long is cut short.
 */
fun taggedFileName(fileName: String, tags: List<String>): String {
    val dot = fileName.lastIndexOf('.')
    val base = if (dot > 0) fileName.substring(0, dot) else fileName
    val extension = if (dot > 0) fileName.substring(dot) else ""
    val suffix = "-" + tags.filter { it.isNotBlank() }.take(MaxNameTags).ifEmpty { listOf("edit") }.joinToString("-")
    var kept = base
    while (kept.isNotEmpty() && (kept + suffix + extension).toByteArray(Charsets.UTF_8).size > MaxNameBytes) kept = kept.dropLast(1)
    return kept + suffix + extension
}

/** "2x", "0.5x", "1.5x". */
fun speedTag(speed: Float): String = (if (speed == speed.toInt().toFloat()) speed.toInt().toString() else speed.toString()) + "x"

/** What a video export changed, in the order a name lists it: the part cut, the crop, the speed, the sound removed, the height ("540p"). */
fun videoNameTags(cut: Boolean, cropped: Boolean, speed: Float, muted: Boolean, height: Int?): List<String> = buildList {
    if (cut) add("cut")
    if (cropped) add("crop")
    if (speed != 1f) add(speedTag(speed))
    if (muted) add("muted")
    if (height != null) add("${height}p")
}

/** What a GIF is made of: the part cut, its rate and its size ("10fps-480"). */
fun gifNameTags(cut: Boolean, fps: Int, side: Int): List<String> = buildList {
    if (cut) add("cut")
    add("${fps}fps")
    add(side.toString())
}

/** What an edited picture changed: the crop, the turn, the flip, the size, the light, the filter, a hidden zone, the place removed. */
fun imageNameTags(edit: ImageEdit, withoutLocation: Boolean): List<String> = buildList {
    if (edit.crop != CropRect.Full) add("crop")
    if (edit.quarterTurns != 0) add("rotate")
    if (edit.mirrored) add("flip")
    when (val resize = edit.resize) {
        ResizeSpec.Original -> Unit
        is ResizeSpec.Percent -> add("${resize.percent}pct")
        is ResizeSpec.LongSide -> add("${resize.pixels}px")
    }
    if (!edit.adjust.isNeutral) add("light")
    if (edit.filter != PhotoFilter.None) add(edit.filter.name.lowercase())
    if (edit.zones.isNotEmpty()) add("hide")
    if (withoutLocation) add("nogps")
}

/** The picture captured from [videoName] at [positionMs]: "clip.mp4" at 1 min 5 s gives "clip-frame-1m05s.jpg" (a JPEG, the position as the tag). */
fun frameFileName(videoName: String, positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val at = if (hours > 0) "%dh%02dm%02ds".format(hours, minutes, seconds) else "%dm%02ds".format(minutes, seconds)
    val dot = videoName.lastIndexOf('.')
    val base = if (dot > 0) videoName.substring(0, dot) else videoName
    return taggedFileName("$base.jpg", listOf("frame", at))
}
