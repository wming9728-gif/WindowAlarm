package cn.xmeverylucky.pane.ring

import android.view.KeyEvent
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.RingBehavior
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class RingHardwareKeyTest {

    private val repeatWakeAlarm = Alarm(
        id = 1L,
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(7, 10),
        windowEnd = LocalTime.of(8, 0),
        intervalMinutes = 15,
        habitType = HabitType.NONE,
    )

    private val fixedAlarm = Alarm(
        id = 2L,
        mode = AlarmMode.FIXED,
        windowStart = LocalTime.of(5, 0),
        habitType = HabitType.NONE,
    )

    private val habitRepeatAlarm = Alarm(
        id = 3L,
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(9, 0),
        windowEnd = LocalTime.of(18, 0),
        intervalMinutes = 60,
        habitType = HabitType.WATER,
    )

    @Test
    fun repeatNonFinal_volumeAndPowerKeysDismissWithoutSnooze() {
        val nonFinal = RingBehavior(canSnooze = true, isFinalWindowSafeguard = false)
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_UP, repeatWakeAlarm, isTest = false, behavior = nonFinal),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN, repeatWakeAlarm, isTest = false, behavior = nonFinal),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveHardwareKeyAction(repeatWakeAlarm, isTest = false, behavior = nonFinal),
        )
        assertNull(
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_BACK, repeatWakeAlarm, isTest = false, behavior = nonFinal),
        )
    }

    @Test
    fun repeatFinalSafeguard_blocksAllHardwareKeys() {
        val finalSafeguard = RingBehavior(canSnooze = false, isFinalWindowSafeguard = true)
        assertNull(
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_UP, repeatWakeAlarm, isTest = false, behavior = finalSafeguard),
        )
        assertNull(
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN, repeatWakeAlarm, isTest = false, behavior = finalSafeguard),
        )
        assertNull(
            RingActivity.resolveHardwareKeyAction(repeatWakeAlarm, isTest = false, behavior = finalSafeguard),
        )
    }

    @Test
    fun singleShotAlarm_hardwareKeysSnoozeAsBackup() {
        val singleBehavior = RingBehavior(canSnooze = true, isFinalWindowSafeguard = false)
        assertEquals(
            RingService.ACTION_SNOOZE,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_UP, fixedAlarm, isTest = false, behavior = singleBehavior),
        )
        assertEquals(
            RingService.ACTION_SNOOZE,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN, fixedAlarm, isTest = false, behavior = singleBehavior),
        )
        assertEquals(
            RingService.ACTION_SNOOZE,
            RingActivity.resolveHardwareKeyAction(fixedAlarm, isTest = false, behavior = singleBehavior),
        )
    }

    @Test
    fun habitAlarm_alwaysDismissesEvenAtWindowEnd() {
        val habitEnd = RingBehavior(canSnooze = false, isFinalWindowSafeguard = false)
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_UP, habitRepeatAlarm, isTest = false, behavior = habitEnd),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN, habitRepeatAlarm, isTest = false, behavior = habitEnd),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveHardwareKeyAction(habitRepeatAlarm, isTest = false, behavior = habitEnd),
        )
    }

    @Test
    fun testAlarm_volumeKeysAlwaysDismiss() {
        val testBehavior = RingBehavior(canSnooze = false, isFinalWindowSafeguard = false)
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_UP, alarm = null, isTest = true, behavior = testBehavior),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.hardwareKeyAction(KeyEvent.KEYCODE_VOLUME_DOWN, alarm = null, isTest = true, behavior = testBehavior),
        )
    }

    @Test
    fun screenOffGuard_ignoresScreenOffBeforeScreenTurnedOn() {
        val guard = ScreenOffSnoozeGuard(guardMs = 500L)
        guard.onRingingStarted(isInteractiveNow = false, nowElapsedMs = 1_000L)

        assertFalse(guard.shouldTriggerOnScreenOff(nowElapsedMs = 2_000L))
    }

    @Test
    fun screenOffGuard_triggersAfterScreenOnAndGuardWindow() {
        val guard = ScreenOffSnoozeGuard(guardMs = 500L)
        guard.onRingingStarted(isInteractiveNow = false, nowElapsedMs = 1_000L)
        guard.onScreenOn(nowElapsedMs = 1_200L)

        assertFalse(guard.shouldTriggerOnScreenOff(nowElapsedMs = 1_699L))
        assertTrue(guard.shouldTriggerOnScreenOff(nowElapsedMs = 1_700L))
    }

    @Test
    fun screenOffGuard_triggersWhenStartedInteractiveAfterGuardWindow() {
        val guard = ScreenOffSnoozeGuard(guardMs = 500L)
        guard.onRingingStarted(isInteractiveNow = true, nowElapsedMs = 5_000L)

        assertFalse(guard.shouldTriggerOnScreenOff(nowElapsedMs = 5_499L))
        assertTrue(guard.shouldTriggerOnScreenOff(nowElapsedMs = 5_500L))

        guard.reset()
        assertFalse(guard.shouldTriggerOnScreenOff(nowElapsedMs = 6_000L))
    }

    @Test
    fun backGesture_routesByAlarmTypeAndBlocksFinalSafeguard() {
        val nonFinal = RingBehavior(canSnooze = true, isFinalWindowSafeguard = false)
        val finalSafeguard = RingBehavior(canSnooze = false, isFinalWindowSafeguard = true)
        val noSnoozeNonSafeguard = RingBehavior(canSnooze = false, isFinalWindowSafeguard = false)

        // 末次强制滑动兜底期：必须返回 null 拦截返回手势，禁止退出界面
        assertNull(RingActivity.resolveBackAction(repeatWakeAlarm, isTest = false, behavior = finalSafeguard))

        // 普通单次闹钟可贪睡：映射为贪睡兜底，禁止界面消失但后台继续狂响
        assertEquals(
            RingService.ACTION_SNOOZE,
            RingActivity.resolveBackAction(fixedAlarm, isTest = false, behavior = nonFinal),
        )

        // 不可贪睡场景：映射为直接停铃，避免向服务发送被忽略的贪睡指令
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveBackAction(fixedAlarm, isTest = false, behavior = noSnoozeNonSafeguard),
        )

        // 时段非末次、习惯闹钟、测试闹钟、缺失闹钟：直接停铃
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveBackAction(repeatWakeAlarm, isTest = false, behavior = nonFinal),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveBackAction(habitRepeatAlarm, isTest = false, behavior = noSnoozeNonSafeguard),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveBackAction(alarm = null, isTest = true, behavior = noSnoozeNonSafeguard),
        )
        assertEquals(
            RingService.ACTION_DISMISS,
            RingActivity.resolveBackAction(alarm = null, isTest = false, behavior = nonFinal),
        )
    }
}
