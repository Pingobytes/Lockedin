package com.lockedin.morning.core

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.lockedin.morning.App
import com.lockedin.morning.learn.ease.Ease

/** What comes with a sound: a vibration, a light at the edge of the screen, or both. The learner chooses it in "Comfort and access". */
internal object Cue {
    fun play(sound: String) {
        val how = Ease.now.cues[sound] ?: return
        if (how != "light") feel(sound)
        if (how != "vibrate") light()
    }

    /** The stage of a lesson, by touch only. */
    fun stage(name: String) { if (Ease.now.stages) feel(name); play("Lesson stage") }

    private fun light() = android.os.Handler(android.os.Looper.getMainLooper()).post { Ease.lights++ }

    fun feel(name: String) {
        if (Practice.on) return
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) App.ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator else @Suppress("DEPRECATION") App.ctx.getSystemService(Vibrator::class.java)
            if (v?.hasVibrator() == true) @Suppress("DEPRECATION") v.vibrate(VibrationEffect.createWaveform(Ease.pattern(name), -1), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).build())
        }
    }
}
