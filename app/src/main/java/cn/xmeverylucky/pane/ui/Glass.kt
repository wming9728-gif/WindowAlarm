package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val baseTop: Color,
    val baseBottom: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val waterBlue: Color,
    val waterTint: Color,
    val standOrange: Color,
    val standTint: Color,
    val switchOn: Color,
    val switchOff: Color,
    val danger: Color,
    val surfaceBase: Color,
    val fill: Color,
    val fillSoft: Color,
    val fillSubtle: Color,
    val cardBorder: Color,
    val cardSheen: Color,
    val buttonFill: Color,
    val buttonBorder: Color,
    val inputFill: Color,
    val segmentTrack: Color,
    val segmentActive: Color,
    val shadow: Color,
    val rim: Color,
    val divider: Color,
    val chip: Color,
    val track: Color,
    val warningFill: Color,
    val warningInk: Color,
    val warningAction: Color,
    val successFill: Color,
    val successInk: Color,
    val chartIdle: Color,
    val chartEmpty: Color,
    val homeCardOnFill: Color,
    val homeCardOffFill: Color,
    val layoutRowFill: Color,
    val homeIconTint: Color,
    val homeFabFill: Color,
    val homeFabIcon: Color,
    val homeSwitchOn: Color,
    val homeSwitchOff: Color,
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    baseTop = Color(0xFFF0F2F5),
    baseBottom = Color(0xFFE7E9EF),
    ink = Color(0xFF18181B),
    inkSoft = Color(0xFF52525B),
    inkMuted = Color(0xFF8E8E98),
    accent = Color(0xFF18181B),
    onAccent = Color.White,
    waterBlue = Color(0xFF2B8EFF),
    waterTint = Color(0xFFE6F2FF),
    standOrange = Color(0xFFF97316),
    standTint = Color(0xFFFFF1E6),
    switchOn = Color(0xFF4B4E55),
    switchOff = Color(0xFFD4D7E0),
    danger = Color(0xFFB3261E),
    surfaceBase = Color.White,
    fill = Color.White.copy(alpha = 0.66f),
    fillSoft = Color.White.copy(alpha = 0.36f),
    fillSubtle = Color.White.copy(alpha = 0.28f),
    cardBorder = Color.White.copy(alpha = 0.82f),
    cardSheen = Color.White.copy(alpha = 0.45f),
    buttonFill = Color.White.copy(alpha = 0.80f),
    buttonBorder = Color.White.copy(alpha = 0.88f),
    inputFill = Color.White.copy(alpha = 0.45f),
    segmentTrack = Color(0xFF18181B).copy(alpha = 0.07f),
    segmentActive = Color.White,
    shadow = Color(0xFF0F172A).copy(alpha = 0.08f),
    rim = Color(0xFF0F172A).copy(alpha = 0.07f),
    divider = Color(0xFF0F172A).copy(alpha = 0.07f),
    chip = Color.White.copy(alpha = 0.76f),
    track = Color(0xFF0F172A).copy(alpha = 0.12f),
    warningFill = Color(0x59FFECE2),
    warningInk = Color(0xFF6B3420),
    warningAction = Color(0xFF8A3A1E),
    successFill = Color(0x2634C759),
    successInk = Color(0xFF1F7A3E),
    chartIdle = Color(0xFFBFC4CE),
    chartEmpty = Color(0xFFDCE1E9),
    homeCardOnFill = Color.White.copy(alpha = 0.88f),
    homeCardOffFill = Color(0xFFF2F3F6).copy(alpha = 0.72f),
    layoutRowFill = Color.White.copy(alpha = 0.86f),
    homeIconTint = Color(0xFF30343B),
    homeFabFill = Color(0xFF30343B),
    homeFabIcon = Color.White,
    homeSwitchOn = Color(0xFF4B4E55),
    homeSwitchOff = Color(0xFFD4D7E0),
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    baseTop = Color(0xFF0A0F1A),
    baseBottom = Color(0xFF131C2E),
    ink = Color(0xFFF3F6FC),
    inkSoft = Color(0xFFA2ACC0),
    inkMuted = Color(0xFF6B758A),
    accent = Color(0xFFE9EFF8),
    onAccent = Color(0xFF0E1420),
    waterBlue = Color(0xFF4DA3FF),
    waterTint = Color(0xFF152942),
    standOrange = Color(0xFFFF8A3D),
    standTint = Color(0xFF332114),
    switchOn = Color(0xFF7B879E),
    switchOff = Color(0xFF2B364B),
    danger = Color(0xFFFF6B63),
    surfaceBase = Color(0xFF1A2438),
    fill = Color(0xFF1B253A).copy(alpha = 0.72f),
    fillSoft = Color(0xFF1A2438).copy(alpha = 0.50f),
    fillSubtle = Color(0xFF1A2438).copy(alpha = 0.36f),
    cardBorder = Color(0xFFD6E2F7).copy(alpha = 0.16f),
    cardSheen = Color(0xFFD6E2F7).copy(alpha = 0.10f),
    buttonFill = Color(0xFF202C44).copy(alpha = 0.84f),
    buttonBorder = Color(0xFFD6E2F7).copy(alpha = 0.18f),
    inputFill = Color(0xFF1B263B).copy(alpha = 0.74f),
    segmentTrack = Color(0xFF0D1422).copy(alpha = 0.65f),
    segmentActive = Color(0xFF2A3852),
    shadow = Color.Black.copy(alpha = 0.36f),
    rim = Color(0xFFD6E2F7).copy(alpha = 0.14f),
    divider = Color(0xFFD6E2F7).copy(alpha = 0.10f),
    chip = Color(0xFF24314A).copy(alpha = 0.84f),
    track = Color(0xFFD6E2F7).copy(alpha = 0.18f),
    warningFill = Color(0xFF3A2419).copy(alpha = 0.78f),
    warningInk = Color(0xFFFFC29E),
    warningAction = Color(0xFFFF9B6A),
    successFill = Color(0xFF143522).copy(alpha = 0.78f),
    successInk = Color(0xFF7BE39A),
    chartIdle = Color(0xFF475570),
    chartEmpty = Color(0xFF222C40),
    homeCardOnFill = Color(0xFF1B253A).copy(alpha = 0.76f),
    homeCardOffFill = Color(0xFF16202F).copy(alpha = 0.64f),
    layoutRowFill = Color(0xFF1D283E).copy(alpha = 0.72f),
    homeIconTint = Color(0xFFE3E9F5),
    homeFabFill = Color(0xFFE9EFF8),
    homeFabIcon = Color(0xFF0E1420),
    homeSwitchOn = Color(0xFF7B879E),
    homeSwitchOff = Color(0xFF2B364B),
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }
val LocalFollowSystemFont = staticCompositionLocalOf { false }

object Glass {
    val IsDark: Boolean @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.isDark
    val BaseTop: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.baseTop
    val BaseBottom: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.baseBottom
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.ink
    val InkSoft: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.inkSoft
    val InkMuted: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.inkMuted
    val Accent: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.accent
    val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.onAccent
    val WaterBlue: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.waterBlue
    val WaterTint: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.waterTint
    val StandOrange: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.standOrange
    val StandTint: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.standTint
    val SwitchOn: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.switchOn
    val SwitchOff: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.switchOff
    val Danger: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.danger
    val SurfaceBase: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.surfaceBase
    val Fill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.fill
    val FillSoft: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.fillSoft
    val FillSubtle: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.fillSubtle
    val CardBorder: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.cardBorder
    val ButtonFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.buttonFill
    val InputFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.inputFill
    val SegmentTrack: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.segmentTrack
    val SegmentActive: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.segmentActive
    val Shadow: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.shadow
    val Rim: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.rim
    val Divider: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.divider
    val Chip: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.chip
    val Track: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.track
    val WarningFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.warningFill
    val WarningInk: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.warningInk
    val WarningAction: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.warningAction
    val SuccessFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.successFill
    val SuccessInk: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.successInk
    val ChartIdle: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.chartIdle
    val ChartEmpty: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.chartEmpty
    val HomeCardOnFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeCardOnFill
    val HomeCardOffFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeCardOffFill
    val LayoutRowFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.layoutRowFill
    val HomeIconTint: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeIconTint
    val HomeFabFill: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeFabFill
    val HomeFabIcon: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeFabIcon
    val HomeSwitchOn: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeSwitchOn
    val HomeSwitchOff: Color @Composable @ReadOnlyComposable get() = LocalGlassPalette.current.homeSwitchOff
}

@OptIn(ExperimentalTextApi::class)
private fun outfit(weight: FontWeight) =
    Font(R.font.outfit, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Outfit = FontFamily(
    outfit(FontWeight.ExtraLight),
    outfit(FontWeight.Light),
    outfit(FontWeight.Normal),
    outfit(FontWeight.SemiBold),
)

private val BaseClockStyle = TextStyle(
    fontFamily = Outfit,
    letterSpacing = (-0.02).em,
    fontFeatureSettings = "tnum",
)

@Composable
@ReadOnlyComposable
fun clockStyle(size: TextUnit, weight: FontWeight = FontWeight.ExtraLight): TextStyle {
    val followSystem = LocalFollowSystemFont.current
    return BaseClockStyle.copy(
        fontFamily = if (followSystem) FontFamily.Default else Outfit,
        fontWeight = weight,
        fontSize = size,
        lineHeight = size * 1.1f,
    )
}

private fun paneTypography(fontFamily: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily),
    )
}

private val GoogleFontTypography = paneTypography(Outfit)
private val SystemFontTypography = paneTypography(FontFamily.Default)

private val IndigoLightColorScheme = lightColorScheme(
    primary = Color(0xFF3959A8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9E2FF),
    onPrimaryContainer = Color(0xFF001945),
    secondary = Color(0xFF565E71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF131C2B),
    tertiary = Color(0xFF705575),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFAD8FD),
    onTertiaryContainer = Color(0xFF28132E),
    background = Color(0xFFF4F6FB),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF8F9FD),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F5FA),
    surfaceContainer = Color(0xFFECEEF5),
    surfaceContainerHigh = Color(0xFFE6E9F2),
    surfaceContainerHighest = Color(0xFFDFE3EE),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val IndigoDarkColorScheme = darkColorScheme(
    primary = Color(0xFFB0C6FF),
    onPrimary = Color(0xFF002D6F),
    primaryContainer = Color(0xFF1F418E),
    onPrimaryContainer = Color(0xFFD9E2FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283041),
    secondaryContainer = Color(0xFF3E4759),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFDDBCE0),
    onTertiary = Color(0xFF3F2844),
    tertiaryContainer = Color(0xFF573E5C),
    onTertiaryContainer = Color(0xFFFAD8FD),
    background = Color(0xFF101318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF101318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF44474F),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0B0E13),
    surfaceContainerLow = Color(0xFF14171E),
    surfaceContainer = Color(0xFF1B1F27),
    surfaceContainerHigh = Color(0xFF242933),
    surfaceContainerHighest = Color(0xFF2F3542),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val TerracottaLightColorScheme = lightColorScheme(
    primary = Color(0xFF9A452A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBD0),
    onPrimaryContainer = Color(0xFF3A0B00),
    secondary = Color(0xFF77574D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDBD0),
    onSecondaryContainer = Color(0xFF2C160E),
    tertiary = Color(0xFF6B5E2F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF4E2A7),
    onTertiaryContainer = Color(0xFF231B00),
    background = Color(0xFFFAF5F2),
    onBackground = Color(0xFF221A17),
    surface = Color(0xFFFFF8F6),
    onSurface = Color(0xFF221A17),
    surfaceVariant = Color(0xFFF4DED7),
    onSurfaceVariant = Color(0xFF53433E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF3EF),
    surfaceContainer = Color(0xFFF4EAE5),
    surfaceContainerHigh = Color(0xFFEEE3DD),
    surfaceContainerHighest = Color(0xFFE7DBD5),
    outline = Color(0xFF85736E),
    outlineVariant = Color(0xFFD7C2BB),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val TerracottaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFFB59E),
    onPrimary = Color(0xFF5C1903),
    primaryContainer = Color(0xFF7B2F16),
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = Color(0xFFE7BDB0),
    onSecondary = Color(0xFF442A22),
    secondaryContainer = Color(0xFF5D4037),
    onSecondaryContainer = Color(0xFFFFDBD0),
    tertiary = Color(0xFFD7C68D),
    onTertiary = Color(0xFF3A3005),
    tertiaryContainer = Color(0xFF52461A),
    onTertiaryContainer = Color(0xFFF4E2A7),
    background = Color(0xFF16110F),
    onBackground = Color(0xFFF0DFDA),
    surface = Color(0xFF16110F),
    onSurface = Color(0xFFF0DFDA),
    surfaceVariant = Color(0xFF53433E),
    onSurfaceVariant = Color(0xFFD7C2BB),
    surfaceContainerLowest = Color(0xFF100C0A),
    surfaceContainerLow = Color(0xFF1B1513),
    surfaceContainer = Color(0xFF231C19),
    surfaceContainerHigh = Color(0xFF2D2522),
    surfaceContainerHighest = Color(0xFF382F2C),
    outline = Color(0xFFA08D87),
    outlineVariant = Color(0xFF53433E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val SageLightColorScheme = lightColorScheme(
    primary = Color(0xFF2F6947),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3F1C5),
    onPrimaryContainer = Color(0xFF00210E),
    secondary = Color(0xFF4F6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D5),
    onSecondaryContainer = Color(0xFF0D1F14),
    tertiary = Color(0xFF3B6470),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEAF7),
    onTertiaryContainer = Color(0xFF001F27),
    background = Color(0xFFF3F7F3),
    onBackground = Color(0xFF181D19),
    surface = Color(0xFFF6FAF6),
    onSurface = Color(0xFF181D19),
    surfaceVariant = Color(0xFFDDE5DC),
    onSurfaceVariant = Color(0xFF414942),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6F1),
    surfaceContainer = Color(0xFFEAEFEA),
    surfaceContainerHigh = Color(0xFFE3E9E3),
    surfaceContainerHighest = Color(0xFFDCE3DC),
    outline = Color(0xFF717971),
    outlineVariant = Color(0xFFC1C9C0),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val SageDarkColorScheme = darkColorScheme(
    primary = Color(0xFF98D4AA),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF155131),
    onPrimaryContainer = Color(0xFFB3F1C5),
    secondary = Color(0xFFB6CCB9),
    onSecondary = Color(0xFF223527),
    secondaryContainer = Color(0xFF384B3D),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA3CDDB),
    onTertiary = Color(0xFF033641),
    tertiaryContainer = Color(0xFF214C58),
    onTertiaryContainer = Color(0xFFBEEAF7),
    background = Color(0xFF101511),
    onBackground = Color(0xFFDFE4DE),
    surface = Color(0xFF101511),
    onSurface = Color(0xFFDFE4DE),
    surfaceVariant = Color(0xFF414942),
    onSurfaceVariant = Color(0xFFC1C9C0),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF141A15),
    surfaceContainer = Color(0xFF1B221D),
    surfaceContainerHigh = Color(0xFF242C26),
    surfaceContainerHighest = Color(0xFF2F3731),
    outline = Color(0xFF8B938B),
    outlineVariant = Color(0xFF414942),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val GraphiteLightColorScheme = lightColorScheme(
    primary = Color(0xFF3E4450),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE2EC),
    onPrimaryContainer = Color(0xFF161A22),
    secondary = Color(0xFF585E69),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E4EC),
    onSecondaryContainer = Color(0xFF181C23),
    tertiary = Color(0xFF5D5B6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4E0F2),
    onTertiaryContainer = Color(0xFF1A1826),
    background = Color(0xFFF3F4F6),
    onBackground = Color(0xFF181A1E),
    surface = Color(0xFFF8F9FA),
    onSurface = Color(0xFF181A1E),
    surfaceVariant = Color(0xFFE2E4E9),
    onSurfaceVariant = Color(0xFF454952),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F4F7),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE5E8EE),
    surfaceContainerHighest = Color(0xFFDDE1E8),
    outline = Color(0xFF747882),
    outlineVariant = Color(0xFFC5C9D2),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
)

private val GraphiteDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC2C8D6),
    onPrimary = Color(0xFF212630),
    primaryContainer = Color(0xFF373D4A),
    onPrimaryContainer = Color(0xFFE2E7F2),
    secondary = Color(0xFFBEC3CF),
    onSecondary = Color(0xFF272C36),
    secondaryContainer = Color(0xFF3D424D),
    onSecondaryContainer = Color(0xFFE0E4EC),
    tertiary = Color(0xFFC7C3D6),
    onTertiary = Color(0xFF2F2D3C),
    tertiaryContainer = Color(0xFF454353),
    onTertiaryContainer = Color(0xFFE4E0F2),
    background = Color(0xFF111316),
    onBackground = Color(0xFFE3E5E9),
    surface = Color(0xFF111316),
    onSurface = Color(0xFFE3E5E9),
    surfaceVariant = Color(0xFF454952),
    onSurfaceVariant = Color(0xFFC5C9D2),
    surfaceContainerLowest = Color(0xFF0C0D10),
    surfaceContainerLow = Color(0xFF16181C),
    surfaceContainer = Color(0xFF1D2026),
    surfaceContainerHigh = Color(0xFF262A32),
    surfaceContainerHighest = Color(0xFF313640),
    outline = Color(0xFF8E929C),
    outlineVariant = Color(0xFF454952),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private fun resolveColorScheme(
    context: Context,
    seed: ThemeSeed,
    darkTheme: Boolean,
): ColorScheme = when (seed) {
    ThemeSeed.DYNAMIC -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
        }
    }
    ThemeSeed.INDIGO -> if (darkTheme) IndigoDarkColorScheme else IndigoLightColorScheme
    ThemeSeed.TERRACOTTA -> if (darkTheme) TerracottaDarkColorScheme else TerracottaLightColorScheme
    ThemeSeed.SAGE -> if (darkTheme) SageDarkColorScheme else SageLightColorScheme
    ThemeSeed.GRAPHITE -> if (darkTheme) GraphiteDarkColorScheme else GraphiteLightColorScheme
}

/**
 * 将 Material 3 Expressive 动态/预设 ColorScheme 映射到全站语义调色板，
 * 以实色 Tonal Surface 分层取代全屏模糊玻璃，回归原生 Android 旗舰质感。
 */
private fun paletteFromColorScheme(scheme: ColorScheme, isDark: Boolean): GlassPalette {
    val bg = scheme.surfaceContainerLow
    val cardOn = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val cardOff = if (isDark) scheme.surfaceContainer else scheme.surfaceContainer
    return GlassPalette(
        isDark = isDark,
        baseTop = bg,
        baseBottom = bg,
        ink = scheme.onSurface,
        inkSoft = scheme.onSurfaceVariant,
        inkMuted = scheme.onSurfaceVariant.copy(alpha = if (isDark) 0.65f else 0.72f),
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        waterBlue = if (isDark) Color(0xFF6EB5FF) else Color(0xFF1D74E8),
        waterTint = if (isDark) Color(0xFF162C46) else Color(0xFFE3F0FF),
        standOrange = if (isDark) Color(0xFFFFA057) else Color(0xFFD96412),
        standTint = if (isDark) Color(0xFF382313) else Color(0xFFFFEFE3),
        switchOn = scheme.primary,
        switchOff = scheme.surfaceContainerHighest,
        danger = scheme.error,
        surfaceBase = cardOn,
        fill = cardOn,
        fillSoft = scheme.surfaceContainer,
        fillSubtle = scheme.surfaceContainer,
        cardBorder = scheme.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
        cardSheen = Color.Transparent,
        buttonFill = scheme.secondaryContainer,
        buttonBorder = scheme.outlineVariant.copy(alpha = if (isDark) 0.40f else 0.50f),
        inputFill = scheme.surfaceContainerHigh,
        segmentTrack = scheme.surfaceContainerHigh,
        segmentActive = if (isDark) scheme.secondaryContainer else scheme.surfaceContainerLowest,
        shadow = Color.Black.copy(alpha = if (isDark) 0.36f else 0.08f),
        rim = scheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.60f),
        divider = scheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.48f),
        chip = scheme.secondaryContainer.copy(alpha = if (isDark) 0.72f else 0.65f),
        track = scheme.surfaceContainerHighest,
        warningFill = if (isDark) Color(0xFF3B2418) else Color(0xFFFFECE2),
        warningInk = if (isDark) Color(0xFFFFCDB4) else Color(0xFF6B3420),
        warningAction = if (isDark) Color(0xFFFFB48A) else Color(0xFF9A3D1F),
        successFill = if (isDark) Color(0xFF143524) else Color(0xFFDDF5E4),
        successInk = if (isDark) Color(0xFF8BE5A8) else Color(0xFF146C35),
        chartIdle = scheme.outlineVariant,
        chartEmpty = scheme.surfaceContainerHighest,
        homeCardOnFill = cardOn,
        homeCardOffFill = cardOff,
        layoutRowFill = cardOn,
        homeIconTint = scheme.onSurfaceVariant,
        homeFabFill = scheme.primaryContainer,
        homeFabIcon = scheme.onPrimaryContainer,
        homeSwitchOn = scheme.primary,
        homeSwitchOff = scheme.surfaceContainerHighest,
    )
}

@Composable
fun GlassTheme(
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
        resolveColorScheme(context, themeSeed, darkTheme)
    }
    val palette = remember(colorScheme, darkTheme) {
        paletteFromColorScheme(colorScheme, darkTheme)
    }
    val typography = if (followSystemFont) SystemFontTypography else GoogleFontTypography
    val view = LocalView.current
    DisposableEffect(view, darkTheme, palette.baseTop) {
        val activity = view.context.findActivity() ?: return@DisposableEffect onDispose {}
        activity.window.setBackgroundDrawable(ColorDrawable(palette.baseTop.toArgb()))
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
        LocalGlassPalette provides palette,
        LocalFollowSystemFont provides followSystemFont,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = typography) {
            CompositionLocalProvider(LocalContentColor provides palette.ink, content = content)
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
    val color = if (dark) DarkGlassPalette.baseTop else LightGlassPalette.baseTop
    activity.window.setBackgroundDrawable(ColorDrawable(color.toArgb()))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class Glow(val color: Color, val alpha: Float, val x: Float, val y: Float, val radius: Dp, val blur: Dp)

private val LightListGlows = listOf(
    Glow(Color(0xFFFFFFFF), 0.75f, x = 0.14f, y = 0.10f, radius = 190.dp, blur = 80.dp),
    Glow(Color(0xFFF0F2F6), 0.70f, x = 0.90f, y = 0.44f, radius = 175.dp, blur = 75.dp),
    Glow(Color(0xFFE9ECF2), 0.45f, x = 0.20f, y = 0.90f, radius = 185.dp, blur = 85.dp),
)

private val DarkListGlows = listOf(
    Glow(Color(0xFF1C355E), 0.56f, x = 0.14f, y = 0.10f, radius = 195.dp, blur = 85.dp),
    Glow(Color(0xFF242D52), 0.50f, x = 0.90f, y = 0.44f, radius = 180.dp, blur = 80.dp),
    Glow(Color(0xFF152A47), 0.52f, x = 0.20f, y = 0.90f, radius = 190.dp, blur = 90.dp),
)

private val LightEditGlows = listOf(
    Glow(Color(0xFFFFFFFF), 0.72f, x = 0.88f, y = 0.08f, radius = 190.dp, blur = 80.dp),
    Glow(Color(0xFFF0F2F6), 0.68f, x = 0.08f, y = 0.42f, radius = 175.dp, blur = 75.dp),
    Glow(Color(0xFFECEFF4), 0.50f, x = 0.90f, y = 0.76f, radius = 180.dp, blur = 85.dp),
    Glow(Color(0xFFE9ECF2), 0.42f, x = 0.16f, y = 0.98f, radius = 170.dp, blur = 85.dp),
)

private val DarkEditGlows = listOf(
    Glow(Color(0xFF1D355C), 0.54f, x = 0.88f, y = 0.08f, radius = 195.dp, blur = 85.dp),
    Glow(Color(0xFF252E52), 0.48f, x = 0.08f, y = 0.42f, radius = 180.dp, blur = 80.dp),
    Glow(Color(0xFF1B3054), 0.46f, x = 0.90f, y = 0.76f, radius = 185.dp, blur = 85.dp),
    Glow(Color(0xFF152946), 0.48f, x = 0.16f, y = 0.98f, radius = 175.dp, blur = 85.dp),
)

val ListGlows: List<Glow>
    @Composable @ReadOnlyComposable
    get() = if (Glass.IsDark) DarkListGlows else LightListGlows

val EditGlows: List<Glow>
    @Composable @ReadOnlyComposable
    get() = if (Glass.IsDark) DarkEditGlows else LightEditGlows

private val GLOW_EDGE = listOf(-2f to 0.98f, -1f to 0.84f, 0f to 0.5f, 1f to 0.16f, 2f to 0.02f, 2.5f to 0f)

@Composable
fun Modifier.glassBackground(glows: List<Glow>): Modifier {
    val bg = Glass.BaseTop
    return background(bg)
}

fun Modifier.fadeTopEdge(enabled: Boolean = true, height: Dp = 16.dp): Modifier =
    if (!enabled) {
        this
    } else {
        graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
            drawContent()
            val h = height.toPx()
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Black.copy(alpha = 0.2f),
                    1f to Color.Black,
                    startY = 0f,
                    endY = h,
                ),
                size = Size(size.width, h),
                blendMode = BlendMode.DstIn,
            )
        }
    }

val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop> { emptyBackdrop() }

@Composable
fun GlassDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(Glass.Divider),
    )
}

fun cardShape(radius: Dp = 28.dp) = RoundedRectangle(radius)

val PillShape = Capsule(RoundedCornerStyle.Circular)

private fun DrawScope.drawGlassSurface(fill: Color, sheen: Color) {
    val topAlpha = (fill.alpha * 1.24f).coerceAtMost(0.92f)
    val bottomAlpha = (fill.alpha * 0.92f).coerceAtMost(0.84f)
    drawRect(
        Brush.verticalGradient(
            listOf(fill.copy(alpha = topAlpha), fill.copy(alpha = bottomAlpha)),
        ),
    )
    drawRect(
        Brush.linearGradient(
            0f to sheen,
            0.48f to Color.Transparent,
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedRectangle = cardShape(),
    fill: Color = Glass.Fill,
    rim: Float = 1f,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalGlassPalette.current
    val borderColor = palette.cardBorder.copy(alpha = (palette.cardBorder.alpha * rim).coerceIn(0.12f, 0.72f))
    Column(
        modifier
            .shadow(
                elevation = if (palette.isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = palette.shadow,
                spotColor = palette.shadow,
            )
            .clip(shape)
            .background(fill, shape)
            .border(0.75.dp, borderColor, shape)
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
                    onClick != null -> Modifier.clickable(onClick = onClick)
                    else -> Modifier
                },
            )
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/**
 * Material 3 Expressive Tonal 实色卡片容器：
 * 以清晰色阶分层与 0.75 dp 极细描边替代模糊玻璃，兼顾原生 Android 实体质感与 120Hz 满帧性能。
 */
@Composable
fun GlassLightCard(
    modifier: Modifier = Modifier,
    shape: RoundedRectangle = cardShape(22.dp),
    fill: Color = Glass.HomeCardOnFill,
    rim: Float = 0.85f,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.06f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "tonalCardPress",
    )
    val borderColor = palette.cardBorder.copy(alpha = (palette.cardBorder.alpha * rim * 0.80f).coerceIn(0.10f, 0.65f))
    val pressOverlayColor = if (palette.isDark) Color.White else Color.Black

    Column(
        modifier
            .clip(shape)
            .background(fill, shape)
            .drawWithContent {
                drawContent()
                if (pressAlpha > 0f) {
                    drawRect(pressOverlayColor.copy(alpha = pressAlpha))
                }
            }
            .border(0.75.dp, borderColor, shape)
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick ?: {},
                        onLongClick = onLongClick,
                    )
                    onClick != null -> Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                    else -> Modifier
                },
            )
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/**
 * 统一极简二级页顶栏（最小高 56 dp）：左返回箭头（48 × 48 dp 触控区），居中 20 sp SemiBold 标题，右侧可选操作区。
 */
@Composable
fun PaneSubTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val backA11y = stringResource(R.string.edit_back_a11y)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(72.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .alpha(if (pressed) 0.58f else 1f)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = backA11y,
                        onClick = onBack,
                    )
                    .semantics { contentDescription = backA11y },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GlassIcons.ArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = Glass.HomeIconTint,
                )
            }
        }

        Text(
            text = title,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 76.dp),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (trailing != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(72.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                trailing()
            }
        }
    }
}

/**
 * Material 3 Expressive 悬浮药丸底栏 + 液态色散水珠滑块：
 * 静止时呈现 M3 secondaryContainer 主题胶囊，点击切页或手指左右拖动时膨胀为强色散折射水珠，
 * 并在接近落位时同步平滑归零，兼顾 Android 原生主题色阶与灵动光学质感。
 * tab 顺序：0 = 闹钟，1 = 世界时钟，2 = 习惯，3 = 倒计时。
 */
@Composable
fun PaneLiquidGlassNavBar(
    selectedIndex: Int,
    pageBackdrop: Backdrop,
    isCompact: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalGlassPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dockHeight = if (isCompact) 60.dp else 64.dp
    val dockPadding = 5.dp
    val dockPaddingPx = with(density) { dockPadding.toPx() }
    val tabCount = 4

    val tabs = listOf(
        Triple(GlassIcons.Clock, stringResource(R.string.list_nav_alarms), 0),
        Triple(GlassIcons.WorldClock, stringResource(R.string.list_nav_world_clock_short), 1),
        Triple(GlassIcons.Droplet, stringResource(R.string.list_nav_habits_short), 2),
        Triple(GlassIcons.Hourglass, stringResource(R.string.list_nav_timer_short), 3),
    )

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isSliding by remember { mutableStateOf(false) }
    val indicatorPos = remember { Animatable(selectedIndex.toFloat()) }
    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.toFloat()
        if (!isDragging && kotlin.math.abs(indicatorPos.value - target) > 0.01f) {
            isSliding = true
            try {
                indicatorPos.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = 320f,
                    ),
                ) {
                    if (isSliding && kotlin.math.abs(value - target) < 0.22f) {
                        isSliding = false
                    }
                }
            } finally {
                isSliding = false
            }
        }
    }
    val activeSlot = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
    val lensActive = isDragging || isSliding

    val dropletProgress by animateFloatAsState(
        targetValue = if (lensActive) 1f else 0f,
        animationSpec = if (lensActive) {
            spring(dampingRatio = 0.85f, stiffness = 560f)
        } else {
            spring(dampingRatio = 1f, stiffness = 240f)
        },
        label = "m3DropletProgress",
    )
    val dropletScaleX = 1f + 0.14f * dropletProgress
    val dropletScaleY = 1f + 0.22f * dropletProgress

    fun activateTab(index: Int) {
        if (index != selectedIndex) {
            onSelectTab(index)
        } else {
            scope.launch {
                indicatorPos.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f),
                )
            }
        }
    }

    val dockSurface = if (palette.isDark) {
        scheme.surfaceContainerHigh.copy(alpha = 0.92f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.92f)
    }
    val dockBorder = scheme.outlineVariant.copy(alpha = if (palette.isDark) 0.45f else 0.60f)
    // 静止时为 M3 secondaryContainer 主题胶囊，滑动/拖动时褪为高透色散光学水珠
    val restingPillFill = scheme.secondaryContainer.copy(alpha = (if (palette.isDark) 0.92f else 0.90f) * (1f - dropletProgress))
    val dropletBorder = if (palette.isDark) {
        Color.White.copy(alpha = 0.36f * dropletProgress)
    } else {
        Color.White.copy(alpha = 0.88f * dropletProgress)
    }
    val activeInk = scheme.onSecondaryContainer
    val inactiveInk = scheme.onSurfaceVariant

    val dockLayer = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(dockHeight)
            .onSizeChanged { size ->
                val inner = (size.width - dockPaddingPx * 2f).coerceAtLeast(1f)
                trackWidthPx = inner
            }
            .pointerInput(selectedIndex) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        if (trackWidthPx > 0f) {
                            val slotWidth = trackWidthPx / tabCount
                            val target = ((offset.x - dockPaddingPx) / slotWidth - 0.5f)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { indicatorPos.snapTo(target) }
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (trackWidthPx > 0f) {
                            val slotWidth = trackWidthPx / tabCount
                            val next = (indicatorPos.value + dragAmount / slotWidth)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { indicatorPos.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        val snapped = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                        activateTab(snapped)
                    },
                    onDragCancel = {
                        isDragging = false
                        scope.launch {
                            indicatorPos.animateTo(
                                selectedIndex.toFloat(),
                                spring(dampingRatio = 0.82f, stiffness = 460f),
                            )
                        }
                    },
                )
            },
    ) {
        // 底层：M3 悬浮药丸底座 + 静止态主题胶囊 + 4 项图标文字，供上方色散水珠实时采样折射
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(dockLayer)
                .shadow(
                    elevation = if (palette.isDark) 8.dp else 10.dp,
                    shape = PillShape,
                    ambientColor = palette.shadow,
                    spotColor = palette.shadow,
                )
                .clip(PillShape)
                .background(dockSurface, PillShape)
                .border(0.75.dp, dockBorder, PillShape),
        ) {
            if (trackWidthPx > 0f && restingPillFill.alpha > 0.005f) {
                val slotWidthPx = trackWidthPx / tabCount
                val slotWidthDp = with(density) { slotWidthPx.toDp() }
                val pillHeight = dockHeight - dockPadding * 2
                Box(
                    modifier = Modifier
                        .padding(dockPadding)
                        .offset {
                            IntOffset(x = (indicatorPos.value * slotWidthPx).roundToInt(), y = 0)
                        }
                        .size(width = slotWidthDp, height = pillHeight)
                        .clip(PillShape)
                        .background(restingPillFill, PillShape),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(dockPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { (icon, label, index) ->
                    val isSelected = activeSlot == index
                    val contentTint by animateColorAsState(
                        targetValue = if (isSelected) activeInk else inactiveInk,
                        animationSpec = tween(durationMillis = 160),
                        label = "dockTabTint",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(PillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClickLabel = label,
                                onClick = { activateTab(index) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(21.dp),
                                tint = contentTint,
                            )
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 顶层：滑动/拖动时浮现的强色散液态水珠透镜（不裁剪边界，允许微微膨胀溢出药丸边缘）
        if (trackWidthPx > 0f && dropletProgress > 0.005f) {
            val slotWidthPx = trackWidthPx / tabCount
            val slotWidthDp = with(density) { slotWidthPx.toDp() }
            val dropletHeight = dockHeight - dockPadding * 2
            val lensFactor = dropletProgress * dropletProgress
            Box(
                modifier = Modifier
                    .padding(dockPadding)
                    .offset {
                        IntOffset(x = (indicatorPos.value * slotWidthPx).roundToInt(), y = 0)
                    }
                    .size(width = slotWidthDp, height = dropletHeight)
                    .graphicsLayer {
                        scaleX = dropletScaleX
                        scaleY = dropletScaleY
                    }
                    .drawBackdrop(
                        backdrop = dockLayer,
                        shape = { PillShape },
                        effects = {
                            lens(
                                refractionHeight = (20f * lensFactor).dp.toPx(),
                                refractionAmount = (42f * lensFactor).dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = true,
                            )
                        },
                        highlight = {
                            Highlight(
                                width = 1.4.dp,
                                alpha = (if (palette.isDark) 0.50f else 1f) * dropletProgress,
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = (12f * dropletProgress).dp,
                                color = palette.shadow.copy(alpha = palette.shadow.alpha * dropletProgress),
                            )
                        },
                        onDrawSurface = {
                            drawRect(Color.White.copy(alpha = 0.05f * dropletProgress))
                        },
                    )
                    .border(0.75.dp, dropletBorder, PillShape),
            )
        }
    }
}

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop = LocalGlassBackdrop.current,
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp),
    onClickLabel: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "press",
    )
    val containerColor = tint ?: scheme.secondaryContainer
    val contentColor = when {
        tint == null -> scheme.onSecondaryContainer
        tint == palette.accent || tint == scheme.primary -> scheme.onPrimary
        tint == scheme.primaryContainer -> scheme.onPrimaryContainer
        else -> Color.White
    }
    Row(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (tint != null) 4.dp else 0.dp,
                shape = PillShape,
                ambientColor = palette.shadow,
                spotColor = palette.shadow,
            )
            .clip(PillShape)
            .background(containerColor, PillShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun <T> GlassSegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedRectangle(12.dp))
            .background(Glass.SegmentTrack)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val shape = RoundedRectangle(9.dp)
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .then(if (isSelected) Modifier.shadow(2.dp, shape, spotColor = Glass.Shadow) else Modifier)
                    .clip(shape)
                    .background(if (isSelected) Glass.SegmentActive else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(value) })
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = label,
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color = if (isSelected) Glass.Ink else Glass.InkSoft,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                )
            }
        }
    }
}

/**
 * Material 3 Expressive 实体触感开关：
 * 开启态饱满主题主色轨道 + 大圆钮内嵌主题色对勾；关闭态实色轨道 + 清晰轮廓边框 + 较小圆钮，按压弹性膨胀。
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val trackColor by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = tween(durationMillis = 160),
        label = "m3SwitchTrack",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) Color.Transparent else scheme.outline,
        animationSpec = tween(durationMillis = 160),
        label = "m3SwitchBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.outline,
        animationSpec = tween(durationMillis = 160),
        label = "m3SwitchThumb",
    )
    val thumbSize by animateDpAsState(
        targetValue = when {
            pressed -> 26.dp
            checked -> 24.dp
            else -> 16.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 540f),
        label = "m3SwitchThumbSize",
    )
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 500f),
        label = "m3SwitchPos",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 130),
        label = "m3SwitchCheckAlpha",
    )

    Box(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(
                            value = checked,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Switch,
                            onValueChange = onCheckedChange,
                        )
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(PillShape)
                .background(trackColor, PillShape)
                .then(
                    if (!checked) {
                        Modifier.border(1.5.dp, borderColor, PillShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset {
                        val trackW = 52.dp.toPx()
                        val thumbPx = thumbSize.toPx()
                        val startCenter = 16.dp.toPx()
                        val endCenter = trackW - 16.dp.toPx()
                        val center = startCenter + (endCenter - startCenter) * position
                        IntOffset(x = (center - thumbPx / 2f).roundToInt(), y = 0)
                    }
                    .size(thumbSize)
                    .background(thumbColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (checkAlpha > 0.05f) {
                    Icon(
                        imageVector = GlassIcons.Check,
                        contentDescription = null,
                        modifier = Modifier
                            .size(14.dp)
                            .alpha(checkAlpha),
                        tint = scheme.primary,
                    )
                }
            }
        }
    }
}

/**
 * 首页闹钟专用 Material 3 Expressive 实体开关（与全局设置页完全统一）。
 */
@Composable
fun HomeAlarmSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
) {
    val trackColor = Glass.Track
    val activeColor = Glass.Accent
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        valueRange = valueRange,
        steps = steps,
        thumb = {
            Box(
                Modifier
                    .size(28.dp)
                    .shadow(4.dp, CircleShape)
                    .background(Color.White, CircleShape)
                    .border(0.6.dp, Color.Black.copy(alpha = 0.14f), CircleShape),
            )
        },
        track = { state ->
            val range = state.valueRange
            val fraction = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(trackColor, cornerRadius = radius)
                drawRoundRect(activeColor, size = Size(size.width * fraction, size.height), cornerRadius = radius)
            }
        },
    )
}

object GlassIcons {
    val Globe = strokeIcon(
        "Globe",
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18",
    )
    val ChevronLeft = strokeIcon("ChevronLeft", "M15 6l-6 6 6 6")
    val ChevronRight = strokeIcon("ChevronRight", "M9 6l6 6-6 6")
    val ChevronDown = strokeIcon("ChevronDown", "M6 9l6 6 6-6")
    val Plus = strokeIcon("Plus", "M12 5v14M5 12h14", width = 2.2f)
    val Close = strokeIcon("Close", "M6 6l12 12M18 6L6 18")
    val More = strokeIcon("More", "M5 12h.01M12 12h.01M19 12h.01", width = 3f)
    val Settings = strokeIcon(
        "Settings",
        "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z" +
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33" +
            " 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4" +
            "a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82" +
            " 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9" +
            "a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9" +
            "a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51" +
            " 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9" +
            "a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z",
        width = 1.8f,
    )
    val CheckCircle = strokeIcon(
        "CheckCircle",
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M8.5 12.5l2.5 2.5 4.5-5",
    )
    val Shield = strokeIcon(
        "Shield",
        "M12 3l7 3v5c0 4.6-3 8.4-7 10-4-1.6-7-5.4-7-10V6l7-3zM9.5 12l1.8 1.8 3.7-3.8",
    )
    val Bell = strokeIcon(
        "Bell",
        "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M10.3 21a2 2 0 0 0 3.4 0",
    )
    val Clock = strokeIcon(
        "Clock",
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M12 7v5l3.5 2",
    )
    val Info = strokeIcon(
        "Info",
        "M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M12 16v-4M12 8h.01",
    )
    val WaterDrop = fillIcon(
        "WaterDrop",
        "M12 2.69l5.66 5.66a8 8 0 1 1-11.31 0z",
    )
    val Stand = strokeIcon(
        "Stand",
        "M12 5a2 2 0 1 0 0-4 2 2 0 0 0 0 4zM7 21l3-7 2 2 2-2 3 7M8 10l4-2 4 2M12 8v6",
        width = 2.1f,
    )
    // Tabler Icons Outline v3.55.0 (MIT)
    val LayoutGrid = strokeIcon(
        "LayoutGrid",
        "M4 5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1z" +
            "M14 5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1z" +
            "M4 15a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1z" +
            "M14 15a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1z",
    )
    val WorldClock = strokeIcon(
        "WorldClock",
        "M20.884 10.554a9 9 0 1 0-10.337 10.328" +
            "M3.6 9h16.8M3.6 15h6.9" +
            "M11.5 3a17 17 0 0 0-1.502 14.954" +
            "M12.5 3a17 17 0 0 1 2.52 7.603" +
            "M14 18a4 4 0 1 0 8 0a4 4 0 1 0-8 0" +
            "M18 16.5v1.5l.5 .5",
    )
    val BellCheck = strokeIcon(
        "BellCheck",
        "M11.5 17h-7.5a4 4 0 0 0 2-3v-3a7 7 0 0 1 4-6a2 2 0 1 1 4 0a7 7 0 0 1 4 6v3c.016 .129 .037 .256 .065 .382" +
            "M9 17v1a3 3 0 0 0 2.502 2.959" +
            "M15 19l2 2l4-4",
    )
    val Droplet = strokeIcon(
        "Droplet",
        "M7.502 19.423c2.602 2.105 6.395 2.105 8.996 0c2.602-2.105 3.262-5.708 1.566-8.546l-4.89-7.26c-.42-.625-1.287-.803-1.936-.397a1.376 1.376 0 0 0-.41 .397l-4.893 7.26c-1.695 2.838-1.035 6.441 1.567 8.546z",
    )
    val Hourglass = strokeIcon(
        "Hourglass",
        "M6.5 7h11M6.5 17h11" +
            "M6 20v-2a6 6 0 1 1 12 0v2a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1z" +
            "M6 4v2a6 6 0 1 0 12 0V4a1 1 0 0 0-1-1H7a1 1 0 0 0-1 1z",
    )
    val ArrowLeft = strokeIcon(
        "ArrowLeft",
        "M5 12h14M5 12l6 6M5 12l6-6",
    )
    val CircleMinus = strokeIcon(
        "CircleMinus",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M9 12h6",
    )
    val CirclePlus = strokeIcon(
        "CirclePlus",
        "M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0M9 12h6M12 9v6",
    )
    val GripVertical = strokeIcon(
        "GripVertical",
        "M8 5a1 1 0 1 0 2 0a1 1 0 1 0-2 0" +
            "M8 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0" +
            "M8 19a1 1 0 1 0 2 0a1 1 0 1 0-2 0" +
            "M14 5a1 1 0 1 0 2 0a1 1 0 1 0-2 0" +
            "M14 12a1 1 0 1 0 2 0a1 1 0 1 0-2 0" +
            "M14 19a1 1 0 1 0 2 0a1 1 0 1 0-2 0",
    )
    val Moon = strokeIcon(
        "Moon",
        "M12 3c.132 0 .263 0 .393 0a7.5 7.5 0 0 0 7.92 12.446a9 9 0 1 1-8.313-12.454z",
    )
    val Calendar = strokeIcon(
        "Calendar",
        "M4 7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2z" +
            "M16 3v4M8 3v4M4 11h16",
    )
    val Check = strokeIcon("Check", "M5 12l5 5L20 7", width = 2.4f)
}

private fun fillIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes(path),
            fill = SolidColor(Color.Black),
        )
        .build()

private fun strokeIcon(name: String, path: String, width: Float = 2f): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(
            addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
