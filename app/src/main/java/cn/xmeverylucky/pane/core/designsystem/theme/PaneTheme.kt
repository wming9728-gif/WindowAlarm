package cn.xmeverylucky.pane.core.designsystem.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed

object PaneTheme {
    val extendedColors: PaneExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPaneExtendedColors.current
}

/** 亮暗模式下统一的卡片基础填充色（基于 M3 surfaceContainer 角色） */
val ColorScheme.paneCardFill: Color
    @Composable
    @ReadOnlyComposable
    get() = if (LocalPaneExtendedColors.current.isDark) surfaceContainerHigh else surfaceContainerLowest

/** 亮暗模式下统一的微妙边框色 */
val ColorScheme.paneOutlineHairline: Color
    @Composable
    @ReadOnlyComposable
    get() = outlineVariant.copy(alpha = if (LocalPaneExtendedColors.current.isDark) 0.42f else 0.55f)

/** 亮暗模式下统一的柔和阴影色 */
val ColorScheme.paneShadowColor: Color
    @Composable
    @ReadOnlyComposable
    get() = Color.Black.copy(alpha = if (LocalPaneExtendedColors.current.isDark) 0.36f else 0.08f)

@Composable
fun PaneTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themeSeed: ThemeSeed = ThemeSeed.DYNAMIC,
    followSystemFont: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = remember(context, themeSeed, darkTheme) {
        resolvePaneColorScheme(context, themeSeed, darkTheme)
    }
    val extendedColors = if (darkTheme) DarkPaneExtendedColors else LightPaneExtendedColors
    val typography = if (followSystemFont) SystemTypography else OutfitTypography
    val view = LocalView.current
    val pageBackground = colorScheme.surfaceContainerLow

    DisposableEffect(view, darkTheme, pageBackground) {
        val activity = view.context.findActivity() ?: return@DisposableEffect onDispose {}
        activity.window.setBackgroundDrawable(ColorDrawable(pageBackground.toArgb()))
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val lightStatus = controller.isAppearanceLightStatusBars
        val lightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = !darkTheme
        controller.isAppearanceLightNavigationBars = !darkTheme
        onDispose {
            controller.isAppearanceLightStatusBars = lightStatus
            controller.isAppearanceLightNavigationBars = lightNav
        }
    }

    CompositionLocalProvider(
        LocalPaneExtendedColors provides extendedColors,
        LocalFollowSystemFont provides followSystemFont,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography) {
            CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface, content = content)
        }
    }
}

fun applyPaneWindowBackground(activity: Activity, themeMode: ThemeMode) {
    val systemDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val color = if (dark) IndigoDarkColorScheme.surfaceContainerLow else IndigoLightColorScheme.surfaceContainerLow
    activity.window.setBackgroundDrawable(ColorDrawable(color.toArgb()))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
