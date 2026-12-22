package cn.xmeverylucky.pane.timer

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import cn.xmeverylucky.pane.diag.DiagLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    private val timerScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val lock = Any()
    private var inProcessExpiryJob: Job? = null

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
                        inProcessExpiryJob = timerScope.launch {
                            delay(APP_START_DEFER_MS)
                            onScheduledTrigger(token)
                        }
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
        val token = snapshot.sessionToken
        if (delayMs <= 0L) {
            inProcessExpiryJob = timerScope.launch {
                onScheduledTrigger(token)
            }
            return
        }
        scheduler.schedule(
            endAtElapsedMs = snapshot.endAtElapsedMs,
            endAtEpochMs = snapshot.endAtEpochMs,
            sessionToken = token,
        )
        inProcessExpiryJob = timerScope.launch {
            delay(delayMs)
            onScheduledTrigger(token)
        }
    }

    private fun cancelAllSchedulesLocked() {
        cancelInProcessCallbackLocked()
        scheduler.cancel()
    }

    private fun cancelInProcessCallbackLocked() {
        inProcessExpiryJob?.cancel()
        inProcessExpiryJob = null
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
        val status = TimerStatus.entries.firstOrNull { it.name == statusName } ?: TimerStatus.IDLE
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
