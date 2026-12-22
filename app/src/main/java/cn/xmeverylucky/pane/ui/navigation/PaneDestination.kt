package cn.xmeverylucky.pane.ui.navigation

import cn.xmeverylucky.pane.domain.HabitType
import kotlinx.serialization.Serializable

/**
 * Navigation Compose 类型安全路由定义。
 */
sealed interface PaneDestination {
    @Serializable
    data object AlarmList : PaneDestination

    @Serializable
    data object WorldClock : PaneDestination

    @Serializable
    data object Habit : PaneDestination

    @Serializable
    data object Timer : PaneDestination

    @Serializable
    data object HomeLayoutEditor : PaneDestination

    @Serializable
    data object Settings : PaneDestination

    @Serializable
    data object SettingsAppearance : PaneDestination

    @Serializable
    data object SettingsRinging : PaneDestination

    @Serializable
    data object SettingsZone : PaneDestination

    @Serializable
    data object About : PaneDestination

    @Serializable
    data object ReliabilityGuide : PaneDestination

    @Serializable
    data object LockScreenTest : PaneDestination

    @Serializable
    data class CreateAlarm(val presetHabitName: String = HabitType.NONE.name) : PaneDestination {
        val presetHabit: HabitType
            get() = HabitType.entries.firstOrNull { it.name == presetHabitName } ?: HabitType.NONE
    }

    @Serializable
    data class EditAlarm(val alarmId: Long) : PaneDestination
}
