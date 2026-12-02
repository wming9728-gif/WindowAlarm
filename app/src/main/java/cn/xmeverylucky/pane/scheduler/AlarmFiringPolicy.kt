package cn.xmeverylucky.pane.scheduler

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * 闹钟准点触发与时段上限守卫策略：拦截因系统冻结延迟或关机重启导致的过期/越界响铃。
 */
object AlarmFiringPolicy {

    /** 准点容差：超过 2 分钟视为已偏离设定整分节点，拦截响铃并转为错过通知。 */
    val LATE_RING_TOLERANCE: Duration = Duration.ofMinutes(2)

    fun shouldFireNow(
        alarm: Alarm,
        scheduledAt: Instant?,
        now: Instant,
        defaultZone: ZoneId,
    ): Boolean {
        if (scheduledAt != null && Duration.between(scheduledAt, now) > LATE_RING_TOLERANCE) {
            return false
        }
        if (alarm.mode == AlarmMode.REPEAT_IN_WINDOW) {
            val reference = scheduledAt ?: now
            val windowEnd = NextTriggerCalculator.currentWindowEnd(
                alarm = alarm,
                at = reference,
                defaultZone = defaultZone,
                postEndGraceSeconds = LATE_RING_TOLERANCE.seconds,
            ) ?: return false
            if (now.isAfter(windowEnd.plus(LATE_RING_TOLERANCE))) {
                return false
            }
        }
        return true
    }
}
