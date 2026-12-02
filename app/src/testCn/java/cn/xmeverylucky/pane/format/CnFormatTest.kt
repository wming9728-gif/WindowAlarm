package cn.xmeverylucky.pane.format

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ReminderStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CnFormatTest {

    @Test
    fun describeWindow_fixedAndNullEnd() {
        val fixed = Alarm(
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(7, 30),
            windowEnd = LocalTime.of(8, 0),
        )
        assertEquals("07:30 准时响", describeWindow(fixed))

        val nullEnd = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(9, 15),
            windowEnd = null,
            intervalMinutes = 10,
        )
        assertEquals("09:15 准时响", describeWindow(nullEnd))
    }

    @Test
    fun describeWindow_repeatAndRandom_normalAndCrossMidnight() {
        val repeatNormal = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 30),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 10,
        )
        assertEquals("07:30–08:00 每 10 分钟", describeWindow(repeatNormal))

        val repeatCrossMidnight = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 30),
            windowEnd = LocalTime.of(1, 0),
            intervalMinutes = 15,
        )
        assertEquals("23:30–01:00（次日） 每 15 分钟", describeWindow(repeatCrossMidnight))

        val randomNormal = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(21, 0),
            windowEnd = LocalTime.of(22, 0),
        )
        assertEquals("21:00–22:00 随机一次", describeWindow(randomNormal))

        val randomCrossMidnight = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(23, 0),
            windowEnd = LocalTime.of(0, 30),
        )
        assertEquals("23:00–00:30（次日） 随机一次", describeWindow(randomCrossMidnight))
    }

    @Test
    fun describeWindowTail_allModesAndCrossMidnight() {
        val fixed = Alarm(
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(7, 30),
            windowEnd = LocalTime.of(8, 0),
        )
        assertEquals("准时响", describeWindowTail(fixed))

        val nullEnd = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(7, 30),
            windowEnd = null,
        )
        assertEquals("准时响", describeWindowTail(nullEnd))

        val repeatNormal = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 30),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 10,
        )
        assertEquals("– 08:00 · 每 10 分钟", describeWindowTail(repeatNormal))

        val repeatCrossMidnight = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 30),
            windowEnd = LocalTime.of(1, 0),
            intervalMinutes = 15,
        )
        assertEquals("– 01:00（次日） · 每 15 分钟", describeWindowTail(repeatCrossMidnight))

        val randomNormal = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(21, 0),
            windowEnd = LocalTime.of(22, 0),
        )
        assertEquals("– 22:00 · 随机一次", describeWindowTail(randomNormal))

        val randomCrossMidnight = Alarm(
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(23, 0),
            windowEnd = LocalTime.of(0, 30),
        )
        assertEquals("– 00:30（次日） · 随机一次", describeWindowTail(randomCrossMidnight))
    }

    @Test
    fun describeHabitReminderMeta_crossMidnightAndTails() {
        val repeatNormal = Alarm(
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(9, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.GENTLE,
        )
        assertEquals("09:00–18:00 · 每 60 分钟 · 仅横幅", describeHabitReminderMeta(repeatNormal))

        val repeatCrossMidnight = repeatNormal.copy(
            windowStart = LocalTime.of(22, 0),
            windowEnd = LocalTime.of(2, 0),
            intervalMinutes = 30,
        )
        assertEquals("22:00–02:00（次日） · 每 30 分钟 · 仅横幅", describeHabitReminderMeta(repeatCrossMidnight))

        val randomCrossMidnight = Alarm(
            enabled = true,
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(23, 15),
            windowEnd = LocalTime.of(1, 45),
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.FULL_ALARM,
        )
        assertEquals("23:15–01:45（次日） · 随机一次 · 每天", describeHabitReminderMeta(randomCrossMidnight))

        val fixedFullAlarm = Alarm(
            enabled = true,
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(8, 0),
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.FULL_ALARM,
        )
        assertEquals("08:00 准时响 · 每天", describeHabitReminderMeta(fixedFullAlarm))

        val disabled = repeatCrossMidnight.copy(enabled = false)
        assertEquals("22:00–02:00（次日） · 每 30 分钟 · 已关闭", describeHabitReminderMeta(disabled))
    }

    @Test
    fun formatHistoryAxisDay_usesShortWeekdayAndToday() {
        val today = LocalDate.of(2026, 11, 27) // Fri
        assertEquals("今天", formatHistoryAxisDay(today, today))
        assertEquals("周四", formatHistoryAxisDay(today.minusDays(1), today))
        assertEquals("周六", formatHistoryAxisDay(today.minusDays(6), today))
    }
}
