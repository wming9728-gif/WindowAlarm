package cn.xmeverylucky.pane.domain

import java.time.DayOfWeek
import java.time.LocalDate

object ChinaHolidayCalendar : WorkdayCalendar {

    val SUPPORTED_YEARS: IntRange = 2025..2027

    override val supportedYears: IntRange get() = SUPPORTED_YEARS

    enum class DayKind {
        WORKDAY,
        WEEKEND,
        HOLIDAY,
        MAKEUP_WORKDAY,
    }

    private val HOLIDAYS: Set<LocalDate> = buildSet {
        // 2025 年（国办发明电〔2024〕12号）
        add(LocalDate.of(2025, 1, 1))
        addRange(this, LocalDate.of(2025, 1, 28), LocalDate.of(2025, 2, 4))
        addRange(this, LocalDate.of(2025, 4, 4), LocalDate.of(2025, 4, 6))
        addRange(this, LocalDate.of(2025, 5, 1), LocalDate.of(2025, 5, 5))
        addRange(this, LocalDate.of(2025, 5, 31), LocalDate.of(2025, 6, 2))
        addRange(this, LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 8))

        // 2026 年（国办发明电〔2025〕7号）
        addRange(this, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 3))
        addRange(this, LocalDate.of(2026, 2, 15), LocalDate.of(2026, 2, 23))
        addRange(this, LocalDate.of(2026, 4, 4), LocalDate.of(2026, 4, 6))
        addRange(this, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 5))
        addRange(this, LocalDate.of(2026, 6, 19), LocalDate.of(2026, 6, 21))
        addRange(this, LocalDate.of(2026, 9, 25), LocalDate.of(2026, 9, 27))
        addRange(this, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 7))

        // 2027 年（国办发明电〔2026〕10号）
        addRange(this, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 3))
        addRange(this, LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 13))
        addRange(this, LocalDate.of(2027, 4, 3), LocalDate.of(2027, 4, 5))
        addRange(this, LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 5))
        add(LocalDate.of(2027, 6, 9))
        add(LocalDate.of(2027, 9, 15))
        addRange(this, LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 7))
    }

    private val MAKEUP_WORKDAYS: Set<LocalDate> = setOf(
        // 2025 年调休补班
        LocalDate.of(2025, 1, 26),
        LocalDate.of(2025, 2, 8),
        LocalDate.of(2025, 4, 27),
        LocalDate.of(2025, 9, 28),
        LocalDate.of(2025, 10, 11),

        // 2026 年调休补班
        LocalDate.of(2026, 1, 4),
        LocalDate.of(2026, 2, 14),
        LocalDate.of(2026, 2, 28),
        LocalDate.of(2026, 5, 9),
        LocalDate.of(2026, 9, 20),
        LocalDate.of(2026, 10, 10),

        // 2027 年调休补班
        LocalDate.of(2027, 1, 31),
        LocalDate.of(2027, 2, 14),
        LocalDate.of(2027, 5, 8),
        LocalDate.of(2027, 9, 26),
        LocalDate.of(2027, 10, 9),
    )

    fun isSupportedYear(year: Int): Boolean = year in SUPPORTED_YEARS

    override fun isOfficialHoliday(date: LocalDate): Boolean = date in HOLIDAYS

    override fun isMakeupWorkday(date: LocalDate): Boolean = date in MAKEUP_WORKDAYS

    override fun isWorkday(date: LocalDate): Boolean = when {
        date in HOLIDAYS -> false
        date in MAKEUP_WORKDAYS -> true
        else -> date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    override fun isRestDay(date: LocalDate): Boolean = !isWorkday(date)

    fun dayKind(date: LocalDate): DayKind = when {
        date in HOLIDAYS -> DayKind.HOLIDAY
        date in MAKEUP_WORKDAYS -> DayKind.MAKEUP_WORKDAY
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY -> DayKind.WEEKEND
        else -> DayKind.WORKDAY
    }

    internal fun officialHolidaysIn(year: Int): Set<LocalDate> =
        HOLIDAYS.filterTo(LinkedHashSet()) { it.year == year }

    internal fun makeupWorkdaysIn(year: Int): Set<LocalDate> =
        MAKEUP_WORKDAYS.filterTo(LinkedHashSet()) { it.year == year }

    private fun addRange(target: MutableSet<LocalDate>, start: LocalDate, endInclusive: LocalDate) {
        var current = start
        while (!current.isAfter(endInclusive)) {
            target.add(current)
            current = current.plusDays(1)
        }
    }
}
