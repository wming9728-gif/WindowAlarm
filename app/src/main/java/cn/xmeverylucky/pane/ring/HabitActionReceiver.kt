package cn.xmeverylucky.pane.ring

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

@AndroidEntryPoint
class HabitActionReceiver : BroadcastReceiver() {

    @Inject lateinit var settings: AppSettings
    @Inject lateinit var habitStore: HabitStore
    @Inject lateinit var coordinator: AlarmCoordinator

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1)
        if (!settings.privacyAccepted.value) {
            GentleReminderNotifier.cancel(context, alarmId)
            return
        }
        when (intent.action) {
            ACTION_CHECK_IN -> {
                val typeName = intent.getStringExtra(EXTRA_HABIT_TYPE)
                val type = HabitType.entries.firstOrNull { it.name == typeName } ?: HabitType.NONE
                if (type != HabitType.NONE) {
                    val today = LocalDate.now(settings.alarmZone())
                    val updated = habitStore.add(type, today, 1)
                    DiagLog.log("Habit#$alarmId checked in: type=$type, water=${updated.water}, stand=${updated.stand}")
                }
                GentleReminderNotifier.cancel(context, alarmId)
            }
            ACTION_SNOOZE -> {
                coordinator.snooze(alarmId, Instant.now())
                GentleReminderNotifier.cancel(context, alarmId)
            }
            ACTION_END_WINDOW -> {
                coordinator.endWindow(alarmId, Instant.now())
                GentleReminderNotifier.cancel(context, alarmId)
            }
        }
    }

    companion object {
        const val ACTION_CHECK_IN = "cn.xmeverylucky.pane.HABIT_CHECK_IN"
        const val ACTION_SNOOZE = "cn.xmeverylucky.pane.HABIT_SNOOZE"
        const val ACTION_END_WINDOW = "cn.xmeverylucky.pane.HABIT_END_WINDOW"
        private const val EXTRA_ALARM_ID = "alarm_id"
        private const val EXTRA_HABIT_TYPE = "habit_type"

        fun actionIntent(context: Context, action: String, alarm: Alarm): PendingIntent {
            val intent = Intent(context, HabitActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ALARM_ID, alarm.id)
                .putExtra(EXTRA_HABIT_TYPE, alarm.habitType.name)
            return PendingIntent.getBroadcast(
                context,
                action.hashCode() * 31 + alarm.id.toInt(),
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
