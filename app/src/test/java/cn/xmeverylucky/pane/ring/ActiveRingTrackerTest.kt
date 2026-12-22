package cn.xmeverylucky.pane.ring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveRingTrackerTest {

    @Test
    fun handoffWindow_keepsAlarmActiveUntilRingStops_andRollsBackOnStartFailure() {
        val tracker = ActiveRingTracker()

        // startForegroundService 投递后、RingService.onStartCommand 尚未执行前即标记活跃
        tracker.markStarting(1L)
        assertTrue(tracker.isActive(1L))
        assertTrue(tracker.hasAnyActive())

        // 若启动前台服务抛出异常，回滚后不再误判活跃
        tracker.cancelStarting(1L)
        assertFalse(tracker.isActive(1L))
        assertFalse(tracker.hasAnyActive())

        tracker.markStarting(1L)
        assertNull(tracker.onRingEntered(1L))
        assertTrue(tracker.isActive(1L))

        assertEquals(1L, tracker.onRingStopped(1L))
        assertFalse(tracker.isActive(1L))
        assertFalse(tracker.hasAnyActive())
    }

    @Test
    fun concurrentAlarmDisplacesPreviousOneAndReportsDisplacedIdForFinalization() {
        val tracker = ActiveRingTracker()

        tracker.markStarting(1L)
        assertNull(tracker.onRingEntered(1L))
        assertTrue(tracker.isActive(1L))

        // 闹钟 2 紧随触发，交接瞬间两者均活跃
        tracker.markStarting(2L)
        assertTrue(tracker.isActive(1L))
        assertTrue(tracker.isActive(2L))

        // 闹钟 2 正式接管后，返回被顶替的闹钟 1 且闹钟 1 立即退出活跃态以便结算为 enabled = false
        assertEquals(1L, tracker.onRingEntered(2L))
        assertFalse(tracker.isActive(1L))
        assertTrue(tracker.isActive(2L))
    }

    @Test
    fun rejectedStaleAlarmDoesNotInterruptCurrentlyRingingAlarm() {
        val tracker = ActiveRingTracker()

        tracker.markStarting(1L)
        tracker.onRingEntered(1L)

        // 闹钟 2 进入 ring() 前已被用户关闭或删除
        tracker.markStarting(2L)
        tracker.onRingRejected(2L)

        assertFalse(tracker.isActive(2L))
        assertTrue(tracker.isActive(1L))
    }

    @Test
    fun clearForStopImmediatelyClearsTargetWithoutAffectingOtherPendingAlarms() {
        val tracker = ActiveRingTracker()

        tracker.markStarting(1L)
        tracker.onRingEntered(1L)
        tracker.markStarting(2L)

        // 用户关闭闹钟 1 开关后立即解除其活跃标记，防止快速重开开关被误吞
        tracker.clearForStop(1L)
        assertFalse(tracker.isActive(1L))
        assertTrue(tracker.isActive(2L))

        // 撤回隐私协议时清空一切响铃与待启动状态
        tracker.clearAllForStop()
        assertFalse(tracker.isActive(2L))
        assertFalse(tracker.hasAnyActive())
    }
}
