package cn.xmeverylucky.pane.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 工作日与节假日判断策略接口，按地区风味提供具体实现。
 */
interface WorkdayCalendar {
    val supportedYears: IntRange
    val maxSupportedYear: Int? get() = if (supportedYears.isEmpty()) null else supportedYears.last
    fun isSupportedYear(year: Int): Boolean = supportedYears.isEmpty() || year in supportedYears
    fun isOfficialHoliday(date: LocalDate): Boolean = false
    fun isMakeupWorkday(date: LocalDate): Boolean = false
    fun isWorkday(date: LocalDate): Boolean =
        date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    fun isRestDay(date: LocalDate): Boolean = !isWorkday(date)
}

/**
 * 标准周一至周五工作日与周末休息日实现，用于海外通用版及无调休日历场景。
 */
object StandardWorkdayCalendar : WorkdayCalendar {
    override val supportedYears: IntRange = IntRange.EMPTY
}
