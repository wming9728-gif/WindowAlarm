package cn.xmeverylucky.pane.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.app.KeyguardManager
import android.content.Intent
import android.os.PowerManager
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.diag.DiagLog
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
            DiagLog.log("闹钟#$id 触发但隐私政策未同意，已注销并忽略")
            app.scheduler.cancel(id)
            return
        }
        if (id == RingService.TEST_ALARM_ID) {
            val scheduled = app.scheduler.scheduledAt(id)
            val delayMs = scheduled?.let { Duration.between(it, Instant.now()).toMillis().coerceAtLeast(0L) } ?: 0L
            app.scheduler.cancel(id)
            DiagLog.log("锁屏模拟响铃测试触发，${deviceState(context, scheduled)}")
            try {
                RingService.acquireHandoffWakeLock(context)
                RingService.start(context, id, delayMs)
            } catch (e: RuntimeException) {
                RingService.releaseHandoffWakeLock()
                DiagLog.error("锁屏模拟响铃测试启动失败", e)
                throw e
            }
            return
        }
        val alarm = app.store.get(id)
        val scheduled = app.scheduler.scheduledAt(id)
        val delayMs = scheduled?.let { Duration.between(it, Instant.now()).toMillis().coerceAtLeast(0L) } ?: 0L
        DiagLog.log("闹钟#$id 触发：${if (alarm == null) "找不到这个闹钟" else if (alarm.enabled) "开始响铃" else "已关闭，忽略"}，${deviceState(context, scheduled)}")
        if (alarm == null || !alarm.enabled) return

        var pendingResult: PendingResult? = null
        try {
            if (alarm.reminderStyle == ReminderStyle.GENTLE) {
                pendingResult = goAsync()
                GentleReminderNotifier.notify(context, alarm, pendingResult)
            } else {
                RingService.acquireHandoffWakeLock(context)
                RingService.start(context, id, delayMs)
            }
        } catch (e: RuntimeException) {
            RingService.releaseHandoffWakeLock()
            pendingResult?.finish()
            DiagLog.error("闹钟#$id 启动提醒失败", e)
            throw e
        }

        val now = Instant.now()
        val updated = if (alarm.snoozeAt != null && alarm.snoozeAt <= now.toEpochMilli() + 1000) {
            app.store.upsert(alarm.copy(snoozeAt = null))
        } else {
            alarm
        }
        app.scheduler.sync(updated, now)
    }

    private fun deviceState(context: Context, scheduled: Instant?): String {
        val power = context.getSystemService(PowerManager::class.java)
        val late = scheduled?.let { "比预定晚 ${Duration.between(it, Instant.now()).toMillis() / 1000.0} 秒" } ?: "预定时刻未知"
        return "$late，屏幕亮=${power.isInteractive}，锁屏=${context.getSystemService(KeyguardManager::class.java).isKeyguardLocked}，" +
            "Doze=${power.isDeviceIdleMode}，省电模式=${power.isPowerSaveMode}"
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
    }
}
