package cn.xmeverylucky.pane.core.database

import androidx.room.TypeConverter
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

class PaneTypeConverters {

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun toLocalTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        return try {
            LocalTime.parse(raw)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toLocalDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return try {
            LocalDate.parse(raw)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    @TypeConverter
    fun fromDateSet(dates: Set<LocalDate>): String =
        dates.sorted().joinToString(",") { it.toString() }

    @TypeConverter
    fun toDateSet(raw: String?): Set<LocalDate> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { token ->
                val trimmed = token.trim()
                if (trimmed.isEmpty()) null else toLocalDate(trimmed)
            }
            .toSet()
    }

    @TypeConverter
    fun fromAlarmMode(mode: AlarmMode): String = mode.name

    @TypeConverter
    fun toAlarmMode(raw: String?): AlarmMode =
        enumValueOrDefault(raw, AlarmMode.FIXED)

    @TypeConverter
    fun fromScheduleMode(mode: ScheduleMode): String = mode.name

    @TypeConverter
    fun toScheduleMode(raw: String?): ScheduleMode =
        enumValueOrDefault(raw, ScheduleMode.WEEKDAYS)

    @TypeConverter
    fun fromReminderStyle(style: ReminderStyle): String = style.name

    @TypeConverter
    fun toReminderStyle(raw: String?): ReminderStyle =
        enumValueOrDefault(raw, ReminderStyle.FULL_ALARM)

    @TypeConverter
    fun fromHabitType(type: HabitType): String = type.name

    @TypeConverter
    fun toHabitType(raw: String?): HabitType =
        enumValueOrDefault(raw, HabitType.NONE)

    private inline fun <reified E : Enum<E>> enumValueOrDefault(raw: String?, default: E): E {
        if (raw.isNullOrBlank()) return default
        return enumValues<E>().firstOrNull { it.name == raw } ?: default
    }
}
