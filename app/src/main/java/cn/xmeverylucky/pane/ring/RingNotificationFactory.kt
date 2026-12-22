package cn.xmeverylucky.pane.ring

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.RingBehavior
import cn.xmeverylucky.pane.format.describeWindow

internal object RingNotificationFactory {

    fun build(
        context: Context,
        alarm: Alarm,
        behavior: RingBehavior,
    ): Notification {
        val isTest = alarm.id == RingService.TEST_ALARM_ID
        val openIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt(),
            RingActivity.launchIntent(context, alarm.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val defaultAlarmLabel = context.getString(R.string.alarm_default_label)
        val contentText = when {
            isTest -> context.getString(R.string.ring_test_notification_text)
            behavior.isFinalWindowSafeguard -> context.getString(R.string.ring_final_safeguard_notif_text)
            else -> describeWindow(alarm)
        }
        val titleText = if (isTest) {
            context.getString(R.string.lock_test_screen_title)
        } else {
            alarm.label.ifBlank { defaultAlarmLabel }
        }

        val builder = NotificationCompat.Builder(context, App.CHANNEL_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(titleText)
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .setFullScreenIntent(openIntent, true)

        if (!behavior.isFinalWindowSafeguard) {
            if (!isTest && behavior.canSnooze) {
                builder.addAction(
                    0,
                    context.getString(R.string.ring_snooze_button_format, alarm.snoozeMinutes),
                    serviceActionIntent(context, RingService.ACTION_SNOOZE, alarm.id),
                )
            }
            builder.addAction(
                0,
                context.getString(R.string.ring_action_dismiss),
                serviceActionIntent(context, RingService.ACTION_DISMISS, alarm.id),
            )
            if (!isTest && alarm.mode == AlarmMode.REPEAT_IN_WINDOW && behavior.hasRemainingWindowOccurrences) {
                builder.addAction(
                    0,
                    context.getString(R.string.alarm_action_end_window),
                    serviceActionIntent(context, RingService.ACTION_END_WINDOW, alarm.id),
                )
            }
        }
        return builder.build()
    }

    private fun serviceActionIntent(context: Context, action: String, alarmId: Long): PendingIntent =
        PendingIntent.getService(
            context,
            action.hashCode() + alarmId.toInt(),
            Intent(context, RingService::class.java)
                .setAction(action)
                .putExtra(RingService.EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
