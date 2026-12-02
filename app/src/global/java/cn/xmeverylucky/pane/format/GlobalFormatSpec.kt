package cn.xmeverylucky.pane.format

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

internal val ActiveRegionFormatSpec: RegionFormatSpec = GlobalFormatSpec

private object GlobalFormatSpec : RegionFormatSpec {
    override val locale: Locale = Locale.ENGLISH
    override val mdHmPattern: String = "EEE, MMM d HH:mm"
    override val mdEPattern: String = "EEE, MMM d"
    override val exactLabel: String = "Exact"
    override val crossMidnightSuffix: String = " (+1d)"
    override val randomOnceLabel: String = "Once randomly"
    override val habitDisabled: String = "Off"
    override val habitGentleOnly: String = "Banner"
    override val scheduleCnWorkday: String = "Workdays"
    override val scheduleCnHoliday: String = "Rest days"
    override val oneShotOnce: String = "Once"
    override val everyday: String = "Every day"
    override val monToFri: String = "Weekdays"
    override val satSun: String = "Weekends"
    override val remainingSoon: String = "Ringing soon"
    override val todayLabel: String = "Today"
    override val tomorrowLabel: String = "Tomorrow"
    override val yesterdayLabel: String = "Yesterday"
    override val skipToday: String = "Skip today"
    override val skipTomorrow: String = "Skip tomorrow"
    override val upcomingIncludeTag: String = " (Extra)"
    override val upcomingMakeupTag: String = ""
    override val upcomingHolidayTag: String = ""

    private val shortMonthDay = DateTimeFormatter.ofPattern("MMM d", locale)

    override fun repeatInterval(minutes: Int): String = "Every $minutes min"
    override fun oneShotOn(date: LocalDate): String = "On ${date.format(shortMonthDay)}"
    override fun shortWeekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, locale)
    override fun narrowWeekdayLabel(day: DayOfWeek): String = day.getDisplayName(TextStyle.NARROW, locale)
    override fun remainingDays(days: Long, hours: Long): String = "in ${days}d ${hours}h"
    override fun remainingHours(hours: Long, minutes: Long): String = "in ${hours}h ${minutes}m"
    override fun remainingMinutes(minutes: Long): String = "in ${minutes}m"
    override fun monthDayLabel(date: LocalDate): String = date.format(shortMonthDay)
    override fun skipDateLabel(date: LocalDate): String = "Skip ${date.format(shortMonthDay)}"
}
