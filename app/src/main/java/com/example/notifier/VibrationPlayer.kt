package com.example.notifier

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object VibrationPlayer {
    fun vibrator(context: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        }

    fun play(context: Context, pattern: PatternConfig): String {
        if (!vibrator(context).hasVibrator()) return "no_motor"
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.ringerMode == AudioManager.RINGER_MODE_SILENT) return "silent"
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
            return "dnd"
        }
        val effect = VibrationEffect.createWaveform(pattern.timings, pattern.amplitudes, -1)
        // Unclassified vibrations may be rejected when the application is in the background.
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator(context).vibrate(effect, VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_NOTIFICATION).build())
        } else {
            @Suppress("DEPRECATION")
            vibrator(context).vibrate(effect, AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }
        return "sent"
    }

    fun stop(context: Context) { vibrator(context).cancel() }
}
