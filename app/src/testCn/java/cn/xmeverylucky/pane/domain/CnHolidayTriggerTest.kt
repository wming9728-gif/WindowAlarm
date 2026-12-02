package cn.xmeverylucky.pane.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CnHolidayTriggerTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int): Instant =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min), zone).toInstant()

    private fun Instant.local(zone: ZoneId): LocalDateTime = atZone(zone).toLocalDateTime()

    private val now = at(shanghai, 2026, 10, 7, 6, 0)

    @Test
    fun cnWorkday_skipsNationalDayAndFiresOnMakeupSaturday() {
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 30),
            scheduleMode = ScheduleMode.CN_WORKDAY,
        )
        // 2026-10-01 至 10-07 为国庆假期，10-08/09（周四/周五）上班，10-10（周六）补班
        val oct1 = at(shanghai, 2026, 10, 1, 6, 0)
        val times = NextTriggerCalculator.upcoming(alarm, oct1, shanghai, 4).map { it.local(shanghai).toLocalDate() }
        assertEquals(
            listOf(
                LocalDate.of(2026, 10, 8),
                LocalDate.of(2026, 10, 9),
                LocalDate.of(2026, 10, 10),
                LocalDate.of(2026, 10, 12),
            ),
            times,
        )
    }

    @Test
    fun cnHoliday_firesOnOfficialHolidayAndSkipsMakeupWeekend() {
        val alarm = Alarm(
            windowStart = LocalTime.of(9, 0),
            scheduleMode = ScheduleMode.CN_HOLIDAY,
        )
        // 2026-10-07（国庆假期最后一天）响；10-08/09 工作日不响；10-10（周六补班）跳过；10-11（周日）响
        val oct7 = at(shanghai, 2026, 10, 7, 6, 0)
        val times = NextTriggerCalculator.upcoming(alarm, oct7, shanghai, 3).map { it.local(shanghai).toLocalDate() }
        assertEquals(
            listOf(
                LocalDate.of(2026, 10, 7),
                LocalDate.of(2026, 10, 11),
                LocalDate.of(2026, 10, 17),
            ),
            times,
        )
    }

    @Test
    fun cnWorkday_unsupportedYearFallsBackToWeekdays() {
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 0),
            scheduleMode = ScheduleMode.CN_WORKDAY,
        )
        val dec31 = at(shanghai, 2027, 12, 31, 8, 0)
        // 2028-01-01 为周六、01-02 为周日，降级推算应跳至 2028-01-03（周一）
        assertEquals(
            LocalDateTime.of(2028, 1, 3, 7, 0),
            NextTriggerCalculator.next(alarm, dec31, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun cnWorkday_skipDatesOverridesMakeupWorkday() {
        val makeupSat = LocalDate.of(2026, 10, 10)
        val alarm = Alarm(
            windowStart = LocalTime.of(8, 0),
            scheduleMode = ScheduleMode.CN_WORKDAY,
            skipDates = setOf(makeupSat),
        )
        val friNight = at(shanghai, 2026, 10, 9, 20, 0)
        assertEquals(
            LocalDateTime.of(2026, 10, 12, 8, 0),
            NextTriggerCalculator.next(alarm, friNight, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun cnWorkday_crossMidnightWindowOnHolidayBoundary() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 50),
            windowEnd = LocalTime.of(0, 10),
            intervalMinutes = 10,
            scheduleMode = ScheduleMode.CN_WORKDAY,
        )
        // 2026-09-30 为周三（工作日），10-01 为国庆放假首日；09-30 启动的跨午夜窗口应完成至 10-01 00:10
        val sep30Night = at(shanghai, 2026, 9, 30, 23, 0)
        val times = NextTriggerCalculator.upcoming(alarm, sep30Night, shanghai, 4).map { it.local(shanghai) }
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 9, 30, 23, 50),
                LocalDateTime.of(2026, 10, 1, 0, 0),
                LocalDateTime.of(2026, 10, 1, 0, 10),
                LocalDateTime.of(2026, 10, 8, 23, 50),
            ),
            times,
        )
    }

    @Test
    fun resolveForSave_keepsCnWorkdayAsRepeating() {
        val alarm = Alarm(
            windowStart = LocalTime.of(5, 0),
            scheduleMode = ScheduleMode.CN_WORKDAY,
            oneShotDate = LocalDate.of(2026, 10, 7),
            oneShotDateExplicit = true,
        )
        val resolved = NextTriggerCalculator.resolveForSave(alarm, now, shanghai)
        assertTrue(resolved.isRepeating)
        assertEquals(ScheduleMode.CN_WORKDAY, resolved.scheduleMode)
        assertEquals(LocalDate.of(2026, 10, 7), resolved.oneShotDate)
    }
}
