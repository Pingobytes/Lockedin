package com.lockedin.morning.ui.toolbox

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.view.ViewGroup
import android.view.WindowManager
import com.lockedin.morning.ui.theme.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import com.lockedin.morning.ui.theme.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.LifecycleResumeEffect

/** Keeps the screen on while [on] is true and the page is in front. */
@Composable
internal fun KeepAwake(on: Boolean) {
    val view = LocalView.current
    LifecycleResumeEffect(on, view) {
        view.keepScreenOn = on
        onPauseOrDispose { view.keepScreenOn = false }
    }
}

/**
 * A page over the whole screen. Back closes it. [brightness] (0 to 1) sets the screen of this window only,
 * so the old brightness is back when the page closes.
 */
@Composable
internal fun FullScreen(onClose: () -> Unit, brightness: Float? = null, content: @Composable BoxScope.() -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val window = remember(view) { (view.parent as? DialogWindowProvider)?.window }
        LifecycleResumeEffect(window, brightness) {
            window?.apply {
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                setDimAmount(0f)
                attributes = attributes.also { it.screenBrightness = brightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
            }
            onPauseOrDispose {
                window?.apply { attributes = attributes.also { it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
            }
        }
        Box(Modifier.fillMaxSize(), content = content)
    }

internal fun monoTrack(rate: Int, bytes: Int, mode: Int): AudioTrack = AudioTrack.Builder()
    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
    .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
    .setTransferMode(mode).setBufferSizeInBytes(bytes).build().apply { if (com.lockedin.morning.core.Practice.on) setVolume(0f) }
