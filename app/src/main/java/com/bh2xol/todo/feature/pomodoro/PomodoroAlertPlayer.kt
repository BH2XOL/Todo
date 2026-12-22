package com.bh2xol.todo.feature.pomodoro

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Safely plays completion notification sound and/or vibration when a Pomodoro phase finishes.
 */
object PomodoroAlertPlayer {

    private val vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)

    fun playCompletionAlert(
        context: Context,
        enableSound: Boolean,
        enableVibration: Boolean,
    ) {
        if (enableSound) {
            playSound(context)
        }
        if (enableVibration) {
            playVibration(context)
        }
    }

    private fun playSound(context: Context) {
        val played = try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            val ringtone = uri?.let { RingtoneManager.getRingtone(context.applicationContext, it) }
            if (ringtone != null) {
                ringtone.play()
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }

        if (!played) {
            try {
                val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 300)
            } catch (_: Throwable) {
                // Ignore audio hardware failures cleanly
            }
        }
    }

    private fun playVibration(context: Context) {
        try {
            val appCtx = context.applicationContext
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createWaveform(vibrationPattern, -1))
            }
        } catch (_: Throwable) {
            // Ignore missing vibrator or permission restrictions cleanly
        }
    }
}
