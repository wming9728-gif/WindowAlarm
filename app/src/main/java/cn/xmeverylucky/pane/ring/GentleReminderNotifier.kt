package cn.xmeverylucky.pane.ring

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.di.paneEntryPoint
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.format.describeWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

object GentleReminderNotifier {

    private const val NOTIFICATION_BASE_ID = 2000
    private const val MAX_SOUND_MS = 2_500L
    private val notifierScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activePlayingAlarmId: Long = -1L
    private var stopActiveSound: (() -> Unit)? = null

    fun notificationId(alarmId: Long): Int = NOTIFICATION_BASE_ID + alarmId.toInt()

    fun cancel(context: Context, alarmId: Long) {
        if (activePlayingAlarmId == alarmId) {
            stopActiveSound?.invoke()
        }
        context.getSystemService(NotificationManager::class.java)?.cancel(notificationId(alarmId))
    }

    fun notify(context: Context, alarm: Alarm, pendingResult: BroadcastReceiver.PendingResult? = null) {
        val entryPoint = context.paneEntryPoint()
        val settings = entryPoint.appSettings()
        val alarmZone = settings.alarmZone()
        val today = LocalDate.now(alarmZone)
        val counts = entryPoint.habitStore().countsOn(today)

        val title = alarm.label.ifBlank {
            when (alarm.habitType) {
                HabitType.WATER -> context.getString(R.string.gentle_title_water)
                HabitType.STAND -> context.getString(R.string.gentle_title_stand)
                HabitType.NONE -> context.getString(R.string.gentle_title_default)
            }
        }
        val text = when (alarm.habitType) {
            HabitType.WATER -> context.getString(R.string.gentle_body_water_format, counts.water)
            HabitType.STAND -> context.getString(R.string.gentle_body_stand_format, counts.stand)
            HabitType.NONE -> describeWindow(alarm)
        }

        val openApp = PendingIntent.getActivity(
            context,
            notificationId(alarm.id),
            App.launchAppIntent(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val builder = NotificationCompat.Builder(context, App.CHANNEL_GENTLE)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openApp)

        if (alarm.habitType != HabitType.NONE) {
            val checkInText = context.getString(
                if (alarm.habitType == HabitType.WATER) {
                    R.string.gentle_action_checkin_water
                } else {
                    R.string.gentle_action_checkin_stand
                },
            )
            builder.addAction(
                0,
                checkInText,
                HabitActionReceiver.actionIntent(context, HabitActionReceiver.ACTION_CHECK_IN, alarm),
            )
        }
        val now = Instant.now()
        val canSnooze = NextTriggerCalculator.computeSnoozeTarget(alarm, now, alarmZone) != null
        val hasMoreInWindow = alarm.mode == AlarmMode.REPEAT_IN_WINDOW &&
            NextTriggerCalculator.hasRemainingGridPointsInWindow(alarm, now, alarmZone)
        if (canSnooze) {
            builder.addAction(
                0,
                context.getString(R.string.gentle_action_snooze_format, alarm.snoozeMinutes),
                HabitActionReceiver.actionIntent(context, HabitActionReceiver.ACTION_SNOOZE, alarm),
            )
        }
        if (hasMoreInWindow) {
            builder.addAction(
                0,
                context.getString(R.string.alarm_action_end_window),
                HabitActionReceiver.actionIntent(context, HabitActionReceiver.ACTION_END_WINDOW, alarm),
            )
        }

        try {
            context.getSystemService(NotificationManager::class.java)
                ?.notify(notificationId(alarm.id), builder.build())
            DiagLog.log("Alarm#${alarm.id} gentle notification posted (habit=${alarm.habitType})")
        } catch (e: SecurityException) {
            DiagLog.error("Alarm#${alarm.id} failed to post gentle notification", e)
        }

        if (settings.globalVibrate.value && alarm.vibrate) {
            AlarmFeedback.startVibration(
                context = context,
                pattern = longArrayOf(0, 160, 100, 160),
                repeat = -1,
                isAlarmUsage = false,
            )
        }
        playShortSound(context, alarm, pendingResult)
    }

    private fun playShortSound(
        context: Context,
        alarm: Alarm,
        pendingResult: BroadcastReceiver.PendingResult?,
    ) {
        if (alarm.ringtoneUri == Alarm.SILENT_URI) {
            pendingResult?.finish()
            return
        }
        val uri = alarm.ringtoneUri?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (uri == null) {
            pendingResult?.finish()
            return
        }

        stopActiveSound?.invoke()

        val mp = MediaPlayer()
        var finished = false
        var timeoutJob: Job? = null

        fun cleanup() {
            if (finished) return
            finished = true
            timeoutJob?.cancel()
            if (stopActiveSound != null && activePlayingAlarmId == alarm.id) {
                stopActiveSound = null
                activePlayingAlarmId = -1L
            }
            mp.setOnCompletionListener(null)
            mp.setOnErrorListener(null)
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                mp.release()
            } catch (_: Exception) {
            }
            pendingResult?.finish()
        }

        activePlayingAlarmId = alarm.id
        stopActiveSound = ::cleanup

        val started = try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            mp.setDataSource(context, uri)
            mp.isLooping = false
            mp.setOnCompletionListener { cleanup() }
            mp.setOnErrorListener { _, _, _ ->
                cleanup()
                true
            }
            mp.prepare()
            mp.start()
            timeoutJob = notifierScope.launch {
                delay(MAX_SOUND_MS)
                cleanup()
            }
            true
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }

        if (!started) {
            cleanup()
        }
    }
}
