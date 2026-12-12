package cn.xmeverylucky.pane.scheduler

import cn.xmeverylucky.pane.domain.Alarm
import java.time.Instant
import java.time.ZoneId

/**
 * 闹钟对账与开机补响纯策略：零 Android 依赖，供 [AlarmScheduler] 统一复用并进行确定性单测。
 */
internal object AlarmReconcilePolicy {

    const val BOOT_RECOVERY_DELAY_SECONDS = 2L

    sealed interface ActiveDecision {
        /** 闹钟已关闭：若存在残留排程则取消。 */
        data class CancelDisabled(val hasExistingSchedule: Boolean) : ActiveDecision

        /** 正在响铃中或刚到点且仍在 2 分钟准点容差内：严禁取消，保留排程等待响铃流程消费。 */
        data object PreserveDueOrRinging : ActiveDecision

        /** 已过期且超出 2 分钟容差（或越过时段上限）仍未被系统派发：清理残留贪睡、发送错过通知并重排。 */
        data class ExpireAndNotifyDelayed(val missedAt: Instant) : ActiveDecision

        /** 已无下一次触发：清理残留排程；非响铃中的单次闹钟落盘关闭，响铃中的延后至响铃结算。 */
        data class ClearAndMaybeDisable(
            val hasExistingSchedule: Boolean,
            val disableOneShot: Boolean,
        ) : ActiveDecision

        /** 写入或刷新系统排程。 */
        data class ScheduleNext(val triggerAt: Instant) : ActiveDecision

        /** 既有排程与计算结果完全一致且无需强制刷新。 */
        data object KeepExisting : ActiveDecision
    }

    sealed interface BootMissedDecision {
        /** 关机期间刚错过且补响后仍在 2 分钟容差与时段内：直接安排独立补响，绝不借壳写入 snoozeAt。 */
        data class ScheduleRecovery(
            val triggerAt: Instant,
            val originalScheduledAt: Instant,
        ) : BootMissedDecision

        /** 已超出准点容差或时段上限：清理旧排程与残留贪睡，发送关机错过通知。 */
        data class NotifyPowerOffMissed(val missedAt: Instant) : BootMissedDecision
    }

    fun evaluateActiveAlarm(
        alarm: Alarm,
        currentScheduled: Instant?,
        nextTrigger: Instant?,
        now: Instant,
        appZone: ZoneId,
        isActivelyRinging: Boolean,
        forceRescheduleFuture: Boolean,
        exactModeChanged: Boolean,
    ): ActiveDecision {
        if (!alarm.enabled) {
            return ActiveDecision.CancelDisabled(hasExistingSchedule = currentScheduled != null)
        }
        if (currentScheduled != null && !currentScheduled.isAfter(now)) {
            return if (isActivelyRinging || AlarmFiringPolicy.shouldFireNow(alarm, currentScheduled, now, appZone)) {
                ActiveDecision.PreserveDueOrRinging
            } else {
                ActiveDecision.ExpireAndNotifyDelayed(currentScheduled)
            }
        }
        if (nextTrigger == null) {
            return ActiveDecision.ClearAndMaybeDisable(
                hasExistingSchedule = currentScheduled != null,
                disableOneShot = AlarmScheduler.shouldDisableOneShotWhenNoNext(alarm, isActivelyRinging),
            )
        }
        val needsSchedule = forceRescheduleFuture ||
            exactModeChanged ||
            currentScheduled == null ||
            currentScheduled.toEpochMilli() != nextTrigger.toEpochMilli()
        return if (needsSchedule) {
            ActiveDecision.ScheduleNext(nextTrigger)
        } else {
            ActiveDecision.KeepExisting
        }
    }

    fun evaluateBootMissed(
        alarm: Alarm,
        missedAt: Instant,
        now: Instant,
        appZone: ZoneId,
        recoveryDelaySeconds: Long = BOOT_RECOVERY_DELAY_SECONDS,
    ): BootMissedDecision {
        val recoveryTriggerAt = now.plusSeconds(recoveryDelaySeconds)
        val canFireNow = AlarmFiringPolicy.shouldFireNow(alarm, missedAt, now, appZone) &&
            AlarmFiringPolicy.shouldFireNow(alarm, missedAt, recoveryTriggerAt, appZone)
        return if (canFireNow) {
            BootMissedDecision.ScheduleRecovery(
                triggerAt = recoveryTriggerAt,
                originalScheduledAt = missedAt,
            )
        } else {
            BootMissedDecision.NotifyPowerOffMissed(missedAt = missedAt)
        }
    }
}
