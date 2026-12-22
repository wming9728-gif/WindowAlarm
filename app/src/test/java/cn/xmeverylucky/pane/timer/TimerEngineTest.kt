package cn.xmeverylucky.pane.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    @Test
    fun setDurationAndAdjustRespectBoundsAndIdleGuard() {
        val initial = TimerSnapshot()
        assertEquals(TimerStatus.IDLE, initial.status)
        assertEquals(TimerEngine.DEFAULT_TIMER_MS, initial.remainingAt(nowElapsedMs = 0L))

        val tooShort = TimerEngine.setDuration(initial, 100L)
        assertEquals(TimerEngine.MIN_TIMER_MS, tooShort.totalDurationMs)
        assertEquals(TimerEngine.MIN_TIMER_MS, tooShort.remainingMs)

        val tooLong = TimerEngine.setDuration(initial, TimerEngine.MAX_TIMER_MS + 60_000L)
        assertEquals(TimerEngine.MAX_TIMER_MS, tooLong.totalDurationMs)

        val adjusted = TimerEngine.adjustIdleDuration(initial, 60_000L)
        assertEquals(6 * 60_000L, adjusted.totalDurationMs)
        assertEquals(6 * 60_000L, adjusted.remainingMs)
        assertEquals(TimerStatus.IDLE, adjusted.status)

        val running = TimerEngine.startOrResume(adjusted, nowElapsedMs = 1_000L, nowEpochMs = 10_000L)
        assertEquals(running, TimerEngine.adjustIdleDuration(running, 60_000L))
    }

    @Test
    fun startPauseResumeResetLifecycleAndTokenMonotonicity() {
        val initial = TimerEngine.setDuration(TimerSnapshot(), 10_000L)
        val started = TimerEngine.startOrResume(initial, nowElapsedMs = 1_000L, nowEpochMs = 100_000L)
        assertEquals(TimerStatus.RUNNING, started.status)
        assertEquals(11_000L, started.endAtElapsedMs)
        assertEquals(110_000L, started.endAtEpochMs)
        assertEquals(6_000L, started.remainingAt(nowElapsedMs = 5_000L))
        assertTrue(started.sessionToken > initial.sessionToken)

        val paused = TimerEngine.pause(started, nowElapsedMs = 5_000L)
        assertEquals(TimerStatus.PAUSED, paused.status)
        assertEquals(6_000L, paused.remainingMs)
        assertEquals(6_000L, paused.remainingAt(nowElapsedMs = 99_000L))
        assertTrue(paused.sessionToken > started.sessionToken)

        val resumed = TimerEngine.startOrResume(paused, nowElapsedMs = 20_000L, nowEpochMs = 200_000L)
        assertEquals(TimerStatus.RUNNING, resumed.status)
        assertEquals(26_000L, resumed.endAtElapsedMs)
        assertEquals(206_000L, resumed.endAtEpochMs)
        assertTrue(resumed.sessionToken > paused.sessionToken)

        val reset = TimerEngine.reset(resumed)
        assertEquals(TimerStatus.IDLE, reset.status)
        assertEquals(10_000L, reset.totalDurationMs)
        assertEquals(10_000L, reset.remainingMs)
        assertTrue(reset.sessionToken > resumed.sessionToken)
    }

    @Test
    fun completeIfDueIsIdempotentAndRejectsStaleOrEarlyTriggers() {
        val started = TimerEngine.startOrResume(
            TimerEngine.setDuration(TimerSnapshot(), 10_000L),
            nowElapsedMs = 1_000L,
            nowEpochMs = 50_000L,
        )

        // 过期的旧 token 广播被严格拦截
        val stale = TimerEngine.completeIfDue(started, expectedToken = started.sessionToken - 1L, nowElapsedMs = 15_000L)
        assertFalse(stale.triggered)
        assertFalse(stale.needsReschedule)
        assertEquals(TimerStatus.RUNNING, stale.nextState.status)

        // 提前过早唤醒（含墙上时钟前跳）不误响，且标记需要补排并重新对齐 endAtEpochMs 防止死循环
        val jumpedEpoch = 50_000L + 3_600_000L
        val early = TimerEngine.completeIfDue(
            started,
            expectedToken = started.sessionToken,
            nowElapsedMs = 8_000L,
            nowEpochMs = jumpedEpoch,
        )
        assertFalse(early.triggered)
        assertTrue(early.needsReschedule)
        assertEquals(TimerStatus.RUNNING, early.nextState.status)
        assertEquals(3_000L, early.nextState.remainingMs)
        assertEquals(jumpedEpoch + 3_000L, early.nextState.endAtEpochMs)

        // 容差内（提前 200ms）正常触发到期
        val due = TimerEngine.completeIfDue(started, expectedToken = started.sessionToken, nowElapsedMs = 10_800L)
        assertTrue(due.triggered)
        assertFalse(due.needsReschedule)
        assertEquals(TimerStatus.FINISHED, due.nextState.status)
        assertEquals(0L, due.nextState.remainingAt(nowElapsedMs = 10_800L))

        // 竞态二次到达（例如 Handler 与 AlarmManager 同时到达）严格幂等不重复触发
        val duplicate = TimerEngine.completeIfDue(due.nextState, expectedToken = started.sessionToken, nowElapsedMs = 11_000L)
        assertFalse(duplicate.triggered)
        assertFalse(duplicate.needsReschedule)
        assertEquals(TimerStatus.FINISHED, duplicate.nextState.status)
    }

    @Test
    fun addOneMinuteExtendsRunningTimerAndRefreshesToken() {
        val started = TimerEngine.startOrResume(
            TimerEngine.setDuration(TimerSnapshot(), 30_000L),
            nowElapsedMs = 1_000L,
            nowEpochMs = 10_000L,
        )
        val extended = TimerEngine.addOneMinute(started, nowElapsedMs = 11_000L, nowEpochMs = 20_000L)
        assertEquals(TimerStatus.RUNNING, extended.status)
        assertEquals(90_000L, extended.totalDurationMs)
        assertEquals(80_000L, extended.remainingAt(nowElapsedMs = 11_000L))
        assertEquals(91_000L, extended.endAtElapsedMs)
        assertEquals(100_000L, extended.endAtEpochMs)
        assertTrue(extended.sessionToken > started.sessionToken)
    }

    @Test
    fun reconcileSameBootResistsWallClockJump() {
        val started = TimerEngine.startOrResume(
            TimerEngine.setDuration(TimerSnapshot(), 120_000L),
            nowElapsedMs = 10_000L,
            nowEpochMs = 1_000_000L,
        )
        // 用户把系统墙上时间往后手动调快了 1 小时，但单调时钟只过了 20 秒
        val decision = TimerEngine.reconcile(
            state = started,
            savedBootCount = 5,
            currentBootCount = 5,
            nowElapsedMs = 30_000L,
            nowEpochMs = 1_000_000L + 3_620_000L,
        )
        assertTrue(decision is TimerReconcileDecision.Reschedule)
        val rescheduled = (decision as TimerReconcileDecision.Reschedule).nextState
        assertEquals(100_000L, rescheduled.remainingAt(nowElapsedMs = 30_000L))
        assertEquals(130_000L, rescheduled.endAtElapsedMs)
        assertEquals(1_000_000L + 3_620_000L + 100_000L, rescheduled.endAtEpochMs)
    }

    @Test
    fun reconcileAcrossRebootRestoresOrFiresOrSilencesProperly() {
        val started = TimerEngine.startOrResume(
            TimerEngine.setDuration(TimerSnapshot(), 300_000L),
            nowElapsedMs = 50_000L,
            nowEpochMs = 1_000_000L,
        )

        // 重启后尚未到期（elapsedRealtime 归零重置，使用 epoch 对账并重建 elapsed）
        val stillRunning = TimerEngine.reconcile(
            state = started,
            savedBootCount = 5,
            currentBootCount = 6,
            nowElapsedMs = 5_000L,
            nowEpochMs = 1_100_000L,
        )
        assertTrue(stillRunning is TimerReconcileDecision.Reschedule)
        assertEquals(200_000L, stillRunning.nextState.remainingAt(nowElapsedMs = 5_000L))
        assertEquals(205_000L, stillRunning.nextState.endAtElapsedMs)

        // 重启后刚过期 30 秒（在 5 分钟容差内）-> 立即触发响铃
        val justExpired = TimerEngine.reconcile(
            state = started,
            savedBootCount = 5,
            currentBootCount = 6,
            nowElapsedMs = 5_000L,
            nowEpochMs = 1_330_000L,
        )
        assertTrue(justExpired is TimerReconcileDecision.FireNow)
        assertEquals(TimerStatus.FINISHED, justExpired.nextState.status)

        // 关机 20 分钟后才开机 -> 静默结算为结束，不突兀炸响
        val expiredLongAgo = TimerEngine.reconcile(
            state = started,
            savedBootCount = 5,
            currentBootCount = 6,
            nowElapsedMs = 5_000L,
            nowEpochMs = 1_300_000L + 20 * 60_000L,
        )
        assertTrue(expiredLongAgo is TimerReconcileDecision.MarkFinishedSilently)
        assertEquals(TimerStatus.FINISHED, expiredLongAgo.nextState.status)
    }

    @Test
    fun dismissFinishedAndRestartWorkAsExpected() {
        val started = TimerEngine.startOrResume(
            TimerEngine.setDuration(TimerSnapshot(), 60_000L),
            nowElapsedMs = 1_000L,
            nowEpochMs = 10_000L,
        )
        val finished = TimerEngine.completeIfDue(started, started.sessionToken, nowElapsedMs = 61_000L).nextState
        assertEquals(TimerStatus.FINISHED, finished.status)

        val dismissed = TimerEngine.dismissFinished(finished)
        assertEquals(TimerStatus.IDLE, dismissed.status)
        assertEquals(60_000L, dismissed.remainingMs)

        val restarted = TimerEngine.restart(finished, nowElapsedMs = 70_000L, nowEpochMs = 80_000L)
        assertEquals(TimerStatus.RUNNING, restarted.status)
        assertEquals(130_000L, restarted.endAtElapsedMs)
        assertEquals(140_000L, restarted.endAtEpochMs)
    }

    @Test
    fun formatClockCeilsMillisecondsAndShowsHoursWhenNeeded() {
        assertEquals("00:00", TimerEngine.formatClock(0L))
        assertEquals("00:01", TimerEngine.formatClock(1L))
        assertEquals("05:00", TimerEngine.formatClock(5 * 60_000L))
        assertEquals("01:02:03", TimerEngine.formatClock(3_600_000L + 2 * 60_000L + 3_000L))
    }
}
