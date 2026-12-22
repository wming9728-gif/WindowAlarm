package cn.xmeverylucky.pane.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import java.time.LocalDate
import java.time.LocalTime

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val label: String,
    val enabled: Boolean,
    val zoneId: String?,
    val mode: AlarmMode,
    val windowStart: LocalTime,
    val windowEnd: LocalTime?,
    val intervalMinutes: Int,
    val scheduleMode: ScheduleMode,
    val weekdays: Int,
    val oneShotDate: LocalDate?,
    val oneShotDateExplicit: Boolean,
    val skipDates: Set<LocalDate>,
    val includeDates: Set<LocalDate>,
    val ringtoneUri: String?,
    val vibrate: Boolean,
    val snoozeMinutes: Int,
    val dismissedUntil: Long?,
    val snoozeAt: Long?,
    val reminderStyle: ReminderStyle,
    val habitType: HabitType,
    val autoDeleteAfterDismiss: Boolean,
) {
    fun toDomain(): Alarm = Alarm(
        id = id,
        label = label,
        enabled = enabled,
        zoneId = zoneId,
        mode = mode,
        windowStart = windowStart,
        windowEnd = windowEnd,
        intervalMinutes = intervalMinutes,
        scheduleMode = scheduleMode,
        weekdays = weekdays,
        oneShotDate = oneShotDate,
        oneShotDateExplicit = oneShotDateExplicit,
        skipDates = skipDates,
        includeDates = includeDates,
        ringtoneUri = ringtoneUri,
        vibrate = vibrate,
        snoozeMinutes = snoozeMinutes,
        dismissedUntil = dismissedUntil,
        snoozeAt = snoozeAt,
        reminderStyle = reminderStyle,
        habitType = habitType,
        autoDeleteAfterDismiss = autoDeleteAfterDismiss,
    )
}

fun Alarm.toEntity(): AlarmEntity = AlarmEntity(
    id = id,
    label = label,
    enabled = enabled,
    zoneId = zoneId,
    mode = mode,
    windowStart = windowStart,
    windowEnd = windowEnd,
    intervalMinutes = intervalMinutes,
    scheduleMode = scheduleMode,
    weekdays = weekdays,
    oneShotDate = oneShotDate,
    oneShotDateExplicit = oneShotDateExplicit,
    skipDates = skipDates,
    includeDates = includeDates,
    ringtoneUri = ringtoneUri,
    vibrate = vibrate,
    snoozeMinutes = snoozeMinutes,
    dismissedUntil = dismissedUntil,
    snoozeAt = snoozeAt,
    reminderStyle = reminderStyle,
    habitType = habitType,
    autoDeleteAfterDismiss = autoDeleteAfterDismiss,
)
