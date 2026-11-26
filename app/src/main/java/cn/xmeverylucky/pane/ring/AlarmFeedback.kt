package cn.xmeverylucky.pane.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object AlarmFeedback {

    const val CRESCENDO_START_VOLUME = 0.12f
    private const val CRESCENDO_STEP_MS = 100L

    /**
     * 计算本次响铃实际生效的渐强时长。
     * 当时段内重复闹钟的单次响铃时长短于配置的渐强时长时，压缩至响铃时长的 70%，
     * 确保停响前能够达到最大音量。
     */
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

    /**
     * 必须在 mp.start() 之前调用：先同步将音量压低至起始音量，避免开头瞬间满音量爆音。
     */
    fun startCrescendo(
        mp: MediaPlayer,
        durationMs: Long,
        handler: Handler,
        isActive: () -> Boolean,
    ): Runnable {
        runCatching { mp.setVolume(CRESCENDO_START_VOLUME, CRESCENDO_START_VOLUME) }
        val startElapsed = SystemClock.elapsedRealtime()
        return object : Runnable {
            override fun run() {
                if (!isActive()) return
                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                val volume = crescendoVolume(elapsed, durationMs)
                runCatching { mp.setVolume(volume, volume) }
                if (elapsed < durationMs) {
                    handler.postDelayed(this, CRESCENDO_STEP_MS)
                }
            }
        }.also { handler.postDelayed(it, CRESCENDO_STEP_MS) }
    }

    /**
     * 启动带闹钟/通知用途属性的震动，避免 Android 13+ 与国产 ROM 在静音或勿扰模式下拦截震动。
     */
    fun startVibration(
        context: Context,
        pattern: LongArray,
        repeat: Int,
        isAlarmUsage: Boolean,
    ): Vibrator? = runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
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
    }.getOrNull()
}
