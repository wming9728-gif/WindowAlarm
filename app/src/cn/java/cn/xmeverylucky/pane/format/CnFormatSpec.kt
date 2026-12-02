package cn.xmeverylucky.pane.format

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

internal val ActiveRegionFormatSpec: RegionFormatSpec = CnFormatSpec

private object CnFormatSpec : RegionFormatSpec {
    override val locale: Locale = Locale.forLanguageTag("zh-Hans")
    override val mdHmPattern: String = "M月d日 E HH:mm"
    override val mdEPattern: String = "M月d日 E"
    override val exactLabel: String = "准时响"
    override val crossMidnightSuffix: String = "（次日）"
    override val randomOnceLabel: String = "随机一次"
    override val habitDisabled: String = "已关闭"
    override val habitGentleOnly: String = "仅横幅"
    override val scheduleCnWorkday: String = "法定工作日"
    override val scheduleCnHoliday: String = "法定休息日"
    override val oneShotOnce: String = "仅一次"
    override val everyday: String = "每天"
    override val monToFri: String = "周一至周五"
    override val satSun: String = "周六、周日"
    override val remainingSoon: String = "即将响铃"
    override val todayLabel: String = "今天"
    override val tomorrowLabel: String = "明天"
    override val yesterdayLabel: String = "昨天"
    override val skipToday: String = "跳过今天"
    override val skipTomorrow: String = "跳过明天"
    override val upcomingIncludeTag: String = "(额外)"
    override val upcomingMakeupTag: String = "(补班)"
    override val upcomingHolidayTag: String = "(假日)"

    override fun repeatInterval(minutes: Int): String = "每 $minutes 分钟"
    override fun oneShotOn(date: LocalDate): String = "仅 ${date.monthValue}月${date.dayOfMonth}日"
    override fun shortWeekday(day: DayOfWeek): String =
        day.getDisplayName(TextStyle.NARROW, locale).let { "周$it" }
    override fun narrowWeekdayLabel(day: DayOfWeek): String =
        day.getDisplayName(TextStyle.NARROW, locale)
    override fun remainingDays(days: Long, hours: Long): String = "${days}天${hours}小时后"
    override fun remainingHours(hours: Long, minutes: Long): String = "${hours}小时${minutes}分钟后"
    override fun remainingMinutes(minutes: Long): String = "${minutes}分钟后"
    override fun monthDayLabel(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"
    override fun skipDateLabel(date: LocalDate): String = "跳过 ${date.monthValue}月${date.dayOfMonth}日"
}
