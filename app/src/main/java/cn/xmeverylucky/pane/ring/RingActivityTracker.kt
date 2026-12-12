package cn.xmeverylucky.pane.ring

import java.util.concurrent.atomic.AtomicLong

/**
 * 基于 Activity 实例 token 追踪 [RingActivity] 真实前台可见态（onStart..onStop），
 * 取代易因退后台、系统回收或配置变更失控的静态布尔标志。
 *
 * 同时兼容真机在前台按电源键息屏时常见的时序竞态：
 * 系统可能先将 PowerManager.isInteractive 置为 false 并派发 onStop()，
 * 数十至数百毫秒后才投递 ACTION_SCREEN_OFF 广播。
 * - 用户按 Home / 切应用退后台时 isInteractive == true，不会记录息屏宽限标记，
 *   后续屏幕超时自动息屏或桌面锁屏绝不误杀后台响铃；
 * - 用户在响铃页前台直接按电源键时，无论 ACTION_SCREEN_OFF 先于还是晚于 onStop()，
 *   均可在宽限窗口内准确识别且仅消费一次。
 */
internal class RingActivityTracker(
    private val screenOffGraceMs: Long = DEFAULT_SCREEN_OFF_GRACE_MS,
) {
    private val lock = Any()
    private val tokenSeq = AtomicLong(0L)
    private val foregroundInstances = LinkedHashMap<Long, Long>()
    private var pendingScreenOffStop: ScreenOffStop? = null

    fun nextToken(): Long = tokenSeq.incrementAndGet()

    fun onStart(token: Long, alarmId: Long) {
        synchronized(lock) {
            foregroundInstances[token] = alarmId
            pendingScreenOffStop = null
        }
    }

    fun onUpdateAlarm(token: Long, alarmId: Long) {
        synchronized(lock) {
            if (foregroundInstances.containsKey(token)) {
                foregroundInstances[token] = alarmId
                pendingScreenOffStop = null
            }
        }
    }

    fun onStop(
        token: Long,
        alarmId: Long,
        isInteractive: Boolean,
        isChangingConfigurations: Boolean,
        isFinishing: Boolean,
        nowElapsedMs: Long,
    ) {
        synchronized(lock) {
            val removedAlarmId = foregroundInstances.remove(token)
            val wasForeground = removedAlarmId != null
            val effectiveAlarmId = if (alarmId != -1L) alarmId else (removedAlarmId ?: -1L)
            if (
                wasForeground &&
                !isInteractive &&
                !isChangingConfigurations &&
                !isFinishing &&
                foregroundInstances.isEmpty() &&
                effectiveAlarmId != -1L
            ) {
                pendingScreenOffStop = ScreenOffStop(effectiveAlarmId, nowElapsedMs)
            } else {
                pendingScreenOffStop = null
            }
        }
    }

    fun onDestroy(token: Long) {
        synchronized(lock) {
            foregroundInstances.remove(token)
        }
    }

    fun onScreenOn() {
        synchronized(lock) {
            pendingScreenOffStop = null
        }
    }

    fun clearPendingScreenOff() {
        synchronized(lock) {
            pendingScreenOffStop = null
        }
    }

    fun isForeground(): Boolean = synchronized(lock) {
        foregroundInstances.isNotEmpty()
    }

    fun isForegroundFor(alarmId: Long): Boolean = synchronized(lock) {
        alarmId != -1L && foregroundInstances.values.any { it == alarmId }
    }

    fun consumeForegroundForScreenOff(alarmId: Long, nowElapsedMs: Long): Boolean = synchronized(lock) {
        if (alarmId != -1L && foregroundInstances.values.any { it == alarmId }) {
            pendingScreenOffStop = null
            return true
        }
        val stopped = pendingScreenOffStop ?: return false
        pendingScreenOffStop = null
        if (stopped.alarmId != alarmId) return false
        val elapsed = nowElapsedMs - stopped.stoppedAtElapsedMs
        elapsed in 0L..screenOffGraceMs
    }

    private data class ScreenOffStop(
        val alarmId: Long,
        val stoppedAtElapsedMs: Long,
    )

    companion object {
        const val DEFAULT_SCREEN_OFF_GRACE_MS = 2_000L
    }
}
