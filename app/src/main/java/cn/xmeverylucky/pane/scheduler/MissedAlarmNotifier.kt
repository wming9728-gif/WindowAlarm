package cn.xmeverylucky.pane.scheduler

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.format.formatInstant
import java.time.Instant
import java.time.ZoneId

object MissedAlarmNotifier {

    enum class MissedReason {
        POWER_OFF,
        DELAYED,
        TIMEOUT,
        REPLACED,
    }

    private const val NOTIFICATION_ID_BASE = 1000

    fun cancel(context: Context, alarmId: Long) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                .cancel(NOTIFICATION_ID_BASE + alarmId.toInt())
        }
    }

    fun notify(
        context: Context,
        alarm: Alarm,
        missedAt: Instant,
        zone: ZoneId,
        reason: MissedReason = MissedReason.POWER_OFF,
    ) {
        val open = PendingIntent.getActivity(
            context,
            0,
            App.launchAppIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val alarmName = alarm.label.ifBlank { context.getString(R.string.alarm_default_label) }
        val bodyRes = when (reason) {
            MissedReason.POWER_OFF -> R.string.missed_alarm_body_format
            MissedReason.DELAYED -> R.string.missed_alarm_delayed_body_format
            MissedReason.TIMEOUT -> R.string.missed_alarm_timeout_body_format
            MissedReason.REPLACED -> R.string.missed_alarm_replaced_body_format
        }
        val notification = NotificationCompat.Builder(context, App.CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(context.getString(R.string.missed_alarm_title_format, alarmName))
            .setContentText(context.getString(bodyRes, formatInstant(missedAt, zone)))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID_BASE + alarm.id.toInt(), notification)
        }
    }
}
