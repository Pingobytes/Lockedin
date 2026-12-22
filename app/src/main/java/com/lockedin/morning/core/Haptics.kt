package com.lockedin.morning.core

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** One short, soft tick for good choices (backing out, finishing). */
object Haptics {
    /** A clear, short buzz for an announcement in the exam hall. It counts as an alarm, so it also comes with the screen off. */
    fun notice(ctx: Context) {
        if (Practice.on) return
        try {
            val v = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
                else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
            if (v?.hasVibrator() != true) return
            val alarm = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build()
            @Suppress("DEPRECATION")
            v.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE), alarm)
        } catch (_: Exception) {}
    }

    fun tick(ctx: Context) {
        if (Practice.on) return
        try {
            val v = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
                else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
            if (v?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            else v.vibrate(VibrationEffect.createOneShot(20, 60))
        } catch (_: Exception) {}
    }
}
