package cn.xmeverylucky.pane.ui.navigation

import cn.xmeverylucky.pane.domain.HabitType
import org.junit.Assert.assertEquals
import org.junit.Test

class PaneDestinationTest {

    @Test
    fun createAlarmResolvesValidPresetHabit() {
        val dest = PaneDestination.CreateAlarm(HabitType.WATER.name)
        assertEquals(HabitType.WATER, dest.presetHabit)
    }

    @Test
    fun createAlarmFallsBackToNoneForUnknownHabit() {
        val dest = PaneDestination.CreateAlarm("UNKNOWN_HABIT")
        assertEquals(HabitType.NONE, dest.presetHabit)
    }

    @Test
    fun editAlarmPreservesId() {
        val dest = PaneDestination.EditAlarm(42L)
        assertEquals(42L, dest.alarmId)
    }
}
