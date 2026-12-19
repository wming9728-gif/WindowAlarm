package cn.xmeverylucky.pane.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.app.KeyguardManager
import android.content.Intent
import android.os.PowerManager
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.ring.GentleReminderNotifier
import cn.xmeverylucky.pane.ring.RingService
import java.time.Duration
import java.time.Instant

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ALARM_ID, -1)
        val app = App.of(context)
        if (!app.settings.privacyAccepted.value) {
            DiagLog.log("Alarm#$id fired without privacy consent, cancelled")
            app.scheduler.cancel(id)
            return
        }
        if (id == RingService.TEST_ALARM_ID) {
            val scheduled = app.scheduler.scheduledAt(id)
            val delayMs = scheduled?.let { Duration.between(it, Instant.now()).toMillis().coerceAtLeast(0L) } ?: 0L
            app.scheduler.cancel(id)
            DiagLog.log("Lock-screen test fired, ${deviceState(context, scheduled)}")
            try {
                RingService.acquireHandoffWakeLock(context)
                RingService.start(context, id, delayMs)
            } catch (e: RuntimeException) {
                RingService.releaseHandoffWakeLock()
                DiagLog.error("Lock-screen test failed to start", e)
                throw e
            }
            return
        }
        val alarm = app.store.get(id)
        val now = Instant.now()
        val extraScheduled = intent.getLongExtra(EXTRA_SCHEDULED_AT, -1L)
            .takeIf { it > 0L }
            ?.let(Instant::ofEpochMilli)
        val scheduled = extraScheduled ?: app.scheduler.scheduledAt(id)
        val delayMs = scheduled?.let { Duration.between(it, now).toMillis().coerceAtLeast(0L) } ?: 0L
        val stateLabel = if (alarm == null) "missing" else if (alarm.enabled) "firing" else "disabled"
        DiagLog.log("Alarm#$id fired ($stateLabel), ${deviceState(context, scheduled)}")
        if (alarm == null || !alarm.enabled) return

        val appZone = app.settings.alarmZone()
        if (!AlarmFiringPolicy.shouldFireNow(alarm, scheduled, now, appZone)) {
            DiagLog.log(
                "Alarm#$id skipped late/out-of-window firing (scheduled=${scheduled?.let(DiagLog::time) ?: "unknown"}, delay=${delayMs}ms)",
            )
            val cleaned = if (alarm.snoozeAt != null) {
                app.store.upsert(alarm.copy(snoozeAt = null))
            } else {
                alarm
            }
            MissedAlarmNotifier.notify(
                context = context,
                alarm = cleaned,
                missedAt = scheduled ?: now,
                zone = NextTriggerCalculator.zoneOf(cleaned, appZone),
                reason = MissedAlarmNotifier.MissedReason.DELAYED,
            )
            if (cleaned.autoDeleteAfterDismiss) {
                app.scheduler.cancel(cleaned.id)
                app.store.delete(cleaned.id)
            } else {
                app.scheduler.sync(cleaned, now)
            }
            return
        }

        val referenceEpochMillis = scheduled?.toEpochMilli() ?: now.toEpochMilli()
        if (alarm.reminderStyle == ReminderStyle.GENTLE) {
            var pendingResult: PendingResult? = null
            try {
                pendingResult = goAsync()
                GentleReminderNotifier.notify(context, alarm, pendingResult)
            } catch (e: RuntimeException) {
                pendingResult?.finish()
                DiagLog.error("Alarm#$id failed to start gentle reminder", e)
                throw e
            }
            // 闹钟已触发提醒，无条件清空此前残留的 snoozeAt，防止旧贪睡在后续非预期时间点诈尸
            val updated = if (alarm.snoozeAt != null) {
                app.store.upsert(alarm.copy(snoozeAt = null))
            } else {
                alarm
            }
            app.scheduler.sync(updated, now)
            return
        }

        // 先锁定交接态并完成主线程写库与排程同步，最后再调起 startForegroundService，
        // 避免广播阶段磁盘 I/O 或 AlarmManager IPC 挤占 Android 12+ 前台服务启动超时窗口
        RingService.acquireHandoffWakeLock(context)
        RingService.markStarting(id)
        try {
            val updated = if (alarm.snoozeAt != null) {
                app.store.upsert(alarm.copy(snoozeAt = null))
            } else {
                alarm
            }
            app.scheduler.sync(updated, now)
            RingService.start(
                context = context,
                alarmId = id,
                triggerDelayMs = delayMs,
                scheduledAtMillis = referenceEpochMillis,
                alreadyMarkedStarting = true,
            )
        } catch (e: RuntimeException) {
            RingService.cancelStarting(id)
            RingService.releaseHandoffWakeLock()
            DiagLog.error("Alarm#$id failed to start RingService", e)
            throw e
        }
    }

    private fun deviceState(context: Context, scheduled: Instant?): String {
        val power = context.getSystemService(PowerManager::class.java)
        val late = scheduled?.let { "delay=${Duration.between(it, Instant.now()).toMillis() / 1000.0}s" } ?: "scheduled=unknown"
        return "$late, interactive=${power.isInteractive}, keyguard=${context.getSystemService(KeyguardManager::class.java).isKeyguardLocked}, " +
            "doze=${power.isDeviceIdleMode}, powerSave=${power.isPowerSaveMode}"
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_SCHEDULED_AT = "scheduled_at"
    }
}
