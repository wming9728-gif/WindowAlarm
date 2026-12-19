package cn.xmeverylucky.pane.format

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ReminderStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class GlobalFormatTest {

    @Test
    fun describeWindow_inEnglish() {
        val fixed = Alarm(mode = AlarmMode.FIXED, windowStart = LocalTime.of(7, 30))
        assertEquals("07:30 Exact", describeWindow(fixed))

        val repeatCross = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 30),
            windowEnd = LocalTime.of(1, 0),
            intervalMinutes = 15,
        )
        assertEquals("23:30–01:00 (+1d) Every 15 min", describeWindow(repeatCross))

        val randomNormal = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(21, 0),
            windowEnd = LocalTime.of(22, 0),
        )
        assertEquals("21:00–22:00 Once randomly", describeWindow(randomNormal))
    }

    @Test
    fun describeHabitReminderMeta_andDays_inEnglish() {
        val habit = Alarm(
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(22, 0),
            windowEnd = LocalTime.of(2, 0),
            intervalMinutes = 30,
            weekdays = Alarm.MON_TO_FRI,
            reminderStyle = ReminderStyle.GENTLE,
        )
        assertEquals("22:00–02:00 (+1d) · Every 30 min · Banner", describeHabitReminderMeta(habit))
        assertEquals("Weekdays", describeDays(habit))
        assertEquals("Every day", describeDays(habit.copy(weekdays = Alarm.EVERYDAY)))
        assertEquals("Weekends", describeDays(habit.copy(weekdays = Alarm.SAT_SUN)))
        assertEquals("On Oct 15", describeDays(habit.copy(weekdays = 0, oneShotDate = LocalDate.of(2026, 10, 15))))
        assertEquals("22:00–02:00 (+1d) · Every 30 min · Off", describeHabitReminderMeta(habit.copy(enabled = false)))
    }

    @Test
    fun formatRemaining_formatsEnglishDurations() {
        val t0 = Instant.parse("2026-10-07T07:00:00Z")
        assertEquals("Ringing soon", formatRemaining(t0, t0))
        assertEquals("in 1m", formatRemaining(t0, t0.plusSeconds(20)))
        assertEquals("in 15m", formatRemaining(t0, t0.plusSeconds(15 * 60)))
        assertEquals("in 2h 15m", formatRemaining(t0, t0.plusSeconds(2 * 3600 + 15 * 60)))
        assertEquals("in 1d 3h", formatRemaining(t0, t0.plusSeconds(27 * 3600)))

        val soon = formatRemainingSummary(t0, t0)
        assertTrue(soon.isSoon)
        val carryHour = formatRemainingSummary(t0, t0.plusSeconds(59 * 60 + 40))
        assertFalse(carryHour.isSoon)
        assertEquals("in 1h 0m", carryHour.text)
    }

    @Test
    fun formatHistoryAxisDay_usesShortWeekdayAndToday() {
        val today = LocalDate.of(2026, 11, 27) // Fri
        assertEquals("Today", formatHistoryAxisDay(today, today))
        assertEquals("Thu", formatHistoryAxisDay(today.minusDays(1), today))
        assertEquals("Sat", formatHistoryAxisDay(today.minusDays(6), today))
    }
}
