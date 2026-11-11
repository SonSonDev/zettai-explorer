package com.sonson.zettaiexplorer.ui.viewer.media

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * The two levels a vertical drag on the video changes: the screen's brightness (for this window only, the system setting is left alone and
 * the window gives it back when the viewer closes) and the media volume. Both are read and set as a share from 0 to 1.
 */
class DeviceLevels(private val activity: Activity?, private val audio: AudioManager?) {
    fun brightness(): Float {
        val window = activity?.window ?: return 0.5f
        val own = window.attributes.screenBrightness
        if (own >= 0f) return own
        val system = runCatching { Settings.System.getInt(window.context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
        return (system / 255f).coerceIn(0f, 1f)
    }

    fun setBrightness(level: Float) {
        val window = activity?.window ?: return
        // Never fully black: a screen at 0 looks like a crash.
        window.attributes = window.attributes.also { it.screenBrightness = level.coerceIn(0.02f, 1f) }
    }

    fun restoreBrightness() {
        val window = activity?.window ?: return
        window.attributes = window.attributes.also { it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
    }

    fun volume(): Float {
        val manager = audio ?: return 0.5f
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    fun setVolume(level: Float) {
        val manager = audio ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        manager.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(level.coerceIn(0f, 1f) * max), 0)
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** The levels of this screen's window, with the brightness given back when the screen leaves. */
@Composable
fun rememberDeviceLevels(): DeviceLevels {
    val context = LocalContext.current
    val levels = remember(context) { DeviceLevels(context.findActivity(), context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager) }
    DisposableEffect(levels) { onDispose { levels.restoreBrightness() } }
    return levels
}
