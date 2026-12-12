package cn.xmeverylucky.pane.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.diag.DiagLog
import java.time.Instant

/**
 * 倒计时系统级精准排程器：使用 AlarmManager 保障切 Tab、退后台、锁屏、Doze 与进程被杀后准时唤醒。
 */
class TimerScheduler(
    private val context: Context,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(
        endAtElapsedMs: Long,
        endAtEpochMs: Long,
        sessionToken: Long,
    ) {
        val fire = firePendingIntent(sessionToken)
        if (canScheduleExact()) {
            val show = PendingIntent.getActivity(
                context,
                SHOW_REQUEST_CODE,
                App.launchTimerIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(endAtEpochMs, show), fire)
            DiagLog.log("Timer#$sessionToken scheduled exact at ${DiagLog.time(Instant.ofEpochMilli(endAtEpochMs))}")
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAtElapsedMs, fire)
            DiagLog.log("Timer#$sessionToken scheduled inexact at elapsed=$endAtElapsedMs")
        }
    }

    fun cancel() {
        alarmManager.cancel(firePendingIntent(sessionToken = -1L))
    }

    private fun firePendingIntent(sessionToken: Long): PendingIntent {
        val intent = Intent(context, TimerReceiver::class.java)
            .setAction(TimerReceiver.ACTION_TIMER_EXPIRED)
            .putExtra(TimerReceiver.EXTRA_SESSION_TOKEN, sessionToken)
        return PendingIntent.getBroadcast(
            context,
            FIRE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        private const val FIRE_REQUEST_CODE = 0x54494D45 // "TIME"
        private const val SHOW_REQUEST_CODE = 0x54494D46
    }
}
