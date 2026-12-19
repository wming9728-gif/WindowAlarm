package cn.xmeverylucky.pane.format

import android.icu.text.TimeZoneNames
import android.icu.util.ULocale
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.region.RegionConfig
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

internal interface RegionFormatSpec {
    val locale: Locale
    val mdHmPattern: String
    val mdEPattern: String
    val exactLabel: String
    val crossMidnightSuffix: String
    val randomOnceLabel: String
    val habitDisabled: String
    val habitGentleOnly: String
    val scheduleCnWorkday: String
    val scheduleCnHoliday: String
    val oneShotOnce: String
    val everyday: String
    val monToFri: String
    val satSun: String
    val remainingSoon: String
    val todayLabel: String
    val tomorrowLabel: String
    val yesterdayLabel: String
    val skipToday: String
    val skipTomorrow: String
    val upcomingIncludeTag: String
    val upcomingMakeupTag: String
    val upcomingHolidayTag: String

    fun repeatInterval(minutes: Int): String
    fun oneShotOn(date: LocalDate): String
    fun shortWeekday(day: DayOfWeek): String
    fun narrowWeekdayLabel(day: DayOfWeek): String
    fun remainingDays(days: Long, hours: Long): String
    fun remainingHours(hours: Long, minutes: Long): String
    fun remainingMinutes(minutes: Long): String
    fun monthDayLabel(date: LocalDate): String
    fun skipDateLabel(date: LocalDate): String
}

private val spec: RegionFormatSpec get() = ActiveRegionFormatSpec
private val UI_ULOCALE: ULocale by lazy(LazyThreadSafetyMode.PUBLICATION) { ULocale.forLocale(spec.locale) }
private val TZ_NAMES: TimeZoneNames by lazy(LazyThreadSafetyMode.PUBLICATION) { TimeZoneNames.getInstance(UI_ULOCALE) }
private val PLACE_NAME_CACHE = ConcurrentHashMap<String, String>(16)

private val HM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val MD_HM: DateTimeFormatter by lazy(LazyThreadSafetyMode.PUBLICATION) {
    DateTimeFormatter.ofPattern(spec.mdHmPattern, spec.locale)
}
private val MD_E: DateTimeFormatter by lazy(LazyThreadSafetyMode.PUBLICATION) {
    DateTimeFormatter.ofPattern(spec.mdEPattern, spec.locale)
}

fun LocalTime.hm(): String = format(HM)

fun LocalDate.mdE(): String = format(MD_E)

fun describeWindow(alarm: Alarm, ruleSeparator: String = " "): String {
    val end = alarm.windowEnd
    if (alarm.mode == AlarmMode.FIXED || end == null) {
        return "${alarm.windowStart.hm()} ${spec.exactLabel}"
    }
    return "${alarm.windowStart.hm()}–${end.hm()}${crossMidnight(alarm)}$ruleSeparator${windowRule(alarm)}"
}

/** 首页卡片主时间显示：定点为 HH:mm，时段为 HH:mm–HH:mm（跨日附带次日后缀）。 */
fun describeMainTime(alarm: Alarm): String {
    val end = alarm.windowEnd
    if (alarm.mode == AlarmMode.FIXED || end == null) return alarm.windowStart.hm()
    return "${alarm.windowStart.hm()}–${end.hm()}${crossMidnight(alarm)}"
}

/** 首页顶部与布局编辑页共用的紧凑响铃时间摘要，例如「明天 07:00」。 */
fun formatCompactNextAlarm(at: Instant, now: Instant, appZone: ZoneId): String {
    val local = at.atZone(appZone)
    val today = now.atZone(appZone).toLocalDate()
    val dayLabel = formatRelativeDay(local.toLocalDate(), today)
    return "$dayLabel ${local.toLocalTime().hm()}"
}

fun describeHabitReminderMeta(alarm: Alarm): String {
    val windowPart = describeWindow(alarm, ruleSeparator = " · ")
    val tail = when {
        !alarm.enabled -> spec.habitDisabled
        alarm.reminderStyle == ReminderStyle.GENTLE -> spec.habitGentleOnly
        else -> describeDays(alarm)
    }
    return "$windowPart · $tail"
}

private fun windowRule(alarm: Alarm): String = when (alarm.mode) {
    AlarmMode.FIXED -> spec.exactLabel
    AlarmMode.REPEAT_IN_WINDOW -> spec.repeatInterval(alarm.intervalMinutes)
    AlarmMode.RANDOM_IN_WINDOW -> spec.randomOnceLabel
}

private fun crossMidnight(alarm: Alarm): String {
    val end = alarm.windowEnd ?: return ""
    return if (end.isBefore(alarm.windowStart)) spec.crossMidnightSuffix else ""
}

fun describeDays(alarm: Alarm): String = when {
    alarm.scheduleMode == ScheduleMode.CN_WORKDAY ->
        if (RegionConfig.supportsHolidaySchedule) spec.scheduleCnWorkday else spec.monToFri
    alarm.scheduleMode == ScheduleMode.CN_HOLIDAY ->
        if (RegionConfig.supportsHolidaySchedule) spec.scheduleCnHoliday else spec.satSun
    else -> when {
        !alarm.isRepeating -> alarm.oneShotDate?.let(spec::oneShotOn) ?: spec.oneShotOnce
        alarm.weekdays == Alarm.EVERYDAY -> spec.everyday
        alarm.weekdays == Alarm.MON_TO_FRI -> spec.monToFri
        alarm.weekdays == Alarm.SAT_SUN -> spec.satSun
        else -> DayOfWeek.entries.filter { alarm.repeatsOn(it) }.joinToString(" ") { it.shortWeekday() }
    }
}

fun DayOfWeek.shortWeekday(): String = spec.shortWeekday(this)

fun DayOfWeek.narrowWeekdayLabel(): String = spec.narrowWeekdayLabel(this)

fun zoneLabel(zone: ZoneId, at: Instant = Instant.now()): String {
    val isDst = zone.rules.isDaylightSavings(at)
    val nameType = if (isDst) TimeZoneNames.NameType.LONG_DAYLIGHT else TimeZoneNames.NameType.LONG_STANDARD
    val epochMs = at.toEpochMilli()
    val name = runCatching {
        TZ_NAMES.getDisplayName(zone.id, nameType, epochMs)
            ?: TZ_NAMES.getDisplayName(zone.id, TimeZoneNames.NameType.LONG_GENERIC, epochMs)
    }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: TimeZone.getTimeZone(zone).getDisplayName(isDst, TimeZone.LONG, spec.locale)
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

/** 距离下一次触发的结构化展示结果：用显式布尔字段区分「即将响铃」，杜绝 UI 层通过本地化文案反推业务逻辑。 */
data class RemainingSummary(
    val text: String,
    val isSoon: Boolean,
)

fun formatRemainingSummary(from: Instant, to: Instant): RemainingSummary {
    val totalSeconds = Duration.between(from, to).seconds
    if (totalSeconds <= 0L) {
        return RemainingSummary(text = spec.remainingSoon, isSoon = true)
    }
    // 先按秒向上取整为总分钟再分解天/时/分，避免 59m 01s..59m 59s 进位缺失输出 "60分钟后" / "1小时60分钟后"
    val totalMinutes = (totalSeconds + 59L) / 60L
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes % (24L * 60L)) / 60L
    val minutes = totalMinutes % 60L
    val text = when {
        days > 0L -> spec.remainingDays(days, hours)
        hours > 0L -> spec.remainingHours(hours, minutes)
        minutes > 0L -> spec.remainingMinutes(minutes)
        else -> spec.remainingSoon
    }
    return RemainingSummary(text = text, isSoon = false)
}

fun formatRemaining(from: Instant, to: Instant): String =
    formatRemainingSummary(from, to).text

fun formatZoneOffsetDiff(diffSeconds: Int): String {
    if (diffSeconds == 0) return "±0h"
    val sign = if (diffSeconds > 0) "+" else "−"
    val absMinutes = kotlin.math.abs(diffSeconds) / 60
    val hours = absMinutes / 60
    val minutes = absMinutes % 60
    return if (minutes == 0) "$sign${hours}h" else "$sign${hours}h${minutes}m"
}

fun formatRelativeDay(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, date)) {
    0L -> spec.todayLabel
    1L -> spec.tomorrowLabel
    -1L -> spec.yesterdayLabel
    in 2L..6L -> date.dayOfWeek.shortWeekday()
    else -> spec.monthDayLabel(date)
}

/** 习惯打卡近 7 天柱状图 X 轴紧凑标签：当天显示「今天 / Today」，其余 6 天显示短星期，防止窄列折行错位。 */
fun formatHistoryAxisDay(date: LocalDate, today: LocalDate): String =
    if (date == today) spec.todayLabel else date.dayOfWeek.shortWeekday()

fun formatSkipButtonLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> spec.skipToday
    today.plusDays(1) -> spec.skipTomorrow
    else -> spec.skipDateLabel(date)
}

fun formatShortSkipDate(date: LocalDate, today: LocalDate): String = when (date) {
    today -> spec.todayLabel
    today.plusDays(1) -> spec.tomorrowLabel
    else -> spec.monthDayLabel(date)
}

fun formatShortMonthDay(date: LocalDate): String = spec.monthDayLabel(date)

fun upcomingDateTag(alarm: Alarm, ownDate: LocalDate): String = when {
    ownDate in alarm.includeDates -> spec.upcomingIncludeTag
    alarm.scheduleMode == ScheduleMode.CN_WORKDAY && RegionConfig.workdayCalendar.isMakeupWorkday(ownDate) ->
        spec.upcomingMakeupTag
    alarm.scheduleMode == ScheduleMode.CN_HOLIDAY && RegionConfig.workdayCalendar.isOfficialHoliday(ownDate) ->
        spec.upcomingHolidayTag
    else -> ""
}
