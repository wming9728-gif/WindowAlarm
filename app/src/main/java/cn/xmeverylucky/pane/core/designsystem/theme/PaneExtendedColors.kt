package cn.xmeverylucky.pane.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 仅承载 Material 3 ColorScheme 未覆盖的业务扩展语义色（习惯主题色与状态提示色）。
 */
@Immutable
data class PaneExtendedColors(
    val isDark: Boolean,
    val water: Color,
    val waterContainer: Color,
    val stand: Color,
    val standContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val success: Color,
    val successContainer: Color,
)

internal val LightPaneExtendedColors = PaneExtendedColors(
    isDark = false,
    water = Color(0xFF1D74E8),
    waterContainer = Color(0xFFE3F0FF),
    stand = Color(0xFFD96412),
    standContainer = Color(0xFFFFEFE3),
    warning = Color(0xFF6B3420),
    warningContainer = Color(0xFFFFECE2),
    success = Color(0xFF146C35),
    successContainer = Color(0xFFDDF5E4),
)

internal val DarkPaneExtendedColors = PaneExtendedColors(
    isDark = true,
    water = Color(0xFF6EB5FF),
    waterContainer = Color(0xFF162C46),
    stand = Color(0xFFFFA057),
    standContainer = Color(0xFF382313),
    warning = Color(0xFFFFCDB4),
    warningContainer = Color(0xFF3B2418),
    success = Color(0xFF8BE5A8),
    successContainer = Color(0xFF143524),
)

val LocalPaneExtendedColors = staticCompositionLocalOf { LightPaneExtendedColors }
