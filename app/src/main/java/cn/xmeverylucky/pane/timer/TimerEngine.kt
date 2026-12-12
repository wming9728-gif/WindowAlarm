package cn.xmeverylucky.pane.timer

import java.util.Locale

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
    FINISHED,
}

/**
 * 倒计时不可变领域快照，彻底脱离 UI 组合生命周期。
 *
 * 运行态同时保存单调时钟 [endAtElapsedMs]（抵御手动改时间/切时区漂移）
 * 与墙上时钟 [endAtEpochMs]（用于展示预计结束时刻及跨重启对账）。
 */
data class TimerSnapshot(
    val totalDurationMs: Long = TimerEngine.DEFAULT_TIMER_MS,
    val remainingMs: Long = TimerEngine.DEFAULT_TIMER_MS,
    val status: TimerStatus = TimerStatus.IDLE,
    val endAtElapsedMs: Long = 0L,
    val endAtEpochMs: Long = 0L,
    val sessionToken: Long = 0L,
) {
    val isRunning: Boolean
        get() = status == TimerStatus.RUNNING

    val isPaused: Boolean
        get() = status == TimerStatus.PAUSED

    val isFinished: Boolean
        get() = status == TimerStatus.FINISHED

    val isIdle: Boolean
        get() = status == TimerStatus.IDLE

    fun remainingAt(nowElapsedMs: Long): Long = when (status) {
        TimerStatus.IDLE -> totalDurationMs.coerceIn(TimerEngine.MIN_TIMER_MS, TimerEngine.MAX_TIMER_MS)
        TimerStatus.PAUSED -> remainingMs.coerceIn(0L, TimerEngine.MAX_TIMER_MS)
        TimerStatus.FINISHED -> 0L
        TimerStatus.RUNNING -> (endAtElapsedMs - nowElapsedMs).coerceAtLeast(0L)
    }

    fun progressAt(nowElapsedMs: Long): Float {
        if (totalDurationMs <= 0L) return 0f
        return (remainingAt(nowElapsedMs).toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    }
}

sealed interface TimerReconcileDecision {
    val nextState: TimerSnapshot

    /** 状态无需调度或响铃变更（例如空闲、暂停或已结束）。 */
    data class NoOp(override val nextState: TimerSnapshot) : TimerReconcileDecision

    /** 运行中且尚未到期：需以对齐后的结束时刻刷新系统排程与进程内回调。 */
    data class Reschedule(override val nextState: TimerSnapshot) : TimerReconcileDecision

    /** 运行中且刚到期（位于准点容差内）：立即转为结束态并拉起响铃服务。 */
    data class FireNow(override val nextState: TimerSnapshot) : TimerReconcileDecision

    /** 运行中但过期过久（如长时间关机）：静默结算为结束态，不突兀补响。 */
    data class MarkFinishedSilently(override val nextState: TimerSnapshot) : TimerReconcileDecision
}

data class TimerCompletionOutcome(
    val nextState: TimerSnapshot,
    val triggered: Boolean,
    val needsReschedule: Boolean,
)

/**
 * 倒计时纯领域状态机：零 Android 依赖，所有状态迁移均可确定性单元测试。
 */
object TimerEngine {
    const val DEFAULT_TIMER_MS = 5 * 60_000L
    const val MIN_TIMER_MS = 1_000L
    const val MAX_TIMER_MS = 23 * 3_600_000L + 59 * 60_000L + 59_000L
    const val ONE_MINUTE_MS = 60_000L
    const val DUE_TOLERANCE_MS = 500L
    const val MAX_LATE_ALERT_MS = 5 * 60_000L

    fun setDuration(state: TimerSnapshot, durationMs: Long): TimerSnapshot {
        val clamped = durationMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return state.copy(
            totalDurationMs = clamped,
            remainingMs = clamped,
            status = TimerStatus.IDLE,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun adjustIdleDuration(state: TimerSnapshot, deltaMs: Long): TimerSnapshot {
        if (state.isRunning || state.isFinished) return state
        val next = (state.totalDurationMs + deltaMs).coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return state.copy(
            totalDurationMs = next,
            remainingMs = next,
            status = TimerStatus.IDLE,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun startOrResume(
        state: TimerSnapshot,
        nowElapsedMs: Long,
        nowEpochMs: Long,
    ): TimerSnapshot {
        if (state.isRunning) return state
        val safeTotal = state.totalDurationMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        val baseRemaining = when (state.status) {
            TimerStatus.PAUSED -> if (state.remainingMs > 0L) state.remainingMs.coerceAtMost(MAX_TIMER_MS) else safeTotal
            TimerStatus.IDLE, TimerStatus.FINISHED -> safeTotal
            TimerStatus.RUNNING -> safeTotal
        }
        return state.copy(
            totalDurationMs = maxOf(safeTotal, baseRemaining),
            remainingMs = baseRemaining,
            status = TimerStatus.RUNNING,
            endAtElapsedMs = nowElapsedMs + baseRemaining,
            endAtEpochMs = nowEpochMs + baseRemaining,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun pause(
        state: TimerSnapshot,
        nowElapsedMs: Long,
    ): TimerSnapshot {
        if (!state.isRunning) return state
        val left = (state.endAtElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        if (left == 0L) {
            return reset(state)
        }
        return state.copy(
            remainingMs = left,
            status = TimerStatus.PAUSED,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun reset(state: TimerSnapshot): TimerSnapshot {
        val safeTotal = state.totalDurationMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return state.copy(
            totalDurationMs = safeTotal,
            remainingMs = safeTotal,
            status = TimerStatus.IDLE,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun restart(
        state: TimerSnapshot,
        nowElapsedMs: Long,
        nowEpochMs: Long,
    ): TimerSnapshot {
        val safeTotal = state.totalDurationMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return state.copy(
            totalDurationMs = safeTotal,
            remainingMs = safeTotal,
            status = TimerStatus.RUNNING,
            endAtElapsedMs = nowElapsedMs + safeTotal,
            endAtEpochMs = nowEpochMs + safeTotal,
            sessionToken = state.sessionToken + 1L,
        )
    }

    fun addOneMinute(
        state: TimerSnapshot,
        nowElapsedMs: Long,
        nowEpochMs: Long,
    ): TimerSnapshot = when (state.status) {
        TimerStatus.RUNNING -> {
            val currentLeft = (state.endAtElapsedMs - nowElapsedMs).coerceAtLeast(0L)
            val nextLeft = (currentLeft + ONE_MINUTE_MS).coerceAtMost(MAX_TIMER_MS)
            val nextTotal = maxOf((state.totalDurationMs + ONE_MINUTE_MS).coerceAtMost(MAX_TIMER_MS), nextLeft)
            state.copy(
                totalDurationMs = nextTotal,
                remainingMs = nextLeft,
                endAtElapsedMs = nowElapsedMs + nextLeft,
                endAtEpochMs = nowEpochMs + nextLeft,
                sessionToken = state.sessionToken + 1L,
            )
        }
        TimerStatus.PAUSED -> {
            val nextRemaining = (state.remainingMs + ONE_MINUTE_MS).coerceAtMost(MAX_TIMER_MS)
            val nextTotal = maxOf((state.totalDurationMs + ONE_MINUTE_MS).coerceAtMost(MAX_TIMER_MS), nextRemaining)
            state.copy(
                totalDurationMs = nextTotal,
                remainingMs = nextRemaining,
            )
        }
        TimerStatus.IDLE -> {
            val nextTotal = (state.totalDurationMs + ONE_MINUTE_MS).coerceAtMost(MAX_TIMER_MS)
            state.copy(
                totalDurationMs = nextTotal,
                remainingMs = nextTotal,
            )
        }
        TimerStatus.FINISHED -> state
    }

    fun completeIfDue(
        state: TimerSnapshot,
        expectedToken: Long?,
        nowElapsedMs: Long,
        nowEpochMs: Long? = null,
    ): TimerCompletionOutcome {
        if (!state.isRunning) {
            return TimerCompletionOutcome(nextState = state, triggered = false, needsReschedule = false)
        }
        if (expectedToken != null && expectedToken != state.sessionToken) {
            return TimerCompletionOutcome(nextState = state, triggered = false, needsReschedule = false)
        }
        if (nowElapsedMs + DUE_TOLERANCE_MS < state.endAtElapsedMs) {
            val leftMs = (state.endAtElapsedMs - nowElapsedMs).coerceAtLeast(0L)
            val aligned = if (nowEpochMs != null) {
                state.copy(remainingMs = leftMs, endAtEpochMs = nowEpochMs + leftMs)
            } else {
                state
            }
            return TimerCompletionOutcome(nextState = aligned, triggered = false, needsReschedule = true)
        }
        val finished = state.copy(
            remainingMs = 0L,
            status = TimerStatus.FINISHED,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
        )
        return TimerCompletionOutcome(nextState = finished, triggered = true, needsReschedule = false)
    }

    fun dismissFinished(state: TimerSnapshot): TimerSnapshot {
        if (!state.isFinished) return state
        val safeTotal = state.totalDurationMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return state.copy(
            totalDurationMs = safeTotal,
            remainingMs = safeTotal,
            status = TimerStatus.IDLE,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
            sessionToken = state.sessionToken + 1L,
        )
    }

    /**
     * 进程冷启动、设备重启、系统修改时间或恢复前台时的统一对账决策。
     */
    fun reconcile(
        state: TimerSnapshot,
        savedBootCount: Int,
        currentBootCount: Int,
        nowElapsedMs: Long,
        nowEpochMs: Long,
    ): TimerReconcileDecision {
        if (!state.isRunning) {
            return TimerReconcileDecision.NoOp(state)
        }
        val sameBoot = savedBootCount >= 0 && currentBootCount >= 0 && savedBootCount == currentBootCount
        val leftMs = if (sameBoot && state.endAtElapsedMs > 0L) {
            state.endAtElapsedMs - nowElapsedMs
        } else {
            state.endAtEpochMs - nowEpochMs
        }
        if (leftMs > DUE_TOLERANCE_MS) {
            val alignedElapsed = nowElapsedMs + leftMs
            val alignedEpoch = nowEpochMs + leftMs
            val alignedState = state.copy(
                remainingMs = leftMs,
                endAtElapsedMs = alignedElapsed,
                endAtEpochMs = alignedEpoch,
            )
            return TimerReconcileDecision.Reschedule(alignedState)
        }
        val lateMs = (-leftMs).coerceAtLeast(0L)
        val finishedState = state.copy(
            remainingMs = 0L,
            status = TimerStatus.FINISHED,
            endAtElapsedMs = 0L,
            endAtEpochMs = 0L,
        )
        return if (lateMs <= MAX_LATE_ALERT_MS) {
            TimerReconcileDecision.FireNow(finishedState)
        } else {
            TimerReconcileDecision.MarkFinishedSilently(finishedState)
        }
    }

    /** 向上取整秒数并格式化为 HH:MM:SS 或 MM:SS，供 UI 与通知文案共享。 */
    fun formatClock(durationMs: Long): String {
        val displaySec = ((durationMs + 999L) / 1_000L).coerceAtLeast(0L)
        val hours = (displaySec / 3_600L).toInt()
        val minutes = ((displaySec % 3_600L) / 60L).toInt()
        val seconds = (displaySec % 60L).toInt()
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
