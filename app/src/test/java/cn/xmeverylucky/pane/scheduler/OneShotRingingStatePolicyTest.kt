package cn.xmeverylucky.pane.scheduler

import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ScheduleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class OneShotRingingStatePolicyTest {

    private val oneShotAlarm = Alarm(
        id = 10L,
        enabled = true,
        mode = AlarmMode.FIXED,
        windowStart = LocalTime.of(7, 0),
        scheduleMode = ScheduleMode.WEEKDAYS,
        weekdays = 0,
        oneShotDate = LocalDate.of(2026, 10, 7),
    )

    private val quickNapAlarm = oneShotAlarm.copy(
        id = 11L,
        autoDeleteAfterDismiss = true,
    )

    private val repeatingAlarm = oneShotAlarm.copy(
        id = 12L,
        weekdays = Alarm.EVERYDAY,
    )

    @Test
    fun shouldDisableOneShotWhenNoNext_defersWhileActivelyRinging() {
        // 正在响铃（含启动交接窗口）时严禁提前把单次闹钟落盘为 enabled = false
        assertFalse(AlarmScheduler.shouldDisableOneShotWhenNoNext(oneShotAlarm, isActivelyRinging = true))
        assertFalse(AlarmScheduler.shouldDisableOneShotWhenNoNext(quickNapAlarm, isActivelyRinging = true))

        // 响铃结束、超时自动停铃、轻提醒或错过拦截后，允许自动落盘关闭
        assertTrue(AlarmScheduler.shouldDisableOneShotWhenNoNext(oneShotAlarm, isActivelyRinging = false))
        assertTrue(AlarmScheduler.shouldDisableOneShotWhenNoNext(quickNapAlarm, isActivelyRinging = false))

        // 重复闹钟永不因单轮无下次触发而自动禁用
        assertFalse(AlarmScheduler.shouldDisableOneShotWhenNoNext(repeatingAlarm, isActivelyRinging = false))
        assertFalse(AlarmScheduler.shouldDisableOneShotWhenNoNext(repeatingAlarm, isActivelyRinging = true))
    }

    @Test
    fun resolveToggleDecision_stopsActiveOneShotEvenIfToggleRequestsTrue() {
        // 正常场景：单次闹钟响铃期间开关保持 ON，用户点击关闭 -> 停铃并关闭
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DISABLE,
            AlarmCoordinator.resolveToggleDecision(oneShotAlarm, requestedEnabled = false, isActivelyRinging = true),
        )

        // 兜底场景：即便异常状态下开关显示为 OFF 被用户点击开启，也优先停铃且绝不误排次日
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DISABLE,
            AlarmCoordinator.resolveToggleDecision(oneShotAlarm, requestedEnabled = true, isActivelyRinging = true),
        )

        // 快捷小睡在响铃期间被拨动开关 -> 停铃并按 autoDeleteAfterDismiss 语义清理
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DELETE,
            AlarmCoordinator.resolveToggleDecision(quickNapAlarm, requestedEnabled = false, isActivelyRinging = true),
        )
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DELETE,
            AlarmCoordinator.resolveToggleDecision(quickNapAlarm, requestedEnabled = true, isActivelyRinging = true),
        )
    }

    @Test
    fun resolveToggleDecision_handlesRepeatingAndIdleAlarms() {
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DISABLE,
            AlarmCoordinator.resolveToggleDecision(repeatingAlarm, requestedEnabled = false, isActivelyRinging = true),
        )
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_ENABLE,
            AlarmCoordinator.resolveToggleDecision(repeatingAlarm, requestedEnabled = true, isActivelyRinging = true),
        )
        assertEquals(
            AlarmCoordinator.ToggleDecision.NORMAL_TOGGLE,
            AlarmCoordinator.resolveToggleDecision(oneShotAlarm, requestedEnabled = true, isActivelyRinging = false),
        )
        assertEquals(
            AlarmCoordinator.ToggleDecision.NORMAL_TOGGLE,
            AlarmCoordinator.resolveToggleDecision(oneShotAlarm, requestedEnabled = false, isActivelyRinging = false),
        )
        // 未响铃时关闭快捷小睡开关同样直接删除，杜绝残留僵尸数据
        assertEquals(
            AlarmCoordinator.ToggleDecision.STOP_AND_DELETE,
            AlarmCoordinator.resolveToggleDecision(quickNapAlarm, requestedEnabled = false, isActivelyRinging = false),
        )
    }
}
