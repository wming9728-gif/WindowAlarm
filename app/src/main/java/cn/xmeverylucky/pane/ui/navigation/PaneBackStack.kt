package cn.xmeverylucky.pane.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import cn.xmeverylucky.pane.domain.HabitType

/**
 * 主界面显式类型安全路由定义。
 */
sealed interface PaneRoute {
    data object AlarmList : PaneRoute
    data object WorldClock : PaneRoute
    data object Habit : PaneRoute
    data object Timer : PaneRoute
    data object HomeLayoutEditor : PaneRoute
    data object Settings : PaneRoute
    data object SettingsAppearance : PaneRoute
    data object SettingsRinging : PaneRoute
    data object SettingsZone : PaneRoute
    data object SettingsGuides : PaneRoute
    data object About : PaneRoute
    data object ReliabilityGuide : PaneRoute
    data object LockScreenTest : PaneRoute
    data object ReplayOnboarding : PaneRoute
    data class CreateAlarm(val presetHabit: HabitType = HabitType.NONE) : PaneRoute
    data class EditAlarm(val alarmId: Long) : PaneRoute
}

/**
 * 轻量显式回退栈，支持防重复入栈与配置变更/进程重建恢复。
 */
class PaneBackStack(initial: List<PaneRoute> = listOf(PaneRoute.AlarmList)) {

    private var stack by mutableStateOf(
        initial.ifEmpty { listOf(PaneRoute.AlarmList) },
    )

    val current: PaneRoute
        get() = stack.last()

    val canPop: Boolean
        get() = stack.size > 1

    fun push(route: PaneRoute) {
        if (stack.lastOrNull() == route) return
        stack = stack + route
    }

    fun pop(): Boolean {
        if (stack.size <= 1) return false
        stack = stack.dropLast(1)
        return true
    }

    fun resetToRoot() {
        stack = listOf(PaneRoute.AlarmList)
    }

    internal fun encode(): ArrayList<String> = ArrayList(stack.map(::encodeRoute))

    companion object {
        val Saver: Saver<PaneBackStack, ArrayList<String>> = Saver(
            save = { it.encode() },
            restore = { saved ->
                val decoded = saved.mapNotNull(::decodeRoute)
                PaneBackStack(decoded)
            },
        )

        internal fun encodeRoute(route: PaneRoute): String = when (route) {
            PaneRoute.AlarmList -> "list"
            PaneRoute.WorldClock -> "world_clock"
            PaneRoute.Habit -> "habit"
            PaneRoute.Timer -> "timer"
            PaneRoute.HomeLayoutEditor -> "home_layout"
            PaneRoute.Settings -> "settings"
            PaneRoute.SettingsAppearance -> "settings_appearance"
            PaneRoute.SettingsRinging -> "settings_ringing"
            PaneRoute.SettingsZone -> "settings_zone"
            PaneRoute.SettingsGuides -> "settings_guides"
            PaneRoute.About -> "about"
            PaneRoute.ReliabilityGuide -> "reliability"
            PaneRoute.LockScreenTest -> "lock_test"
            PaneRoute.ReplayOnboarding -> "onboarding"
            is PaneRoute.CreateAlarm -> "create:${route.presetHabit.name}"
            is PaneRoute.EditAlarm -> "edit:${route.alarmId}"
        }

        internal fun decodeRoute(raw: String): PaneRoute? = when {
            raw == "list" -> PaneRoute.AlarmList
            raw == "world_clock" -> PaneRoute.WorldClock
            raw == "habit" -> PaneRoute.Habit
            raw == "timer" -> PaneRoute.Timer
            raw == "home_layout" -> PaneRoute.HomeLayoutEditor
            raw == "settings" -> PaneRoute.Settings
            raw == "settings_appearance" -> PaneRoute.SettingsAppearance
            raw == "settings_ringing" -> PaneRoute.SettingsRinging
            raw == "settings_zone" -> PaneRoute.SettingsZone
            raw == "settings_guides" -> PaneRoute.SettingsGuides
            raw == "about" -> PaneRoute.About
            raw == "reliability" -> PaneRoute.ReliabilityGuide
            raw == "lock_test" -> PaneRoute.LockScreenTest
            raw == "onboarding" -> PaneRoute.ReplayOnboarding
            raw.startsWith("create:") -> {
                val habit = runCatching { HabitType.valueOf(raw.removePrefix("create:")) }
                    .getOrDefault(HabitType.NONE)
                PaneRoute.CreateAlarm(habit)
            }
            raw.startsWith("edit:") -> raw.removePrefix("edit:").toLongOrNull()?.let(PaneRoute::EditAlarm)
            else -> null
        }
    }
}

@Composable
fun rememberPaneBackStack(): PaneBackStack =
    rememberSaveable(saver = PaneBackStack.Saver) { PaneBackStack() }
