package cn.xmeverylucky.pane.core.database.migration

import androidx.room.withTransaction
import cn.xmeverylucky.pane.core.database.PaneDatabase
import cn.xmeverylucky.pane.core.database.entity.AlarmEntity
import cn.xmeverylucky.pane.core.database.entity.HabitRecordEntity
import cn.xmeverylucky.pane.core.database.entity.toEntity
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException

@Serializable
internal data class AlarmJsonDto(
    val id: Long = 0,
    val label: String = "",
    val enabled: Boolean = true,
    val zoneId: String? = null,
    val mode: String = AlarmMode.FIXED.name,
    val windowStart: String = "07:00",
    val windowEnd: String? = null,
    val intervalMinutes: Int = 5,
    val scheduleMode: String = ScheduleMode.WEEKDAYS.name,
    val weekdays: Int = 0,
    val oneShotDate: String? = null,
    val oneShotDateExplicit: Boolean = false,
    val skipDates: List<String> = emptyList(),
    val includeDates: List<String> = emptyList(),
    val ringtoneUri: String? = null,
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val dismissedUntil: Long? = null,
    val snoozeAt: Long? = null,
    val reminderStyle: String = ReminderStyle.FULL_ALARM.name,
    val habitType: String = HabitType.NONE.name,
    val autoDeleteAfterDismiss: Boolean = false,
) {
    fun toDomain(): Alarm = Alarm(
        id = id,
        label = label,
        enabled = enabled,
        zoneId = zoneId?.takeIf { it.isNotBlank() },
        mode = enumOrDefault(mode, AlarmMode.FIXED),
        windowStart = parseTimeOrDefault(windowStart, LocalTime.of(7, 0)),
        windowEnd = windowEnd?.let(::parseTimeOrNull),
        intervalMinutes = intervalMinutes.coerceAtLeast(1),
        scheduleMode = enumOrDefault(scheduleMode, ScheduleMode.WEEKDAYS),
        weekdays = weekdays,
        oneShotDate = oneShotDate?.let(::parseDateOrNull),
        oneShotDateExplicit = oneShotDateExplicit,
        skipDates = skipDates.mapNotNull(::parseDateOrNull).toSet(),
        includeDates = includeDates.mapNotNull(::parseDateOrNull).toSet(),
        ringtoneUri = ringtoneUri?.takeIf { it.isNotBlank() },
        vibrate = vibrate,
        snoozeMinutes = snoozeMinutes.coerceAtLeast(1),
        dismissedUntil = dismissedUntil,
        snoozeAt = snoozeAt,
        reminderStyle = enumOrDefault(reminderStyle, ReminderStyle.FULL_ALARM),
        habitType = enumOrDefault(habitType, HabitType.NONE),
        autoDeleteAfterDismiss = autoDeleteAfterDismiss,
    )

    companion object {
        fun fromDomain(alarm: Alarm): AlarmJsonDto = AlarmJsonDto(
            id = alarm.id,
            label = alarm.label,
            enabled = alarm.enabled,
            zoneId = alarm.zoneId,
            mode = alarm.mode.name,
            windowStart = alarm.windowStart.toString(),
            windowEnd = alarm.windowEnd?.toString(),
            intervalMinutes = alarm.intervalMinutes,
            scheduleMode = alarm.scheduleMode.name,
            weekdays = alarm.weekdays,
            oneShotDate = alarm.oneShotDate?.toString(),
            oneShotDateExplicit = alarm.oneShotDateExplicit,
            skipDates = alarm.skipDates.sorted().map { it.toString() },
            includeDates = alarm.includeDates.sorted().map { it.toString() },
            ringtoneUri = alarm.ringtoneUri,
            vibrate = alarm.vibrate,
            snoozeMinutes = alarm.snoozeMinutes,
            dismissedUntil = alarm.dismissedUntil,
            snoozeAt = alarm.snoozeAt,
            reminderStyle = alarm.reminderStyle.name,
            habitType = alarm.habitType.name,
            autoDeleteAfterDismiss = alarm.autoDeleteAfterDismiss,
        )
    }
}

object LegacyJsonMigrator {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    fun migrateIfNeededSync(database: PaneDatabase, storageDir: File) {
        val alarmsFile = File(storageDir, "alarms.json")
        val habitsFile = File(storageDir, "habits.json")
        if (!alarmsFile.isFile && !habitsFile.isFile) return

        val alarmEntities = if (alarmsFile.isFile) {
            readTextSafely(alarmsFile)?.let(::parseLegacyAlarms).orEmpty()
        } else {
            emptyList()
        }
        val habitEntities = if (habitsFile.isFile) {
            readTextSafely(habitsFile)?.let(::parseLegacyHabits).orEmpty()
        } else {
            emptyList()
        }

        database.runInTransaction {
            if (alarmEntities.isNotEmpty() && database.alarmDao().countSync() == 0) {
                database.alarmDao().upsertAllSync(alarmEntities)
            }
            if (habitEntities.isNotEmpty() && database.habitDao().getAllSync().isEmpty()) {
                database.habitDao().upsertAllSync(habitEntities)
            }
        }

        archiveLegacyFile(alarmsFile)
        archiveLegacyFile(habitsFile)
    }

    internal fun parseLegacyAlarms(rawJson: String): List<AlarmEntity> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            json.decodeFromString<List<AlarmJsonDto>>(rawJson)
                .map { it.toDomain().toEntity() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun parseLegacyHabits(rawJson: String): List<HabitRecordEntity> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val root = json.parseToJsonElement(rawJson) as? JsonObject ?: return emptyList()
            buildList {
                for ((dateKey, element) in root) {
                    val date = parseDateOrNull(dateKey) ?: continue
                    val obj = try {
                        element.jsonObject
                    } catch (_: IllegalArgumentException) {
                        continue
                    }
                    val water = obj["water"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(0) ?: 0
                    val stand = obj["stand"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(0) ?: 0
                    if (water > 0 || stand > 0) {
                        add(
                            HabitRecordEntity(
                                dateIso = date.toString(),
                                waterCount = water,
                                standCount = stand,
                            ),
                        )
                    }
                }
            }.sortedBy { it.dateIso }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun encodeAlarmDraft(alarm: Alarm): String =
        json.encodeToString(AlarmJsonDto.fromDomain(alarm))

    internal fun decodeAlarmDraft(rawJson: String): Alarm? {
        if (rawJson.isBlank()) return null
        return try {
            json.decodeFromString<AlarmJsonDto>(rawJson).toDomain()
        } catch (_: Exception) {
            null
        }
    }

    private fun readTextSafely(file: File): String? =
        try {
            file.readText(Charsets.UTF_8)
        } catch (_: IOException) {
            null
        }

    private fun archiveLegacyFile(file: File) {
        if (!file.isFile) return
        val archived = File(file.parentFile, "${file.name}.migrated")
        if (archived.exists()) {
            archived.delete()
        }
        if (!file.renameTo(archived)) {
            file.delete()
        }
    }
}

private inline fun <reified E : Enum<E>> enumOrDefault(raw: String?, default: E): E {
    if (raw.isNullOrBlank()) return default
    return enumValues<E>().firstOrNull { it.name == raw } ?: default
}

private fun parseTimeOrNull(raw: String): LocalTime? =
    try {
        LocalTime.parse(raw)
    } catch (_: DateTimeParseException) {
        null
    }

private fun parseTimeOrDefault(raw: String, fallback: LocalTime): LocalTime =
    parseTimeOrNull(raw) ?: fallback

private fun parseDateOrNull(raw: String): LocalDate? =
    try {
        LocalDate.parse(raw)
    } catch (_: DateTimeParseException) {
        null
    }
