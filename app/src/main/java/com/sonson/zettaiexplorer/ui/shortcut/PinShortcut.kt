package com.sonson.zettaiexplorer.ui.shortcut

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.sonson.zettaiexplorer.MainActivity
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.AppLink

/** Side of the icon drawn for the launcher, in pixels; an adaptive icon keeps its middle 66 of 108 units whatever the mask. */
private const val IconSize = 432
private const val SafeZone = 66f / 108f

/**
 * Asks the launcher to pin a shortcut to [target] on the home screen. The system shows its own confirmation, so a true answer only means
 * the request was sent; false means this launcher cannot pin shortcuts. The shortcut opens the app on the same link a notification uses.
 */
fun pinToHomeScreen(context: Context, target: PinTarget): Boolean {
    if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
    return ShortcutManagerCompat.requestPinShortcut(context, shortcutFor(context, target, target.id, target.label), null)
}

/** The shortcut that opens [target]'s link in the app, whether the app is closed or already open (`MainActivity` is `singleTop`). */
internal fun shortcutFor(context: Context, target: PinTarget, id: String, longLabel: String): ShortcutInfoCompat {
    val open = Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN)
        .putExtra(AppLink.ExtraTarget, target.link.target)
        .putExtra(AppLink.ExtraPath, target.link.argument)
    return ShortcutInfoCompat.Builder(context, id)
        .setShortLabel(target.label)
        .setLongLabel(longLabel)
        .setIcon(iconFor(context, target.kind))
        .setIntent(open)
        .build()
}

/** The app's own look: a dark disc with a white glyph, drawn as an adaptive bitmap so every launcher shape fits it. */
private fun iconFor(context: Context, kind: PinKind): IconCompat {
    val glyph = ContextCompat.getDrawable(
        context,
        when (kind) {
            PinKind.Page -> R.drawable.ic_shortcut_html
            PinKind.Comic -> R.drawable.ic_shortcut_comics
            PinKind.Folder -> R.drawable.ic_shortcut_folder
        },
    ) ?: return IconCompat.createWithResource(context, R.mipmap.ic_launcher)
    val bitmap: Bitmap = createBitmap(IconSize, IconSize)
    val canvas = Canvas(bitmap)
    canvas.drawColor(ContextCompat.getColor(context, R.color.shortcut_badge_background))
    val inset = (IconSize * (1f - SafeZone) / 2f).toInt()
    glyph.setBounds(inset, inset, IconSize - inset, IconSize - inset)
    glyph.draw(canvas)
    return IconCompat.createWithAdaptiveBitmap(bitmap)
}
