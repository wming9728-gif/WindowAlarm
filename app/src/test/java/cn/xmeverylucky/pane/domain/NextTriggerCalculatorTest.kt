package cn.xmeverylucky.pane.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class NextTriggerCalculatorTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val newYork = ZoneId.of("America/New_York")

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int): Instant =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min), zone).toInstant()

    private fun Instant.local(zone: ZoneId): LocalDateTime = atZone(zone).toLocalDateTime()

    // 2026-10-07 是周三
    private val now = at(shanghai, 2026, 10, 7, 6, 0)

    @Test
    fun fixed_everyday_firesTodayWhenStillAhead() {
        val alarm = Alarm(windowStart = LocalTime.of(7, 0), weekdays = Alarm.EVERYDAY)
        val next = NextTriggerCalculator.next(alarm, now, shanghai)!!
        assertEquals(LocalDateTime.of(2026, 10, 7, 7, 0), next.local(shanghai))
    }

    @Test
    fun fixed_workdays_skipsWeekend() {
        val alarm = Alarm(windowStart = LocalTime.of(7, 0), weekdays = Alarm.MON_TO_FRI)
        val friNight = at(shanghai, 2026, 10, 9, 20, 0)
        val next = NextTriggerCalculator.next(alarm, friNight, shanghai)!!
        assertEquals(DayOfWeek.MONDAY, next.local(shanghai).dayOfWeek)
        assertEquals(LocalDateTime.of(2026, 10, 12, 7, 0), next.local(shanghai))
    }

    @Test
    fun repeat_inWindow_listsEveryInterval() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 0),
            windowEnd = LocalTime.of(7, 30),
            intervalMinutes = 10,
            weekdays = Alarm.EVERYDAY,
        )
        val times = NextTriggerCalculator.upcoming(alarm, now, shanghai, 5).map { it.local(shanghai) }
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 10, 7, 7, 0),
                LocalDateTime.of(2026, 10, 7, 7, 10),
                LocalDateTime.of(2026, 10, 7, 7, 20),
                LocalDateTime.of(2026, 10, 7, 7, 30),
                LocalDateTime.of(2026, 10, 8, 7, 0),
            ),
            times,
        )
    }

    @Test
    fun repeat_crossingMidnight_continuesNextDay() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 50),
            windowEnd = LocalTime.of(0, 10),
            intervalMinutes = 10,
            weekdays = Alarm.dayBit(DayOfWeek.WEDNESDAY),
        )
        val times = NextTriggerCalculator.upcoming(alarm, now, shanghai, 3).map { it.local(shanghai) }
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 10, 7, 23, 50),
                LocalDateTime.of(2026, 10, 8, 0, 0),
                LocalDateTime.of(2026, 10, 8, 0, 10),
            ),
            times,
        )
        // 周四 00:05 时窗口仍在进行（从周三开始），下一次应是 00:10
        val midWindow = at(shanghai, 2026, 10, 8, 0, 5)
        assertEquals(
            LocalDateTime.of(2026, 10, 8, 0, 10),
            NextTriggerCalculator.next(alarm, midWindow, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun repeat_endEqualsStart_isSinglePointNotWholeDay() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 0),
            windowEnd = LocalTime.of(7, 0),
            intervalMinutes = 1,
            weekdays = Alarm.EVERYDAY,
        )
        val times = NextTriggerCalculator.upcoming(alarm, now, shanghai, 2).map { it.local(shanghai) }
        assertEquals(
            listOf(LocalDateTime.of(2026, 10, 7, 7, 0), LocalDateTime.of(2026, 10, 8, 7, 0)),
            times,
        )
    }

    @Test
    fun random_isStableAndInsideWindow() {
        val alarm = Alarm(
            id = 42,
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(6, 40),
            windowEnd = LocalTime.of(7, 0),
            weekdays = Alarm.EVERYDAY,
        )
        val first = NextTriggerCalculator.upcoming(alarm, now, shanghai, 30)
        val again = NextTriggerCalculator.upcoming(alarm, now, shanghai, 30)
        assertEquals(first, again)
        first.map { it.local(shanghai).toLocalTime() }.forEach {
            assertTrue("$it 不在窗口内", !it.isBefore(LocalTime.of(6, 40)) && !it.isAfter(LocalTime.of(7, 0)))
        }
        assertTrue("30 天应出现不同时刻", first.map { it.local(shanghai).toLocalTime() }.toSet().size > 1)
    }

    @Test
    fun skipDates_areSkipped() {
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 0),
            weekdays = Alarm.EVERYDAY,
            skipDates = setOf(LocalDate.of(2026, 10, 7), LocalDate.of(2026, 10, 8)),
        )
        assertEquals(
            LocalDateTime.of(2026, 10, 9, 7, 0),
            NextTriggerCalculator.next(alarm, now, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun oneShot_firesOnceThenNull() {
        val alarm = Alarm(windowStart = LocalTime.of(7, 0), oneShotDate = LocalDate.of(2026, 10, 7))
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 7, 0),
            NextTriggerCalculator.next(alarm, now, shanghai)!!.local(shanghai),
        )
        assertNull(NextTriggerCalculator.next(alarm, at(shanghai, 2026, 10, 7, 7, 1), shanghai))
    }

    @Test
    fun firstOneShotDate_picksTomorrowWhenTodayPassed() {
        val alarm = Alarm(windowStart = LocalTime.of(5, 0))
        assertEquals(LocalDate.of(2026, 10, 8), NextTriggerCalculator.firstOneShotDate(alarm, now, shanghai))
        val later = alarm.copy(windowStart = LocalTime.of(8, 0))
        assertEquals(LocalDate.of(2026, 10, 7), NextTriggerCalculator.firstOneShotDate(later, now, shanghai))
    }

    @Test
    fun fixedZone_isIndependentOfDeviceZone() {
        // 固定东京 08:00 = 上海 07:00；设备换到纽约，绝对时刻不变
        val alarm = Alarm(windowStart = LocalTime.of(8, 0), weekdays = Alarm.EVERYDAY, zoneId = "Asia/Tokyo")
        val fromShanghai = NextTriggerCalculator.next(alarm, now, shanghai)!!
        val fromNewYork = NextTriggerCalculator.next(alarm, now, newYork)!!
        assertEquals(fromShanghai, fromNewYork)
        assertEquals(LocalDateTime.of(2026, 10, 7, 7, 0), fromShanghai.local(shanghai))
        assertEquals(LocalDateTime.of(2026, 10, 7, 8, 0), fromShanghai.local(tokyo))
    }

    @Test
    fun followDevice_usesLocalWallClock() {
        val alarm = Alarm(windowStart = LocalTime.of(7, 0), weekdays = Alarm.EVERYDAY)
        val nyNow = at(newYork, 2026, 10, 7, 6, 0)
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 7, 0),
            NextTriggerCalculator.next(alarm, nyNow, newYork)!!.local(newYork),
        )
    }

    @Test
    fun dst_gap_shiftsForward() {
        // 2026-03-08 纽约 02:00→03:00，02:30 不存在，应顺延到 03:30
        val alarm = Alarm(windowStart = LocalTime.of(2, 30), weekdays = Alarm.EVERYDAY)
        val before = at(newYork, 2026, 3, 8, 0, 0)
        assertEquals(
            LocalDateTime.of(2026, 3, 8, 3, 30),
            NextTriggerCalculator.next(alarm, before, newYork)!!.local(newYork),
        )
    }

    @Test
    fun dst_overlap_firesOnceAtEarlierOffset() {
        // 2026-11-01 纽约 01:30 出现两次，只响较早那次
        val alarm = Alarm(windowStart = LocalTime.of(1, 30), weekdays = Alarm.EVERYDAY)
        val before = at(newYork, 2026, 11, 1, 0, 0)
        val times = NextTriggerCalculator.upcoming(alarm, before, newYork, 2)
        assertEquals(-4, times[0].atZone(newYork).offset.totalSeconds / 3600)
        assertEquals(LocalDate.of(2026, 11, 2), times[1].local(newYork).toLocalDate())
    }

    @Test
    fun dismissedUntil_skipsRestOfWindow() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 0),
            windowEnd = LocalTime.of(7, 30),
            intervalMinutes = 10,
            weekdays = Alarm.EVERYDAY,
        )
        val firedAt = at(shanghai, 2026, 10, 7, 7, 10)
        val end = NextTriggerCalculator.currentWindowEnd(alarm, firedAt, shanghai)!!
        assertEquals(LocalDateTime.of(2026, 10, 7, 7, 30), end.local(shanghai))
        val dismissed = alarm.copy(dismissedUntil = end.toEpochMilli())
        assertEquals(
            LocalDateTime.of(2026, 10, 8, 7, 0),
            NextTriggerCalculator.next(dismissed, firedAt, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun snooze_takesPrecedenceWhenEarlier() {
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 0),
            weekdays = Alarm.EVERYDAY,
            snoozeAt = at(shanghai, 2026, 10, 7, 6, 30).toEpochMilli(),
        )
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 6, 30),
            NextTriggerCalculator.nextIncludingSnooze(alarm, now, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun nextOccurrenceDate_handlesCrossMidnightAndSkip() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 50),
            windowEnd = LocalTime.of(0, 10),
            intervalMinutes = 10,
            weekdays = Alarm.EVERYDAY,
        )
        val midWindow = at(shanghai, 2026, 10, 8, 0, 5)
        val occDate = NextTriggerCalculator.nextOccurrenceDate(alarm, midWindow, shanghai)
        assertEquals(LocalDate.of(2026, 10, 7), occDate)

        val skipped = alarm.copy(skipDates = setOf(occDate!!))
        assertEquals(
            LocalDateTime.of(2026, 10, 8, 23, 50),
            NextTriggerCalculator.next(skipped, midWindow, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun resolveForSave_autoOneShot_recomputesTodayWhenTimeMovedLater() {
        val autoTomorrow = Alarm(
            windowStart = LocalTime.of(5, 0),
            oneShotDate = LocalDate.of(2026, 10, 8),
            oneShotDateExplicit = false,
        )
        val edited = autoTomorrow.copy(windowStart = LocalTime.of(6, 30))
        val resolved = NextTriggerCalculator.resolveForSave(edited, now, shanghai)
        assertEquals(LocalDate.of(2026, 10, 7), resolved.oneShotDate)
        assertFalse(resolved.oneShotDateExplicit)
    }

    @Test
    fun resolveForSave_explicitOneShot_keepsFutureDateWhenTimeEdited() {
        val explicitFuture = Alarm(
            windowStart = LocalTime.of(7, 0),
            oneShotDate = LocalDate.of(2026, 10, 20),
            oneShotDateExplicit = true,
        )
        val edited = explicitFuture.copy(windowStart = LocalTime.of(6, 30))
        val resolved = NextTriggerCalculator.resolveForSave(edited, now, shanghai)
        assertEquals(LocalDate.of(2026, 10, 20), resolved.oneShotDate)
        assertTrue(resolved.oneShotDateExplicit)
    }

    @Test
    fun resolveForSave_explicitOneShot_resetsWhenExpired() {
        val expiredExplicit = Alarm(
            windowStart = LocalTime.of(5, 0),
            oneShotDate = LocalDate.of(2026, 10, 7),
            oneShotDateExplicit = true,
        )
        val resolved = NextTriggerCalculator.resolveForSave(expiredExplicit, now, shanghai)
        assertEquals(LocalDate.of(2026, 10, 8), resolved.oneShotDate)
        assertFalse(resolved.oneShotDateExplicit)
    }

    @Test
    fun repeat_denseAllDayWindow_fastSkipMatchesExpected() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(0, 0),
            windowEnd = LocalTime.of(23, 59),
            intervalMinutes = 1,
            weekdays = Alarm.EVERYDAY,
        )
        val lateEvening = at(shanghai, 2026, 10, 7, 23, 57)
        val times = NextTriggerCalculator.upcoming(alarm, lateEvening, shanghai, 4).map { it.local(shanghai) }
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 10, 7, 23, 58),
                LocalDateTime.of(2026, 10, 7, 23, 59),
                LocalDateTime.of(2026, 10, 8, 0, 0),
                LocalDateTime.of(2026, 10, 8, 0, 1),
            ),
            times,
        )
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 23, 59),
            NextTriggerCalculator.currentWindowEnd(alarm, lateEvening, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun includeDates_triggersExtraDayAndSkipDatesStillWins() {
        val saturday = LocalDate.of(2026, 10, 17)
        val sunday = LocalDate.of(2026, 10, 18)
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 30),
            scheduleMode = ScheduleMode.WEEKDAYS,
            weekdays = Alarm.MON_TO_FRI,
            includeDates = setOf(saturday, sunday),
            skipDates = setOf(saturday),
        )
        val friNight = at(shanghai, 2026, 10, 16, 20, 0)
        val dates = NextTriggerCalculator.upcoming(alarm, friNight, shanghai, 2).map { it.local(shanghai).toLocalDate() }
        assertEquals(listOf(sunday, LocalDate.of(2026, 10, 19)), dates)
    }

    @Test
    fun oneShot_ignoresIncludeDates() {
        val alarm = Alarm(
            windowStart = LocalTime.of(7, 0),
            scheduleMode = ScheduleMode.WEEKDAYS,
            weekdays = 0,
            oneShotDate = LocalDate.of(2026, 10, 8),
            includeDates = setOf(LocalDate.of(2026, 10, 7)),
        )
        assertFalse(alarm.isRepeating)
        assertEquals(
            LocalDateTime.of(2026, 10, 8, 7, 0),
            NextTriggerCalculator.next(alarm, now, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun repeat_inWindow_alignsToClockGrid_0710to0800Every15m() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 10),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 15,
            weekdays = Alarm.EVERYDAY,
        )
        assertTrue(NextTriggerCalculator.hasValidWindowPoints(alarm))
        val times = NextTriggerCalculator.upcoming(alarm, now, shanghai, 5).map { it.local(shanghai) }
        // 按当天 00:00 整点刻度对齐：07:15、07:30、07:45、08:00（不含 07:10 与 07:40）
        assertEquals(
            listOf(
                LocalDateTime.of(2026, 10, 7, 7, 15),
                LocalDateTime.of(2026, 10, 7, 7, 30),
                LocalDateTime.of(2026, 10, 7, 7, 45),
                LocalDateTime.of(2026, 10, 7, 8, 0),
                LocalDateTime.of(2026, 10, 8, 7, 15),
            ),
            times,
        )
    }

    @Test
    fun repeat_narrowWindowWithoutGridPoint_isInvalidAndEmpty() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 10),
            windowEnd = LocalTime.of(7, 20),
            intervalMinutes = 30,
            weekdays = Alarm.EVERYDAY,
        )
        assertFalse(NextTriggerCalculator.hasValidWindowPoints(alarm))
        assertTrue(NextTriggerCalculator.upcoming(alarm, now, shanghai, 3).isEmpty())
    }

    @Test
    fun snooze_truncatesSecondsToExactMinute_andClampsAtWindowEnd() {
        val alarm = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 10),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 15,
            snoozeMinutes = 5,
            weekdays = Alarm.EVERYDAY,
        )
        // 07:15:38 点贪睡 5 分钟 -> 整分对齐为 07:20:00
        val at071538 = ZonedDateTime.of(LocalDateTime.of(2026, 10, 7, 7, 15, 38), shanghai).toInstant()
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 7, 20, 0),
            NextTriggerCalculator.computeSnoozeTarget(alarm, at071538, shanghai)!!.local(shanghai),
        )

        // 07:57:20 点贪睡 5 分钟 -> 封顶在 windowEnd 08:00:00
        val at075720 = ZonedDateTime.of(LocalDateTime.of(2026, 10, 7, 7, 57, 20), shanghai).toInstant()
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 8, 0, 0),
            NextTriggerCalculator.computeSnoozeTarget(alarm, at075720, shanghai)!!.local(shanghai),
        )

        // 08:00:00（已达上限）严禁贪睡
        val at0800 = at(shanghai, 2026, 10, 7, 8, 0)
        assertNull(NextTriggerCalculator.computeSnoozeTarget(alarm, at0800, shanghai))

        // 贪睡时长超过下一个整刻点时（20 分钟）不得越过 07:30 产生非整刻 07:35
        val longSnooze = alarm.copy(snoozeMinutes = 20)
        assertEquals(
            LocalDateTime.of(2026, 10, 7, 7, 30, 0),
            NextTriggerCalculator.computeSnoozeTarget(longSnooze, at071538, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun evaluateRingBehavior_finalSafeguardAndHabitExemption() {
        val wakeUp = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 10),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 15,
            snoozeMinutes = 5,
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.FULL_ALARM,
            habitType = HabitType.NONE,
        )
        // 07:45 后面仍有 08:00，非末次兜底且允许贪睡
        val at0745 = NextTriggerCalculator.evaluateRingBehavior(wakeUp, false, at(shanghai, 2026, 10, 7, 7, 45), shanghai)
        assertTrue(at0745.canSnooze)
        assertFalse(at0745.isFinalWindowSafeguard)

        // 08:00 为本时段最后一次响铃，禁用贪睡并开启强制滑动兜底
        val at0800 = NextTriggerCalculator.evaluateRingBehavior(wakeUp, false, at(shanghai, 2026, 10, 7, 8, 0), shanghai)
        assertFalse(at0800.canSnooze)
        assertTrue(at0800.isFinalWindowSafeguard)

        // 习惯打卡闹钟即使在末次 18:00 且全屏响铃，也严格豁免强制滑动兜底
        val habitFull = wakeUp.copy(
            windowStart = LocalTime.of(9, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            habitType = HabitType.WATER,
            reminderStyle = ReminderStyle.FULL_ALARM,
        )
        val habitAt1800 = NextTriggerCalculator.evaluateRingBehavior(habitFull, false, at(shanghai, 2026, 10, 7, 18, 0), shanghai)
        assertFalse(habitAt1800.canSnooze)
        assertFalse(habitAt1800.isFinalWindowSafeguard)

        // 轻提醒模式同样豁免强制滑动兜底
        val gentle = wakeUp.copy(reminderStyle = ReminderStyle.GENTLE)
        val gentleAt0800 = NextTriggerCalculator.evaluateRingBehavior(gentle, false, at(shanghai, 2026, 10, 7, 8, 0), shanghai)
        assertFalse(gentleAt0800.isFinalWindowSafeguard)
    }

    @Test
    fun evaluateRingBehavior_remainingWindowOccurrencesDecoupledFromCanSnooze() {
        val denseWindow = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 0),
            windowEnd = LocalTime.of(7, 30),
            intervalMinutes = 1,
            snoozeMinutes = 5,
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.FULL_ALARM,
            habitType = HabitType.NONE,
        )
        // 07:29:35 触发：距 07:30 不足 30 秒故 canSnooze = false，但 07:30 仍有末次刻度，因此必须允许「结束本轮」
        val at072935 = ZonedDateTime.of(LocalDateTime.of(2026, 10, 7, 7, 29, 35), shanghai).toInstant()
        val behavior = NextTriggerCalculator.evaluateRingBehavior(denseWindow, false, at072935, shanghai)
        assertFalse(behavior.canSnooze)
        assertFalse(behavior.isFinalWindowSafeguard)
        assertTrue(behavior.hasRemainingWindowOccurrences)
    }

    @Test
    fun activeWindow_coversLongCrossMidnightGraceAndMidnightLead() {
        // 周五 23:55 至周六 23:54 超长跨日时段，在周日 00:01（第三日凌晨缓冲期）仍应命中周五窗口
        val longCross = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(23, 55),
            windowEnd = LocalTime.of(23, 54),
            intervalMinutes = 60,
            weekdays = Alarm.dayBit(DayOfWeek.FRIDAY),
        )
        // 2026-10-09 为周五，2026-10-11 00:01 为周日凌晨（距周六 23:54 缓冲 7 分钟 < 600 秒）
        val sun0001 = ZonedDateTime.of(LocalDateTime.of(2026, 10, 11, 0, 1, 0), shanghai).toInstant()
        val end = NextTriggerCalculator.currentWindowEnd(longCross, sun0001, shanghai)
        assertEquals(LocalDateTime.of(2026, 10, 10, 23, 54), end!!.local(shanghai))

        // 00:00–00:30 窗口在 23:59:30（前置 60 秒容差）应命中次日 00:00 窗口
        val midnightWindow = Alarm(
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(0, 0),
            windowEnd = LocalTime.of(0, 30),
            intervalMinutes = 15,
            weekdays = Alarm.EVERYDAY,
        )
        val prev235930 = ZonedDateTime.of(LocalDateTime.of(2026, 10, 7, 23, 59, 30), shanghai).toInstant()
        assertEquals(
            LocalDateTime.of(2026, 10, 8, 0, 30),
            NextTriggerCalculator.currentWindowEnd(midnightWindow, prev235930, shanghai)!!.local(shanghai),
        )
    }

    @Test
    fun sampleRepeatWindowTimes_alignsToRealClockGrid() {
        val aligned = NextTriggerCalculator.sampleRepeatWindowTimes(
            windowStart = LocalTime.of(7, 2),
            windowEnd = LocalTime.of(7, 45),
            intervalMinutes = 15,
            limit = 3,
        )
        assertEquals(
            listOf(LocalTime.of(7, 15), LocalTime.of(7, 30), LocalTime.of(7, 45)),
            aligned,
        )

        val empty = NextTriggerCalculator.sampleRepeatWindowTimes(
            windowStart = LocalTime.of(7, 2),
            windowEnd = LocalTime.of(7, 14),
            intervalMinutes = 15,
            limit = 3,
        )
        assertTrue(empty.isEmpty())
    }
}
