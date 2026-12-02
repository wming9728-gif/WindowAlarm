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
) {

    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    private var lastExactMode: Boolean? = null

    fun sync(alarm: Alarm, now: Instant = Instant.now()): Instant? {
        cancel(alarm.id)
        if (!settings.privacyAccepted.value || !alarm.enabled) return null
        val next = NextTriggerCalculator.nextIncludingSnooze(alarm, now, settings.alarmZone())
        if (next == null) {
            DiagLog.log("Alarm#${alarm.id} has no next occurrence")
            if (!alarm.isRepeating) {
                store.upsert(alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null))
            }
            return null
        }
        set(alarm.id, next)
        return next
    }

    /**
     * 进程启动对账：若为重启后首次运行则执行关机恢复并全量重排；
     * 若为后台冷启动（例如由 AlarmReceiver 唤醒），绝不提前取消或覆写 2 分钟内刚到期的排程。
     */
    fun reconcileOnAppStart() {
        if (!settings.privacyAccepted.value) {
            DiagLog.log("Skip app_start reconcile: privacy not accepted")
            return
        }
        val now = Instant.now()
        if (isFirstRunSinceBoot()) {
            DiagLog.log("First run since boot (bootCount=${bootCount()}, elapsedSec=${SystemClock.elapsedRealtime() / 1000})")
            recoverMissed(now)
            val alarms = store.alarms.value
            alarms.forEach { sync(it, now) }
            lastExactMode = canScheduleExact()
            DiagLog.log(DiagLog.nextAlarmClock(alarmManager))
            return
        }
        reconcileActiveAlarms(now)
    }

    fun reconcileOnResume() {
        if (!settings.privacyAccepted.value) return
        val now = Instant.now()
        if (isFirstRunSinceBoot()) {
            DiagLog.log("First run since boot (bootCount=${bootCount()}, elapsedSec=${SystemClock.elapsedRealtime() / 1000})")
            recoverMissed(now)
            val alarms = store.alarms.value
            alarms.forEach { sync(it, now) }
            lastExactMode = canScheduleExact()
            return
        }
        reconcileActiveAlarms(now)
    }

    private fun reconcileActiveAlarms(now: Instant) {
        val exactNow = canScheduleExact()
        val exactChanged = lastExactMode != null && lastExactMode != exactNow
        lastExactMode = exactNow
        val zone = settings.alarmZone()
        for (alarm in store.alarms.value) {
            val currentScheduled = scheduledAt(alarm.id)
            if (!alarm.enabled) {
                if (currentScheduled != null) cancel(alarm.id)
                continue
            }
            if (currentScheduled != null && !currentScheduled.isAfter(now)) {
                if (AlarmFiringPolicy.shouldFireNow(alarm, currentScheduled, now, zone)) {
                    // 刚到期且仍在 2 分钟准点容差内，保留现有排程交由 AlarmReceiver 消费
                    continue
                }
                // 已超准点容差或已越过窗口上限仍未被系统派发，清理残留贪睡并发送错过通知
                DiagLog.log("Alarm#${alarm.id} expired unconsumed schedule at ${DiagLog.time(currentScheduled)}")
                val cleaned = if (alarm.snoozeAt != null) {
                    store.upsert(alarm.copy(snoozeAt = null))
                } else {
                    alarm
                }
                MissedAlarmNotifier.notify(
                    context = context,
                    alarm = cleaned,
                    missedAt = currentScheduled,
                    zone = NextTriggerCalculator.zoneOf(cleaned, zone),
                    reason = MissedAlarmNotifier.MissedReason.DELAYED,
                )
                sync(cleaned, now)
                continue
            }
            val next = NextTriggerCalculator.nextIncludingSnooze(alarm, now, zone)
            if (next == null) {
                if (currentScheduled != null) cancel(alarm.id)
                if (!alarm.isRepeating) {
                    store.upsert(alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null))
                }
            } else if (exactChanged || currentScheduled == null || currentScheduled.toEpochMilli() != next.toEpochMilli()) {
                cancel(alarm.id)
                set(alarm.id, next)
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
        alarms.forEach { sync(it, now) }
        lastExactMode = canScheduleExact()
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
            if (AlarmFiringPolicy.shouldFireNow(alarm, missed, now, appZone)) {
                store.upsert(alarm.copy(snoozeAt = now.plusSeconds(2).toEpochMilli()))
            } else {
                val cleaned = if (alarm.snoozeAt != null) {
                    store.upsert(alarm.copy(snoozeAt = null))
                } else {
                    alarm
                }
                MissedAlarmNotifier.notify(
                    context = context,
                    alarm = cleaned,
                    missedAt = missed,
                    zone = NextTriggerCalculator.zoneOf(cleaned, appZone),
                    reason = MissedAlarmNotifier.MissedReason.POWER_OFF,
                )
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

    fun bootBroadcastBlocked(): Boolean =
        prefs.getBoolean(KEY_RAN_IN_EARLIER_BOOT, false) &&
            prefs.getInt(KEY_BOOT_RECEIVED, Int.MIN_VALUE) != bootCount() &&
            SystemClock.elapsedRealtime() > BOOT_BROADCAST_DELAY.toMillis()

    private fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    fun scheduledAt(id: Long): Instant? =
        prefs.getLong(keyScheduled(id), -1).takeIf { it >= 0 }?.let(Instant::ofEpochMilli)

    private fun keyScheduled(id: Long) = "$KEY_SCHEDULED_PREFIX$id"

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun set(id: Long, at: Instant) {
        prefs.edit().putLong(keyScheduled(id), at.toEpochMilli()).apply()
        val fire = firePendingIntent(id, at.toEpochMilli())
        DiagLog.log("Alarm#$id scheduled at ${DiagLog.time(at)}${if (canScheduleExact()) "" else " (inexact)"}")
        if (canScheduleExact()) {
            val show = PendingIntent.getActivity(
                context,
                0,
                App.launchAppIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilli(), show), fire)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), fire)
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
        private const val KEY_RAN_IN_EARLIER_BOOT = "ran_in_earlier_boot"
        private val BOOT_BROADCAST_DELAY: Duration = Duration.ofMinutes(3)
    }
}
