package cn.xmeverylucky.pane.timer

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import cn.xmeverylucky.pane.diag.DiagLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Application 级倒计时核心引擎控制器：
 * - 独立于所有 Activity 与 Compose 视图树，跨 Tab、退后台、配置变更与进程重建持续存活；
 * - 状态实时持久化至 DeviceProtectedStorage；
 * - 运行时采用「系统 AlarmManager 精准排程 + 进程内 Handler 到点回调」双保险，并通过 sessionToken 保证严格幂等。
 */
class TimerController(
    private val appContext: Context,
    private val prefs: SharedPreferences,
    private val scheduler: TimerScheduler = TimerScheduler(appContext),
    private val elapsedClock: () -> Long = SystemClock::elapsedRealtime,
    private val epochClock: () -> Long = System::currentTimeMillis,
    private val bootCountProvider: () -> Int = {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    },
    private val startAlertService: (Long) -> Boolean = { durationMs ->
        TimerAlertService.startAlert(appContext, durationMs)
    },
    private val stopAlertService: () -> Unit = {
        TimerAlertService.stopAlert(appContext)
    },
) {
    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var inProcessExpiryTask: Runnable? = null

    private val _state = MutableStateFlow(loadPersisted())
    val state: StateFlow<TimerSnapshot> = _state.asStateFlow()

    val isAlerting: StateFlow<Boolean> = TimerAlertService.isAlerting

    fun setDuration(durationMs: Long) {
        synchronized(lock) {
            stopAlertService()
            cancelAllSchedulesLocked()
            updateStateLocked(TimerEngine.setDuration(_state.value, durationMs))
        }
    }

    fun adjustIdleDuration(deltaMs: Long) {
        synchronized(lock) {
            val next = TimerEngine.adjustIdleDuration(_state.value, deltaMs)
            if (next != _state.value) {
                updateStateLocked(next)
            }
        }
    }

    fun startOrResume() {
        synchronized(lock) {
            if (_state.value.isRunning) return
            stopAlertService()
            val nowElapsed = elapsedClock()
            val nowEpoch = epochClock()
            val next = TimerEngine.startOrResume(_state.value, nowElapsed, nowEpoch)
            updateStateLocked(next)
            scheduleRunningLocked(next, nowElapsed)
        }
    }

    fun pause() {
        synchronized(lock) {
            if (!_state.value.isRunning) return
            cancelAllSchedulesLocked()
            val next = TimerEngine.pause(_state.value, elapsedClock())
            updateStateLocked(next)
        }
    }

    fun reset() {
        synchronized(lock) {
            stopAlertService()
            cancelAllSchedulesLocked()
            updateStateLocked(TimerEngine.reset(_state.value))
        }
    }

    fun restart() {
        synchronized(lock) {
            stopAlertService()
            cancelAllSchedulesLocked()
            val nowElapsed = elapsedClock()
            val nowEpoch = epochClock()
            val next = TimerEngine.restart(_state.value, nowElapsed, nowEpoch)
            updateStateLocked(next)
            scheduleRunningLocked(next, nowElapsed)
        }
    }

    fun addOneMinute() {
        synchronized(lock) {
            val nowElapsed = elapsedClock()
            val nowEpoch = epochClock()
            val next = TimerEngine.addOneMinute(_state.value, nowElapsed, nowEpoch)
            updateStateLocked(next)
            if (next.isRunning) {
                scheduleRunningLocked(next, nowElapsed)
            }
        }
    }

    fun dismissFinished() {
        synchronized(lock) {
            stopAlertService()
            cancelAllSchedulesLocked()
            updateStateLocked(TimerEngine.dismissFinished(_state.value))
        }
    }

    /**
     * 到期触发入口（由 AlarmManager -> TimerReceiver 或进程内 Handler 共同调用）。
     * 通过 sessionToken 严格幂等，仅首次真正归零的调用会拉起响铃服务。
     *
     * @return 是否触发并启动了响铃服务（用于 Receiver 判断是否由 Service 接管 HandoffWakeLock）
     */
    fun onScheduledTrigger(expectedToken: Long?): Boolean {
        val alertDurationMs: Long? = synchronized(lock) {
            val nowElapsed = elapsedClock()
            val nowEpoch = epochClock()
            val outcome = TimerEngine.completeIfDue(_state.value, expectedToken, nowElapsed, nowEpoch)
            when {
                outcome.triggered -> {
                    cancelAllSchedulesLocked()
                    updateStateLocked(outcome.nextState)
                    outcome.nextState.totalDurationMs
                }
                outcome.needsReschedule -> {
                    // 系统闹钟提前唤醒（含墙上时钟前跳）：按单调剩余时长对齐 endAtEpochMs 后补排，杜绝过去时间循环唤醒
                    if (outcome.nextState != _state.value) {
                        updateStateLocked(outcome.nextState)
                    }
                    scheduleRunningLocked(outcome.nextState, nowElapsed)
                    null
                }
                else -> null
            }
        }
        return if (alertDurationMs != null) {
            DiagLog.log("Timer expired -> starting TimerAlertService (durationMs=$alertDurationMs)")
            startAlertService(alertDurationMs)
        } else {
            false
        }
    }

    /**
     * 进程冷启动、Activity onResume、开机/改时/权限变更广播时的统一对账。
     *
     * @param deferImmediateFire 若为进程冷启动（可能正由 TimerReceiver 唤醒），对刚到期的同周期倒计时延迟 2 秒兜底，
     *                           优先让紧随其后的 TimerReceiver 凭系统广播豁免拉起前台响铃服务，避免抢跑。
     */
    fun reconcile(reason: String, deferImmediateFire: Boolean = false) {
        val fireDurationMs: Long? = synchronized(lock) {
            val current = _state.value
            if (!current.isRunning) return
            val savedBoot = prefs.getInt(KEY_BOOT_COUNT, -1)
            val currentBoot = bootCountProvider()
            val nowElapsed = elapsedClock()
            val nowEpoch = epochClock()
            val sameBoot = savedBoot >= 0 && currentBoot >= 0 && savedBoot == currentBoot
            when (val decision = TimerEngine.reconcile(current, savedBoot, currentBoot, nowElapsed, nowEpoch)) {
                is TimerReconcileDecision.NoOp -> null
                is TimerReconcileDecision.Reschedule -> {
                    DiagLog.log("Timer reconcile ($reason): reschedule remaining=${decision.nextState.remainingAt(nowElapsed)}ms")
                    updateStateLocked(decision.nextState)
                    scheduleRunningLocked(decision.nextState, nowElapsed)
                    null
                }
                is TimerReconcileDecision.FireNow -> {
                    if (deferImmediateFire && sameBoot) {
                        DiagLog.log("Timer reconcile ($reason): deferring immediate fire for incoming TimerReceiver")
                        cancelInProcessCallbackLocked()
                        val token = current.sessionToken
                        val fallback = Runnable { onScheduledTrigger(token) }
                        inProcessExpiryTask = fallback
                        mainHandler.postDelayed(fallback, APP_START_DEFER_MS)
                        null
                    } else {
                        DiagLog.log("Timer reconcile ($reason): firing overdue timer")
                        cancelAllSchedulesLocked()
                        updateStateLocked(decision.nextState)
                        decision.nextState.totalDurationMs
                    }
                }
                is TimerReconcileDecision.MarkFinishedSilently -> {
                    DiagLog.log("Timer reconcile ($reason): timer expired too long ago, marking finished silently")
                    cancelAllSchedulesLocked()
                    updateStateLocked(decision.nextState)
                    null
                }
            }
        }
        if (fireDurationMs != null) {
            startAlertService(fireDurationMs)
        }
    }

    /** 隐私协议撤回时彻底停止响铃、取消系统排程并清除持久化状态。 */
    fun cancelForPrivacyRevoke() {
        synchronized(lock) {
            stopAlertService()
            cancelAllSchedulesLocked()
            val clean = TimerSnapshot()
            _state.value = clean
            prefs.edit().clear().apply()
        }
    }

    private fun scheduleRunningLocked(snapshot: TimerSnapshot, nowElapsed: Long) {
        cancelInProcessCallbackLocked()
        val delayMs = snapshot.remainingAt(nowElapsed)
        if (delayMs <= 0L) {
            val task = Runnable { onScheduledTrigger(snapshot.sessionToken) }
            inProcessExpiryTask = task
            mainHandler.post(task)
            return
        }
        scheduler.schedule(
            endAtElapsedMs = snapshot.endAtElapsedMs,
            endAtEpochMs = snapshot.endAtEpochMs,
            sessionToken = snapshot.sessionToken,
        )
        val token = snapshot.sessionToken
        val task = Runnable { onScheduledTrigger(token) }
        inProcessExpiryTask = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelAllSchedulesLocked() {
        cancelInProcessCallbackLocked()
        scheduler.cancel()
    }

    private fun cancelInProcessCallbackLocked() {
        inProcessExpiryTask?.let(mainHandler::removeCallbacks)
        inProcessExpiryTask = null
    }

    private fun updateStateLocked(next: TimerSnapshot) {
        _state.value = next
        persistLocked(next)
    }

    private fun persistLocked(snapshot: TimerSnapshot) {
        prefs.edit()
            .putLong(KEY_TOTAL_MS, snapshot.totalDurationMs)
            .putLong(KEY_REMAINING_MS, snapshot.remainingMs)
            .putString(KEY_STATUS, snapshot.status.name)
            .putLong(KEY_END_ELAPSED_MS, snapshot.endAtElapsedMs)
            .putLong(KEY_END_EPOCH_MS, snapshot.endAtEpochMs)
            .putLong(KEY_SESSION_TOKEN, snapshot.sessionToken)
            .putInt(KEY_BOOT_COUNT, bootCountProvider())
            .apply()
    }

    private fun loadPersisted(): TimerSnapshot {
        val total = prefs.getLong(KEY_TOTAL_MS, TimerEngine.DEFAULT_TIMER_MS)
            .coerceIn(TimerEngine.MIN_TIMER_MS, TimerEngine.MAX_TIMER_MS)
        val remaining = prefs.getLong(KEY_REMAINING_MS, total)
            .coerceIn(0L, TimerEngine.MAX_TIMER_MS)
        val statusName = prefs.getString(KEY_STATUS, TimerStatus.IDLE.name)
        val status = runCatching { TimerStatus.valueOf(statusName ?: TimerStatus.IDLE.name) }
            .getOrDefault(TimerStatus.IDLE)
        val endElapsed = prefs.getLong(KEY_END_ELAPSED_MS, 0L).coerceAtLeast(0L)
        val endEpoch = prefs.getLong(KEY_END_EPOCH_MS, 0L).coerceAtLeast(0L)
        val token = prefs.getLong(KEY_SESSION_TOKEN, 0L).coerceAtLeast(0L)
        return TimerSnapshot(
            totalDurationMs = total,
            remainingMs = remaining,
            status = status,
            endAtElapsedMs = endElapsed,
            endAtEpochMs = endEpoch,
            sessionToken = token,
        )
    }

    companion object {
        private const val APP_START_DEFER_MS = 2_000L
        private const val KEY_TOTAL_MS = "total_ms"
        private const val KEY_REMAINING_MS = "remaining_ms"
        private const val KEY_STATUS = "status"
        private const val KEY_END_ELAPSED_MS = "end_elapsed_ms"
        private const val KEY_END_EPOCH_MS = "end_epoch_ms"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_BOOT_COUNT = "boot_count"
    }
}
