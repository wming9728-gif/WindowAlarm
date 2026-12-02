package cn.xmeverylucky.pane.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ChinaHolidayCalendarTest {

    @Test
    fun calendarIntegrity_noOverlapAndAllMakeupsAreWeekends() {
        assertEquals(28, ChinaHolidayCalendar.officialHolidaysIn(2025).size)
        assertEquals(33, ChinaHolidayCalendar.officialHolidaysIn(2026).size)
        assertEquals(29, ChinaHolidayCalendar.officialHolidaysIn(2027).size)

        assertEquals(5, ChinaHolidayCalendar.makeupWorkdaysIn(2025).size)
        assertEquals(6, ChinaHolidayCalendar.makeupWorkdaysIn(2026).size)
        assertEquals(5, ChinaHolidayCalendar.makeupWorkdaysIn(2027).size)

        for (year in ChinaHolidayCalendar.SUPPORTED_YEARS) {
            val holidays = ChinaHolidayCalendar.officialHolidaysIn(year)
            val makeups = ChinaHolidayCalendar.makeupWorkdaysIn(year)
            assertTrue("放假日与补班日不应重叠 ($year)", holidays.intersect(makeups).isEmpty())
            makeups.forEach { d ->
                assertTrue(
                    "补班日应落在周末: $d",
                    d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY,
                )
            }
        }
    }

    @Test
    fun officialHolidaysAndMakeups_2025_2027() {
        // 2025 年春节调休与清明
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2025, 1, 28)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2025, 1, 26)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2025, 2, 8)))
        assertEquals(ChinaHolidayCalendar.DayKind.HOLIDAY, ChinaHolidayCalendar.dayKind(LocalDate.of(2025, 10, 8)))
        assertEquals(ChinaHolidayCalendar.DayKind.MAKEUP_WORKDAY, ChinaHolidayCalendar.dayKind(LocalDate.of(2025, 10, 11)))

        // 2026 年元旦、春节、国庆
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 1, 1)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 1, 4)))
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 2, 16)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 2, 14)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 2, 28)))
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 10, 1)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 9, 20)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2026, 10, 10)))

        // 2027 年春节、端午、中秋、国庆
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 1, 31)))
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 2, 5)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 2, 14)))
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 6, 9)))
        assertFalse(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 9, 15)))
        assertTrue(ChinaHolidayCalendar.isWorkday(LocalDate.of(2027, 10, 9)))
    }

    @Test
    fun unsupportedYear_fallsBackToMonToFri() {
        assertTrue(ChinaHolidayCalendar.isSupportedYear(2026))
        assertFalse(ChinaHolidayCalendar.isSupportedYear(2028))

        // 2028-01-03 是周一，2028-01-08 是周六
        val monday = LocalDate.of(2028, 1, 3)
        val saturday = LocalDate.of(2028, 1, 8)
        assertTrue(ChinaHolidayCalendar.isWorkday(monday))
        assertFalse(ChinaHolidayCalendar.isRestDay(monday))
        assertFalse(ChinaHolidayCalendar.isWorkday(saturday))
        assertTrue(ChinaHolidayCalendar.isRestDay(saturday))
        assertEquals(ChinaHolidayCalendar.DayKind.WORKDAY, ChinaHolidayCalendar.dayKind(monday))
        assertEquals(ChinaHolidayCalendar.DayKind.WEEKEND, ChinaHolidayCalendar.dayKind(saturday))
    }
}
