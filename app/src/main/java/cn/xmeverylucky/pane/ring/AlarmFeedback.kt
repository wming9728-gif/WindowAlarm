package cn.xmeverylucky.pane.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object AlarmFeedback {

    const val CRESCENDO_START_VOLUME = 0.12f
    private const val CRESCENDO_STEP_MS = 100L

    fun effectiveCrescendoMs(configuredSeconds: Int, ringDurationMs: Long): Long {
        if (configuredSeconds <= 0 || ringDurationMs <= 0L) return 0L
        val configuredMs = configuredSeconds * 1_000L
        val maxAllowedMs = (ringDurationMs * 7L) / 10L
        return minOf(configuredMs, maxAllowedMs).coerceAtLeast(0L)
    }

    fun crescendoVolume(elapsedMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 1f
        val p = (elapsedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        return CRESCENDO_START_VOLUME + (1f - CRESCENDO_START_VOLUME) * p * p
    }

    fun launchCrescendo(
        mp: MediaPlayer,
        durationMs: Long,
        scope: CoroutineScope,
        isPlayerCurrent: () -> Boolean,
    ): Job {
        setVolumeSafely(mp, CRESCENDO_START_VOLUME)
        val startElapsed = SystemClock.elapsedRealtime()
        return scope.launch {
            while (isActive && isPlayerCurrent()) {
                delay(CRESCENDO_STEP_MS)
                if (!isPlayerCurrent()) break
                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                val volume = crescendoVolume(elapsed, durationMs)
                setVolumeSafely(mp, volume)
                if (elapsed >= durationMs) break
            }
        }
    }

    private fun setVolumeSafely(mp: MediaPlayer, volume: Float) {
        try {
            mp.setVolume(volume, volume)
        } catch (_: IllegalStateException) {
        }
    }

    fun startVibration(
        context: Context,
        pattern: LongArray,
        repeat: Int,
        isAlarmUsage: Boolean,
    ): Vibrator? {
        return try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            } ?: return null
            if (!vibrator.hasVibrator()) return null

            val effect = VibrationEffect.createWaveform(pattern, repeat)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(if (isAlarmUsage) VibrationAttributes.USAGE_ALARM else VibrationAttributes.USAGE_NOTIFICATION)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else {
                val attrs = AudioAttributes.Builder()
                    .setUsage(if (isAlarmUsage) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, attrs)
            }
            vibrator
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }
}
