package cn.xmeverylucky.pane.scheduler

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmFiringPolicyTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, sec: Int = 0): Instant =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min, sec), shanghai).toInstant()

    private val windowAlarm = Alarm(
        id = 1L,
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(7, 10),
        windowEnd = LocalTime.of(8, 0),
        intervalMinutes = 15,
        weekdays = Alarm.EVERYDAY,
    )

    @Test
    fun allowsOnTimeAndWithinTwoMinuteTolerance_includingWindowEnd() {
        val scheduled0800 = at(2026, 10, 7, 8, 0, 0)
        assertTrue(AlarmFiringPolicy.shouldFireNow(windowAlarm, scheduled0800, at(2026, 10, 7, 8, 0, 0), shanghai))
        assertTrue(AlarmFiringPolicy.shouldFireNow(windowAlarm, scheduled0800, at(2026, 10, 7, 8, 1, 30), shanghai))
        assertTrue(AlarmFiringPolicy.shouldFireNow(windowAlarm, scheduled0800, at(2026, 10, 7, 8, 2, 0), shanghai))
    }

    @Test
    fun blocksLateDeliveryOverTwoMinutes_andOutOfWindowAt0828() {
        val scheduled0800 = at(2026, 10, 7, 8, 0, 0)
        assertFalse(AlarmFiringPolicy.shouldFireNow(windowAlarm, scheduled0800, at(2026, 10, 7, 8, 2, 1), shanghai))
        // 复现用户反馈场景：07:10-08:00 闹钟被系统压到 08:28 才派发广播，必须拦截
        assertFalse(AlarmFiringPolicy.shouldFireNow(windowAlarm, scheduled0800, at(2026, 10, 7, 8, 28, 0), shanghai))
        // 即使 scheduledAt 缺失，08:28 已超出窗口 08:00+2m 同样拦截
        assertFalse(AlarmFiringPolicy.shouldFireNow(windowAlarm, null, at(2026, 10, 7, 8, 28, 0), shanghai))
    }

    @Test
    fun fixedAlarm_blocksOverTwoMinuteDelay() {
        val fixed = Alarm(
            id = 2L,
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(5, 0),
            weekdays = Alarm.EVERYDAY,
        )
        val scheduled0500 = at(2026, 10, 7, 5, 0, 0)
        assertTrue(AlarmFiringPolicy.shouldFireNow(fixed, scheduled0500, at(2026, 10, 7, 5, 2, 0), shanghai))
        assertFalse(AlarmFiringPolicy.shouldFireNow(fixed, scheduled0500, at(2026, 10, 7, 5, 2, 1), shanghai))
    }
}
