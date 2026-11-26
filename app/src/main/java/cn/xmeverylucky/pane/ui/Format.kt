package cn.xmeverylucky.pane.ui

import android.icu.text.TimeZoneNames
import android.icu.util.ULocale
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import java.util.TimeZone

private val UI_LOCALE: Locale = Locale.forLanguageTag("zh-Hans")
private val UI_ULOCALE: ULocale by lazy(LazyThreadSafetyMode.PUBLICATION) { ULocale.forLocale(UI_LOCALE) }
private val TZ_NAMES: TimeZoneNames by lazy(LazyThreadSafetyMode.PUBLICATION) { TimeZoneNames.getInstance(UI_ULOCALE) }
private val PLACE_NAME_CACHE = java.util.concurrent.ConcurrentHashMap<String, String>(16)

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private val MD_HM = DateTimeFormatter.ofPattern("M月d日 E HH:mm", UI_LOCALE)
private val MD_E = DateTimeFormatter.ofPattern("M月d日 E", UI_LOCALE)

fun LocalTime.hm(): String = format(HM)

fun LocalDate.mdE(): String = format(MD_E)

fun describeWindow(alarm: Alarm, ruleSeparator: String = " "): String {
    val end = alarm.windowEnd
    if (alarm.mode == AlarmMode.FIXED || end == null) {
        return "${alarm.windowStart.hm()} 准时响"
    }
    return "${alarm.windowStart.hm()}–${end.hm()}${crossMidnight(alarm)}$ruleSeparator${windowRule(alarm)}"
}

fun describeWindowTail(alarm: Alarm): String {
    val end = alarm.windowEnd
    if (alarm.mode == AlarmMode.FIXED || end == null) return "准时响"
    return "– ${end.hm()}${crossMidnight(alarm)} · ${windowRule(alarm)}"
}

fun describeHabitReminderMeta(alarm: Alarm): String {
    val windowPart = describeWindow(alarm, ruleSeparator = " · ")
    val tail = when {
        !alarm.enabled -> "已关闭"
        alarm.reminderStyle == ReminderStyle.GENTLE -> "仅横幅"
        else -> describeDays(alarm)
    }
    return "$windowPart · $tail"
}

private fun windowRule(alarm: Alarm): String = when (alarm.mode) {
    AlarmMode.FIXED -> "准时响"
    AlarmMode.REPEAT_IN_WINDOW -> "每 ${alarm.intervalMinutes} 分钟"
    AlarmMode.RANDOM_IN_WINDOW -> "随机一次"
}

private fun crossMidnight(alarm: Alarm): String {
    val end = alarm.windowEnd ?: return ""
    return if (end.isBefore(alarm.windowStart)) "（次日）" else ""
}

fun describeDays(alarm: Alarm): String = when (alarm.scheduleMode) {
    ScheduleMode.CN_WORKDAY -> "法定工作日"
    ScheduleMode.CN_HOLIDAY -> "法定休息日"
    ScheduleMode.WEEKDAYS -> when {
        !alarm.isRepeating -> alarm.oneShotDate?.let { "仅 ${it.monthValue}月${it.dayOfMonth}日" } ?: "仅一次"
        alarm.weekdays == Alarm.EVERYDAY -> "每天"
        alarm.weekdays == Alarm.MON_TO_FRI -> "周一至周五"
        alarm.weekdays == Alarm.SAT_SUN -> "周六、周日"
        else -> DayOfWeek.entries.filter { alarm.repeatsOn(it) }.joinToString(" ") { it.shortCn() }
    }
}

fun DayOfWeek.shortCn(): String = getDisplayName(TextStyle.NARROW, UI_LOCALE).let { "周$it" }

fun zoneLabel(zone: ZoneId, at: Instant = Instant.now()): String {
    val isDst = zone.rules.isDaylightSavings(at)
    val nameType = if (isDst) TimeZoneNames.NameType.LONG_DAYLIGHT else TimeZoneNames.NameType.LONG_STANDARD
    val epochMs = at.toEpochMilli()
    val name = runCatching {
        TZ_NAMES.getDisplayName(zone.id, nameType, epochMs)
            ?: TZ_NAMES.getDisplayName(zone.id, TimeZoneNames.NameType.LONG_GENERIC, epochMs)
    }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: TimeZone.getTimeZone(zone).getDisplayName(isDst, TimeZone.LONG, UI_LOCALE)
    return "$name · ${utcOffset(zone, at)}"
}

fun placeName(zone: ZoneId): String =
    PLACE_NAME_CACHE.getOrPut(zone.id) {
        runCatching { TZ_NAMES.getExemplarLocationName(zone.id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: zone.id.substringAfterLast('/').replace('_', ' ')
    }

fun clearFormatCaches() {
    PLACE_NAME_CACHE.clear()
}

fun utcOffset(zone: ZoneId, at: Instant = Instant.now()): String {
    val offset = zone.rules.getOffset(at)
    return if (offset.totalSeconds == 0) "UTC" else "UTC${offset.id}"
}

fun shortUtcOffset(zone: ZoneId, at: Instant = Instant.now()): String = utcOffset(zone, at).removeSuffix(":00")

fun formatInstant(instant: Instant, zone: ZoneId): String = instant.atZone(zone).format(MD_HM)

fun formatRemaining(from: Instant, to: Instant): String {
    val d = Duration.between(from, to)
    val days = d.toDays()
    val hours = d.toHours() % 24
    val minutes = (d.toMinutes() % 60).let { if (d.seconds % 60 > 0) it + 1 else it }
    return when {
        days > 0 -> "${days}天${hours}小时后"
        hours > 0 -> "${hours}小时${minutes}分钟后"
        minutes > 0 -> "${minutes}分钟后"
        else -> "即将响铃"
    }
}
