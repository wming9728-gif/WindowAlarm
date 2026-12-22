package cn.xmeverylucky.pane.scheduler

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmReconcilePolicyTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int, sec: Int = 0): Instant =
        ZonedDateTime.of(LocalDateTime.of(y, m, d, h, min, sec), shanghai).toInstant()

    private val oneShotAlarm = Alarm(
        id = 1L,
        enabled = true,
        mode = AlarmMode.FIXED,
        windowStart = LocalTime.of(7, 0),
        scheduleMode = ScheduleMode.WEEKDAYS,
        weekdays = 0,
        oneShotDate = LocalDate.of(2026, 10, 7),
    )

    private val dailyAlarm = Alarm(
        id = 2L,
        enabled = true,
        mode = AlarmMode.FIXED,
        windowStart = LocalTime.of(7, 0),
        scheduleMode = ScheduleMode.WEEKDAYS,
        weekdays = Alarm.EVERYDAY,
    )

    @Test
    fun rescheduleAll_preservesDueScheduleWithinTwoMinuteToleranceEvenWhenForceReschedule() {
        val scheduled0700 = at(2026, 10, 7, 7, 0, 0)
        // 模拟 BOOT_COMPLETED / TIME_SET 在 07:00:05 到达（forceRescheduleFuture = true）
        val decision = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = oneShotAlarm,
            currentScheduled = scheduled0700,
            nextTrigger = null,
            now = at(2026, 10, 7, 7, 0, 5),
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.PreserveDueOrRinging, decision)

        // 2 分钟临界点 07:02:00 依然保留等待消费
        val atEdge = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = dailyAlarm,
            currentScheduled = scheduled0700,
            nextTrigger = at(2026, 10, 8, 7, 0, 0),
            now = at(2026, 10, 7, 7, 2, 0),
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = true,
            exactModeChanged = true,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.PreserveDueOrRinging, atEdge)
    }

    @Test
    fun expiredBeyondTolerance_notifiesDelayedUnlessActivelyRinging() {
        val scheduled0700 = at(2026, 10, 7, 7, 0, 0)
        val expiredNow = at(2026, 10, 7, 7, 2, 1)

        val expired = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = oneShotAlarm,
            currentScheduled = scheduled0700,
            nextTrigger = null,
            now = expiredNow,
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.ExpireAndNotifyDelayed(scheduled0700), expired)

        // 若此时闹钟已经在响铃，则绝不误判为延迟错过
        val ringing = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = oneShotAlarm,
            currentScheduled = scheduled0700,
            nextTrigger = null,
            now = expiredNow,
            appZone = shanghai,
            isActivelyRinging = true,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.PreserveDueOrRinging, ringing)
    }

    @Test
    fun oneShotWithoutNextTrigger_defersDisableWhileRingingAndDisablesAfterSettlement() {
        val whileRinging = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = oneShotAlarm,
            currentScheduled = null,
            nextTrigger = null,
            now = at(2026, 10, 7, 7, 0, 30),
            appZone = shanghai,
            isActivelyRinging = true,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertTrue(whileRinging is AlarmReconcilePolicy.ActiveDecision.ClearAndMaybeDisable)
        assertFalse((whileRinging as AlarmReconcilePolicy.ActiveDecision.ClearAndMaybeDisable).disableOneShot)

        val afterDismiss = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = oneShotAlarm,
            currentScheduled = null,
            nextTrigger = null,
            now = at(2026, 10, 7, 7, 1, 0),
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertTrue(afterDismiss is AlarmReconcilePolicy.ActiveDecision.ClearAndMaybeDisable)
        assertTrue((afterDismiss as AlarmReconcilePolicy.ActiveDecision.ClearAndMaybeDisable).disableOneShot)
    }

    @Test
    fun futureSchedule_refreshesOnlyWhenForcedOrChanged() {
        val next = at(2026, 10, 8, 7, 0, 0)
        val now = at(2026, 10, 7, 8, 0, 0)

        val kept = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = dailyAlarm,
            currentScheduled = next,
            nextTrigger = next,
            now = now,
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = false,
            exactModeChanged = false,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.KeepExisting, kept)

        val forced = AlarmReconcilePolicy.evaluateActiveAlarm(
            alarm = dailyAlarm,
            currentScheduled = next,
            nextTrigger = next,
            now = now,
            appZone = shanghai,
            isActivelyRinging = false,
            forceRescheduleFuture = true,
            exactModeChanged = false,
        )
        assertEquals(AlarmReconcilePolicy.ActiveDecision.ScheduleNext(next), forced)
    }

    @Test
    fun bootMissed_schedulesIndependentRecoveryWithoutTouchingSnoozeAt() {
        val missed0700 = at(2026, 10, 7, 7, 0, 0)
        // 开机时间 07:01:30，加 2 秒补响为 07:01:32，仍在 2 分钟容差内
        val bootNow = at(2026, 10, 7, 7, 1, 30)
        val recovery = AlarmReconcilePolicy.evaluateBootMissed(
            alarm = oneShotAlarm,
            missedAt = missed0700,
            now = bootNow,
            appZone = shanghai,
        )
        assertEquals(
            AlarmReconcilePolicy.BootMissedDecision.ScheduleRecovery(
                triggerAt = at(2026, 10, 7, 7, 1, 32),
                originalScheduledAt = missed0700,
            ),
            recovery,
        )
        // 原始 Alarm 的 snoozeAt 保持 null，绝不借壳污染
        assertEquals(null, oneShotAlarm.snoozeAt)

        // 若开机时间 07:01:59，加 2 秒后已到 07:02:01 超出 2 分钟容差，直接转关机错过通知
        val edgeTooLate = AlarmReconcilePolicy.evaluateBootMissed(
            alarm = oneShotAlarm,
            missedAt = missed0700,
            now = at(2026, 10, 7, 7, 1, 59),
            appZone = shanghai,
        )
        assertEquals(
            AlarmReconcilePolicy.BootMissedDecision.NotifyPowerOffMissed(missed0700),
            edgeTooLate,
        )
    }
}
