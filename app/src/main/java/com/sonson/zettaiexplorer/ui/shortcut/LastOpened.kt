package com.sonson.zettaiexplorer.ui.shortcut

import android.content.Context
import androidx.core.content.pm.ShortcutManagerCompat
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.fileTypeOf
import java.io.File

private const val LastOpenedId = "last-opened"

/**
 * The shortcut for the page or comic just opened, to show in the launcher's long press menu next to the libraries; null for anything else
 * (a picture, a PDF, a file of the vault: the menu has one place for it, and the vault's names never leave the app).
 */
fun lastOpenedTarget(path: String, inVault: Boolean): PinTarget? =
    pinTargetOf(path, fileTypeOf(File(path).name, false), inVault)

/** Makes [target] the one dynamic shortcut, replacing the one before. The launcher decides whether and where it shows; a refusal is harmless. */
fun publishLastOpened(context: Context, target: PinTarget) {
    val shortcut = shortcutFor(context, target, LastOpenedId, context.getString(R.string.shortcut_continue, target.label))
    ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut))
}
