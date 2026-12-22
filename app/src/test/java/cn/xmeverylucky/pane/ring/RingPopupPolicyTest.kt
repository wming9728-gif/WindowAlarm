package cn.xmeverylucky.pane.ring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingPopupPolicyTest {

    @Test
    fun testMode_lockedScreenPopupWithinThreshold_clearsFailureAndReportsPassedLocked() {
        val initial = PopupWatchState(
            alarmId = RingService.TEST_ALARM_ID,
            isTest = true,
            startedLockedOrOff = true,
            triggerDelayMs = RingPopupPolicy.MAX_ACCEPTABLE_DELAY_MS,
        )
        val shown = RingPopupPolicy.onActivityShown(initial, RingService.TEST_ALARM_ID)

        assertTrue(shown.nextState.detected)
        assertEquals(false, shown.lockScreenPopupFailed)
        assertEquals(TestRingResult(TestRingOutcome.PASSED_LOCKED, 2_000L), shown.testResult)

        // 4 秒内弹出后即便到检查超时点或再次回调，状态保持幂等不重复触发
        val afterTimeout = RingPopupPolicy.onCheckTimeout(shown.nextState, activityShownNow = true)
        assertNull(afterTimeout.lockScreenPopupFailed)
        assertNull(afterTimeout.testResult)
        val duplicateShow = RingPopupPolicy.onActivityShown(shown.nextState, RingService.TEST_ALARM_ID)
        assertNull(duplicateShow.lockScreenPopupFailed)
        assertNull(duplicateShow.testResult)
    }

    @Test
    fun testMode_lockedScreenDelayExceedsTwoSeconds_reportsDelayedAndClearsFailure() {
        val initial = PopupWatchState(
            alarmId = RingService.TEST_ALARM_ID,
            isTest = true,
            startedLockedOrOff = true,
            triggerDelayMs = 2_001L,
        )
        val shown = RingPopupPolicy.onActivityShown(initial, RingService.TEST_ALARM_ID)

        assertTrue(shown.nextState.detected)
        assertEquals(false, shown.lockScreenPopupFailed)
        assertEquals(TestRingResult(TestRingOutcome.DELAYED, 2_001L), shown.testResult)
    }

    @Test
    fun testMode_unlockedScreenDelayExceedsTwoSeconds_reportsDelayedWithoutClearingOldFailure() {
        val initial = PopupWatchState(
            alarmId = RingService.TEST_ALARM_ID,
            isTest = true,
            startedLockedOrOff = false,
            triggerDelayMs = 15_000L,
        )
        val shown = RingPopupPolicy.onActivityShown(initial, RingService.TEST_ALARM_ID)

        assertTrue(shown.nextState.detected)
        assertNull(shown.lockScreenPopupFailed)
        assertEquals(TestRingResult(TestRingOutcome.DELAYED, 15_000L), shown.testResult)
    }

    @Test
    fun testMode_unlockedScreenPopupWithinThreshold_clearsFailureAndReportsPassedUnlocked() {
        val initial = PopupWatchState(
            alarmId = RingService.TEST_ALARM_ID,
            isTest = true,
            startedLockedOrOff = false,
            triggerDelayMs = 150L,
        )
        val shown = RingPopupPolicy.onActivityShown(initial, RingService.TEST_ALARM_ID)

        assertTrue(shown.nextState.detected)
        assertEquals(false, shown.lockScreenPopupFailed)
        assertEquals(TestRingResult(TestRingOutcome.PASSED_UNLOCKED, 150L), shown.testResult)
    }

    @Test
    fun testMode_lockedScreenTimeoutWithoutPopup_setsFailureAndPreventsManualClear() {
        val initial = PopupWatchState(
            alarmId = RingService.TEST_ALARM_ID,
            isTest = true,
            startedLockedOrOff = true,
            triggerDelayMs = 5_000L,
        )
        val timeout = RingPopupPolicy.onCheckTimeout(initial, activityShownNow = false)

        assertTrue(timeout.nextState.timedOut)
        assertEquals(true, timeout.lockScreenPopupFailed)
        assertEquals(TestRingResult(TestRingOutcome.FAILED_LOCKED, 5_000L), timeout.testResult)

        // 用户在超时后手动解锁点击通知打开响铃页，不应误清本次失败告警
        val manualOpen = RingPopupPolicy.onActivityShown(timeout.nextState, RingService.TEST_ALARM_ID)
        assertFalse(manualOpen.nextState.detected)
        assertNull(manualOpen.lockScreenPopupFailed)
        assertNull(manualOpen.testResult)
    }

    @Test
    fun realAlarm_handlesSuccessAndTimeoutWithoutEmittingTestResult() {
        val initial = PopupWatchState(alarmId = 7L, isTest = false, startedLockedOrOff = true, triggerDelayMs = 6_000L)
        val shown = RingPopupPolicy.onActivityShown(initial, 7L)
        assertEquals(false, shown.lockScreenPopupFailed)
        assertNull(shown.testResult)

        val timeout = RingPopupPolicy.onCheckTimeout(initial, activityShownNow = false)
        assertEquals(true, timeout.lockScreenPopupFailed)
        assertNull(timeout.testResult)
    }

    @Test
    fun mismatchAlarmId_isIgnored() {
        val initial = PopupWatchState(alarmId = RingService.TEST_ALARM_ID, isTest = true, startedLockedOrOff = true)
        val wrong = RingPopupPolicy.onActivityShown(initial, 99L)
        assertFalse(wrong.nextState.detected)
        assertNull(wrong.lockScreenPopupFailed)
        assertNull(wrong.testResult)
    }
}
