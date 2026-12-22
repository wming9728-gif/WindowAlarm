package cn.xmeverylucky.pane.ring

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingActivityTrackerTest {

    @Test
    fun backgroundedByUserHome_autoScreenOffDoesNotTriggerPowerKeyAction() {
        val tracker = RingActivityTracker(screenOffGraceMs = 2_000L)
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 10L)
        assertTrue(tracker.isForeground())
        assertTrue(tracker.isForegroundFor(10L))

        // 用户按 Home 或切往其他应用退后台时屏幕仍处于交互亮屏态
        tracker.onStop(
            token = token,
            alarmId = 10L,
            isInteractive = true,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 1_000L,
        )

        assertFalse(tracker.isForeground())
        assertFalse(tracker.isForegroundFor(10L))
        // 无论是立刻锁屏还是 30 秒后系统自动息屏，都不应误杀后台响铃
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 10L, nowElapsedMs = 1_100L))
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 10L, nowElapsedMs = 31_000L))
    }

    @Test
    fun foregroundPowerKey_screenOffBeforeOnStopTriggersOnce() {
        val tracker = RingActivityTracker(screenOffGraceMs = 2_000L)
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 11L)
        // 前台展示闹钟 11 时，其他闹钟 ID 的息屏事件不得误命中
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 99L, nowElapsedMs = 5_000L))
        assertTrue(tracker.consumeForegroundForScreenOff(alarmId = 11L, nowElapsedMs = 5_000L))

        tracker.onStop(
            token = token,
            alarmId = 11L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = true,
            nowElapsedMs = 5_050L,
        )
        assertFalse(tracker.isForeground())
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 11L, nowElapsedMs = 5_100L))
    }

    @Test
    fun foregroundPowerKey_onStopBeforeScreenOffTriggersWithinGraceWindowOnce() {
        val tracker = RingActivityTracker(screenOffGraceMs = 2_000L)
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 12L)
        // 多数真机按电源键时先置 isInteractive=false 并派发 onStop，随后才收到 ACTION_SCREEN_OFF
        tracker.onStop(
            token = token,
            alarmId = 12L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 2_000L,
        )

        assertFalse(tracker.isForeground())
        assertFalse(tracker.isForegroundFor(12L))
        assertTrue(tracker.consumeForegroundForScreenOff(alarmId = 12L, nowElapsedMs = 2_350L))
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 12L, nowElapsedMs = 2_400L))
    }

    @Test
    fun foregroundPowerKey_expiredGraceWindowOrMismatchAlarmIdDoesNotTrigger() {
        val tracker = RingActivityTracker(screenOffGraceMs = 2_000L)
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 13L)
        tracker.onStop(
            token = token,
            alarmId = 13L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 10_000L,
        )
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 13L, nowElapsedMs = 12_001L))

        tracker.onStart(token, alarmId = 13L)
        tracker.onStop(
            token = token,
            alarmId = 13L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 20_000L,
        )
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 99L, nowElapsedMs = 20_100L))
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 13L, nowElapsedMs = 20_200L))
    }

    @Test
    fun screenOnOrStopRingingClearsPendingScreenOff() {
        val tracker = RingActivityTracker(screenOffGraceMs = 2_000L)
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 14L)
        tracker.onStop(
            token = token,
            alarmId = 14L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 1_000L,
        )
        tracker.onScreenOn()
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 14L, nowElapsedMs = 1_100L))

        tracker.onStart(token, alarmId = 14L)
        tracker.onStop(
            token = token,
            alarmId = 14L,
            isInteractive = false,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 2_000L,
        )
        tracker.clearPendingScreenOff()
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 14L, nowElapsedMs = 2_100L))
    }

    @Test
    fun backgroundSystemKillOrDestroyWithoutFinishNeverDeadlocksState() {
        val tracker = RingActivityTracker()
        val token1 = tracker.nextToken()

        tracker.onStart(token1, alarmId = 20L)
        // 模拟后台被系统低内存回收（isFinishing == false），甚至极端情况直接进入 onDestroy
        tracker.onDestroy(token1)

        assertFalse(tracker.isForeground())
        assertFalse(tracker.isForegroundFor(20L))
        assertFalse(tracker.isForegroundFor(RingService.TEST_ALARM_ID))
    }

    @Test
    fun configurationChangeOverlapKeepsNewInstanceForegroundWithoutFalseScreenOff() {
        val tracker = RingActivityTracker()
        val oldToken = tracker.nextToken()
        val newToken = tracker.nextToken()

        tracker.onStart(oldToken, alarmId = 30L)
        tracker.onStop(
            token = oldToken,
            alarmId = 30L,
            isInteractive = false,
            isChangingConfigurations = true,
            isFinishing = false,
            nowElapsedMs = 5_000L,
        )
        assertFalse(tracker.consumeForegroundForScreenOff(alarmId = 30L, nowElapsedMs = 5_100L))

        tracker.onStart(newToken, alarmId = 30L)
        tracker.onDestroy(oldToken)

        assertTrue(tracker.isForeground())
        assertTrue(tracker.isForegroundFor(30L))
    }

    @Test
    fun alarmIdIsolationAndConcurrentAlarmBringToFront() {
        val tracker = RingActivityTracker()
        val token = tracker.nextToken()

        tracker.onStart(token, alarmId = 100L)
        assertTrue(tracker.isForegroundFor(100L))
        assertFalse(tracker.isForegroundFor(RingService.TEST_ALARM_ID))

        tracker.onUpdateAlarm(token, alarmId = 200L)
        assertFalse(tracker.isForegroundFor(100L))
        assertTrue(tracker.isForegroundFor(200L))

        // 退后台后再收到 onNewIntent，但尚未真正拉回前台 onStart 时不得假阳性
        tracker.onStop(
            token = token,
            alarmId = 200L,
            isInteractive = true,
            isChangingConfigurations = false,
            isFinishing = false,
            nowElapsedMs = 3_000L,
        )
        tracker.onUpdateAlarm(token, alarmId = RingService.TEST_ALARM_ID)
        assertFalse(tracker.isForeground())
        assertFalse(tracker.isForegroundFor(RingService.TEST_ALARM_ID))

        // 真正被 singleInstance 拉回前台触发 onStart 后才进入前台态
        tracker.onStart(token, alarmId = RingService.TEST_ALARM_ID)
        assertTrue(tracker.isForegroundFor(RingService.TEST_ALARM_ID))
    }
}
