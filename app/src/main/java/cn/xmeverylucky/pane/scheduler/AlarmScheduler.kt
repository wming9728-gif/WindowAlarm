package cn.xmeverylucky.pane.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.ring.GentleReminderNotifier
import cn.xmeverylucky.pane.ring.RingService
import java.time.Duration
import java.time.Instant

class AlarmScheduler(
    private val context: Context,
    private val store: AlarmStore,
    private val settings: AppSettings,
    private val prefs: SharedPreferences,
    private val isAlarmRinging: (Long) -> Boolean = RingService::isActiveFor,
) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private var lastExactMode: Boolean? = null

    fun sync(alarm: Alarm, now: Instant = Instant.now()): Instant? {
        cancel(alarm.id)
        if (!settings.privacyAccepted.value || !alarm.enabled) return null
        val next = NextTriggerCalculator.nextIncludingSnooze(alarm, now, settings.alarmZone())
        if (next == null) {
            if (shouldDisableOneShotWhenNoNext(alarm, isAlarmRinging(alarm.id))) {
                DiagLog.log("Alarm#${alarm.id} has no next occurrence")
                if (alarm.autoDeleteAfterDismiss) {
                    store.delete(alarm.id)
                } else {
                    store.upsert(alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null))
                }
            } else if (!alarm.isRepeating) {
                DiagLog.log("Alarm#${alarm.id} is actively ringing, keeping enabled until ring stops")
            } else {
                DiagLog.log("Alarm#${alarm.id} has no next occurrence")
            }
            return null
        }
        set(alarm.id, next)
        return next
    }

    /**
     * 进程启动对账：若为重启后首次运行则执行关机恢复并强制重排未来闹钟；
     * 无论是否首次启动，均统一走 2 分钟准点容差保留策略，绝不提前取消或覆写刚到点待消费的排程。
     */
    fun reconcileOnAppStart() {
        if (!settings.privacyAccepted.value) {
            DiagLog.log("Skip app_start reconcile: privacy not accepted")
            return
        }
        val now = Instant.now()
        val firstSinceBoot = isFirstRunSinceBoot()
        if (firstSinceBoot) {
            DiagLog.log("First run since boot (bootCount=${bootCount()}, elapsedSec=${SystemClock.elapsedRealtime() / 1000})")
            recoverMissed(now)
        }
        reconcileActiveAlarms(now, forceRescheduleFuture = firstSinceBoot)
        if (firstSinceBoot) {
            DiagLog.log(DiagLog.nextAlarmClock(alarmManager))
        }
    }

    fun reconcileOnResume() {
        if (!settings.privacyAccepted.value) return
        val now = Instant.now()
        val firstSinceBoot = isFirstRunSinceBoot()
        if (firstSinceBoot) {
            DiagLog.log("First run since boot (bootCount=${bootCount()}, elapsedSec=${SystemClock.elapsedRealtime() / 1000})")
            recoverMissed(now)
        }
        reconcileActiveAlarms(now, forceRescheduleFuture = firstSinceBoot)
    }

    private fun reconcileActiveAlarms(now: Instant, forceRescheduleFuture: Boolean) {
        val exactNow = canScheduleExact()
        val exactChanged = lastExactMode != null && lastExactMode != exactNow
        lastExactMode = exactNow
        val zone = settings.alarmZone()
        for (alarm in store.alarms.value) {
            val currentScheduled = scheduledAt(alarm.id)
            val ringing = isAlarmRinging(alarm.id)
            val nextTrigger = if (alarm.enabled && (currentScheduled == null || currentScheduled.isAfter(now))) {
                NextTriggerCalculator.nextIncludingSnooze(alarm, now, zone)
            } else {
                null
            }
            when (
                val decision = AlarmReconcilePolicy.evaluateActiveAlarm(
                    alarm = alarm,
                    currentScheduled = currentScheduled,
                    nextTrigger = nextTrigger,
                    now = now,
                    appZone = zone,
                    isActivelyRinging = ringing,
                    forceRescheduleFuture = forceRescheduleFuture,
                    exactModeChanged = exactChanged,
                )
            ) {
                is AlarmReconcilePolicy.ActiveDecision.CancelDisabled -> {
                    if (decision.hasExistingSchedule) cancel(alarm.id)
                }
                AlarmReconcilePolicy.ActiveDecision.PreserveDueOrRinging -> {
                    // 正在响铃中或仍在 2 分钟准点容差内，严禁取消或覆写，保留现有排程交由响铃流程消费
                    continue
                }
                is AlarmReconcilePolicy.ActiveDecision.ExpireAndNotifyDelayed -> {
                    DiagLog.log("Alarm#${alarm.id} expired unconsumed schedule at ${DiagLog.time(decision.missedAt)}")
                    val cleaned = if (alarm.snoozeAt != null) {
                        store.upsert(alarm.copy(snoozeAt = null))
                    } else {
                        alarm
                    }
                    MissedAlarmNotifier.notify(
                        context = context,
                        alarm = cleaned,
                        missedAt = decision.missedAt,
                        zone = NextTriggerCalculator.zoneOf(cleaned, zone),
                        reason = MissedAlarmNotifier.MissedReason.DELAYED,
                    )
                    if (cleaned.autoDeleteAfterDismiss) {
                        cancel(cleaned.id)
                        store.delete(cleaned.id)
                    } else {
                        sync(cleaned, now)
                    }
                }
                is AlarmReconcilePolicy.ActiveDecision.ClearAndMaybeDisable -> {
                    if (decision.hasExistingSchedule) cancel(alarm.id)
                    if (decision.disableOneShot) {
                        if (alarm.autoDeleteAfterDismiss) {
                            store.delete(alarm.id)
                        } else {
                            store.upsert(alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null))
                        }
                    } else if (!alarm.isRepeating && ringing) {
                        DiagLog.log("Alarm#${alarm.id} is actively ringing, keeping enabled until ring stops")
                    }
                }
                is AlarmReconcilePolicy.ActiveDecision.ScheduleNext -> {
                    cancel(alarm.id)
                    set(alarm.id, decision.triggerAt)
                }
                AlarmReconcilePolicy.ActiveDecision.KeepExisting -> Unit
            }
        }
    }

    fun rescheduleAll(reason: String) {
        if (!settings.privacyAccepted.value) {
            DiagLog.log("Skip reschedule ($reason): privacy not accepted")
            return
        }
        val now = Instant.now()
        if (isFirstRunSinceBoot()) {
            DiagLog.log("First run since boot (bootCount=${bootCount()}, elapsedSec=${SystemClock.elapsedRealtime() / 1000})")
            recoverMissed(now)
        }
        val alarms = store.alarms.value
        DiagLog.log("Reschedule all ($reason): total=${alarms.size}, enabled=${alarms.count { it.enabled }}")
        // 统一复用 reconcileActiveAlarms 的 2 分钟准点容差保护，严禁 BOOT_COMPLETED / TIME_SET 取消刚到点待消费排程
        reconcileActiveAlarms(now, forceRescheduleFuture = true)
        DiagLog.log(DiagLog.nextAlarmClock(alarmManager))
    }

    fun cancelAll(reason: String): Int {
        val alarms = store.alarms.value
        val activeIds = buildSet {
            alarms.forEach { add(it.id) }
            prefs.all.keys
                .filter { it.startsWith(KEY_SCHEDULED_PREFIX) }
                .mapNotNull { it.removePrefix(KEY_SCHEDULED_PREFIX).toLongOrNull() }
                .forEach { add(it) }
        }
        activeIds.forEach { id ->
            cancel(id)
            GentleReminderNotifier.cancel(context, id)
            MissedAlarmNotifier.cancel(context, id)
        }
        val enabledCount = alarms.count { it.enabled }
        DiagLog.log("Cancelled all schedules ($reason): cleared=${activeIds.size}, previouslyEnabled=$enabledCount")
        return enabledCount
    }

    fun cancel(id: Long) {
        alarmManager.cancel(firePendingIntent(id))
        prefs.edit().remove(keyScheduled(id)).apply()
    }

    fun scheduleLockScreenTest(delaySeconds: Long = TEST_RING_DELAY_SECONDS): Instant {
        val target = Instant.now().plusSeconds(delaySeconds)
        cancel(RingService.TEST_ALARM_ID)
        RingService.clearTestRingResult()
        DiagLog.log("Scheduled lock-screen ring test in ${delaySeconds}s")
        set(RingService.TEST_ALARM_ID, target)
        return target
    }

    fun cancelLockScreenTest() {
        cancel(RingService.TEST_ALARM_ID)
    }

    fun scheduledLockScreenTestAt(): Instant? =
        scheduledAt(RingService.TEST_ALARM_ID)?.takeIf { it.isAfter(Instant.now()) }

    private fun recoverMissed(now: Instant) {
        val appZone = settings.alarmZone()
        store.alarms.value.forEach { alarm ->
            val missed = scheduledAt(alarm.id)?.takeIf { alarm.enabled && !it.isAfter(now) } ?: return@forEach
            DiagLog.log("Alarm#${alarm.id} missed during power-off at ${DiagLog.time(missed)}")
            when (val decision = AlarmReconcilePolicy.evaluateBootMissed(alarm, missed, now, appZone)) {
                is AlarmReconcilePolicy.BootMissedDecision.ScheduleRecovery -> {
                    // 直接安排独立补响，保留原 scheduledAt 供 2 分钟容差保护与延迟计算，严禁借壳污染 snoozeAt
                    set(
                        id = alarm.id,
                        triggerAt = decision.triggerAt,
                        recordedScheduledAt = decision.originalScheduledAt,
                    )
                }
                is AlarmReconcilePolicy.BootMissedDecision.NotifyPowerOffMissed -> {
                    val cleaned = if (alarm.snoozeAt != null) {
                        store.upsert(alarm.copy(snoozeAt = null))
                    } else {
                        alarm
                    }
                    // 清理已过期的 scheduled 记录，避免紧随其后的 reconcileActiveAlarms 重复发送延迟错过通知
                    cancel(alarm.id)
                    MissedAlarmNotifier.notify(
                        context = context,
                        alarm = cleaned,
                        missedAt = decision.missedAt,
                        zone = NextTriggerCalculator.zoneOf(cleaned, appZone),
                        reason = MissedAlarmNotifier.MissedReason.POWER_OFF,
                    )
                    if (cleaned.autoDeleteAfterDismiss) {
                        store.delete(cleaned.id)
                    }
                }
            }
        }
    }

    private fun isFirstRunSinceBoot(): Boolean {
        val boot = bootCount()
        val last = prefs.getInt(KEY_BOOT_COUNT, Int.MIN_VALUE)
        if (boot == last) return false
        prefs.edit()
            .putInt(KEY_BOOT_COUNT, boot)
            .putBoolean(KEY_RAN_IN_EARLIER_BOOT, last != Int.MIN_VALUE)
            .apply()
        return true
    }

    fun markBootBroadcastReceived() {
        prefs.edit().putInt(KEY_BOOT_RECEIVED, bootCount()).apply()
    }

    fun acknowledgeAutostartFixedForCurrentBoot() {
        prefs.edit().putInt(KEY_AUTOSTART_ACK_BOOT, bootCount()).apply()
    }

    fun bootBroadcastBlocked(): Boolean {
        val currentBoot = bootCount()
        if (currentBoot < 0) return false
        return prefs.getBoolean(KEY_RAN_IN_EARLIER_BOOT, false) &&
            prefs.getInt(KEY_BOOT_RECEIVED, Int.MIN_VALUE) != currentBoot &&
            prefs.getInt(KEY_AUTOSTART_ACK_BOOT, Int.MIN_VALUE) != currentBoot &&
            SystemClock.elapsedRealtime() > BOOT_BROADCAST_DELAY.toMillis()
    }

    private fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    fun scheduledAt(id: Long): Instant? =
        prefs.getLong(keyScheduled(id), -1).takeIf { it >= 0 }?.let(Instant::ofEpochMilli)

    private fun keyScheduled(id: Long) = "$KEY_SCHEDULED_PREFIX$id"

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun set(
        id: Long,
        triggerAt: Instant,
        recordedScheduledAt: Instant = triggerAt,
    ) {
        prefs.edit().putLong(keyScheduled(id), recordedScheduledAt.toEpochMilli()).apply()
        val fire = firePendingIntent(id, recordedScheduledAt.toEpochMilli())
        val suffix = buildString {
            if (recordedScheduledAt != triggerAt) {
                append(" (boot recovery for ${DiagLog.time(recordedScheduledAt)})")
            }
            if (!canScheduleExact()) {
                append(" (inexact)")
            }
        }
        DiagLog.log("Alarm#$id scheduled at ${DiagLog.time(triggerAt)}$suffix")
        if (canScheduleExact()) {
            val show = PendingIntent.getActivity(
                context,
                0,
                App.launchAppIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt.toEpochMilli(), show), fire)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt.toEpochMilli(), fire)
        }
    }

    private fun firePendingIntent(id: Long, scheduledAtMillis: Long? = null): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .putExtra(AlarmReceiver.EXTRA_ALARM_ID, id)
        if (scheduledAtMillis != null) {
            intent.putExtra(AlarmReceiver.EXTRA_SCHEDULED_AT, scheduledAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val TEST_RING_DELAY_SECONDS = 10L
        private const val KEY_SCHEDULED_PREFIX = "scheduled_"
        private const val KEY_BOOT_COUNT = "boot_count"
        private const val KEY_BOOT_RECEIVED = "boot_broadcast_received"
        private const val KEY_AUTOSTART_ACK_BOOT = "autostart_ack_boot"
        private const val KEY_RAN_IN_EARLIER_BOOT = "ran_in_earlier_boot"
        private val BOOT_BROADCAST_DELAY: Duration = Duration.ofMinutes(3)

        /** 仅当非重复单次闹钟未处于活跃响铃中且无下一次触发时，才允许将其自动落盘为关闭。 */
        internal fun shouldDisableOneShotWhenNoNext(alarm: Alarm, isActivelyRinging: Boolean): Boolean =
            !alarm.isRepeating && !isActivelyRinging
    }
}
