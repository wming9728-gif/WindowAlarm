package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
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
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle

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
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    baseTop = Color(0xFFF6F8FC),
    baseBottom = Color(0xFFE8EEF5),
    ink = Color(0xFF18181B),
    inkSoft = Color(0xFF52525B),
    inkMuted = Color(0xFF8E8E98),
    accent = Color(0xFF18181B),
    onAccent = Color.White,
    waterBlue = Color(0xFF2B8EFF),
    waterTint = Color(0xFFE6F2FF),
    standOrange = Color(0xFFF97316),
    standTint = Color(0xFFFFF1E6),
    switchOn = Color(0xFF34C759),
    switchOff = Color(0xFFC8CCD4),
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
    switchOn = Color(0xFF32D74B),
    switchOff = Color(0xFF394356),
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
)

val LocalGlassPalette = staticCompositionLocalOf { LightGlassPalette }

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

fun clockStyle(size: TextUnit, weight: FontWeight = FontWeight.ExtraLight): TextStyle = BaseClockStyle.copy(
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * 1.1f,
)

private val LightGlassColors = lightColorScheme(
    primary = LightGlassPalette.accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = LightGlassPalette.ink,
    secondary = LightGlassPalette.inkSoft,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF4F4F5),
    onSecondaryContainer = LightGlassPalette.ink,
    tertiary = Color(0xFF3F3F46),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4E4E7),
    onTertiaryContainer = LightGlassPalette.ink,
    background = LightGlassPalette.baseTop,
    onBackground = LightGlassPalette.ink,
    surface = Color(0xFFFCFCFD),
    onSurface = LightGlassPalette.ink,
    surfaceVariant = Color(0xFFE4E4E7),
    onSurfaceVariant = LightGlassPalette.inkSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFA),
    surfaceContainer = Color(0xFFF4F4F5),
    surfaceContainerHigh = Color(0xFFEEEEF0),
    surfaceContainerHighest = Color(0xFFE4E4E7),
    outline = Color(0xFF71717A),
    outlineVariant = Color(0xFFD4D4D8),
    error = LightGlassPalette.danger,
)

private val DarkGlassColors = darkColorScheme(
    primary = DarkGlassPalette.accent,
    onPrimary = DarkGlassPalette.onAccent,
    primaryContainer = Color(0xFF28354E),
    onPrimaryContainer = DarkGlassPalette.ink,
    secondary = DarkGlassPalette.inkSoft,
    onSecondary = DarkGlassPalette.onAccent,
    secondaryContainer = Color(0xFF1F2A3F),
    onSecondaryContainer = DarkGlassPalette.ink,
    tertiary = Color(0xFF94A3B8),
    onTertiary = DarkGlassPalette.onAccent,
    tertiaryContainer = Color(0xFF26334B),
    onTertiaryContainer = DarkGlassPalette.ink,
    background = DarkGlassPalette.baseTop,
    onBackground = DarkGlassPalette.ink,
    surface = Color(0xFF141D2E),
    onSurface = DarkGlassPalette.ink,
    surfaceVariant = Color(0xFF232F46),
    onSurfaceVariant = DarkGlassPalette.inkSoft,
    surfaceContainerLowest = Color(0xFF0B111E),
    surfaceContainerLow = Color(0xFF111929),
    surfaceContainer = Color(0xFF172134),
    surfaceContainerHigh = Color(0xFF1E2940),
    surfaceContainerHighest = Color(0xFF26334D),
    outline = Color(0xFF6B758A),
    outlineVariant = Color(0xFF33415C),
    error = DarkGlassPalette.danger,
)

@Composable
fun GlassTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (darkTheme) DarkGlassPalette else LightGlassPalette
    val colorScheme = if (darkTheme) DarkGlassColors else LightGlassColors
    val view = LocalView.current
    DisposableEffect(view, darkTheme) {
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
    CompositionLocalProvider(LocalGlassPalette provides palette) {
        MaterialTheme(colorScheme = colorScheme) {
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
    Glow(Color(0xFFD9E4F4), 0.72f, x = 0.14f, y = 0.10f, radius = 190.dp, blur = 80.dp),
    Glow(Color(0xFFE8EEF7), 0.88f, x = 0.90f, y = 0.44f, radius = 175.dp, blur = 75.dp),
    Glow(Color(0xFFD2DFEF), 0.60f, x = 0.20f, y = 0.90f, radius = 185.dp, blur = 85.dp),
)

private val DarkListGlows = listOf(
    Glow(Color(0xFF1C355E), 0.56f, x = 0.14f, y = 0.10f, radius = 195.dp, blur = 85.dp),
    Glow(Color(0xFF242D52), 0.50f, x = 0.90f, y = 0.44f, radius = 180.dp, blur = 80.dp),
    Glow(Color(0xFF152A47), 0.52f, x = 0.20f, y = 0.90f, radius = 190.dp, blur = 90.dp),
)

private val LightEditGlows = listOf(
    Glow(Color(0xFFD9E4F4), 0.72f, x = 0.88f, y = 0.08f, radius = 190.dp, blur = 80.dp),
    Glow(Color(0xFFE8EEF7), 0.88f, x = 0.08f, y = 0.42f, radius = 175.dp, blur = 75.dp),
    Glow(Color(0xFFD9E4F4), 0.62f, x = 0.90f, y = 0.76f, radius = 180.dp, blur = 85.dp),
    Glow(Color(0xFFD2DFEF), 0.55f, x = 0.16f, y = 0.98f, radius = 170.dp, blur = 85.dp),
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
    val baseTop = Glass.BaseTop
    val baseBottom = Glass.BaseBottom
    return drawWithCache {
        val bgBrush = Brush.verticalGradient(listOf(baseTop, baseBottom))
        val cachedGlows = glows.map { glow ->
            val r = glow.radius.toPx()
            val blur = glow.blur.toPx()
            val outer = r + GLOW_EDGE.last().first * blur
            val center = Offset(size.width * glow.x, size.height * glow.y)
            val stops = GLOW_EDGE.map { (d, cover) ->
                ((r + d * blur) / outer).coerceIn(0f, 1f) to glow.color.copy(alpha = glow.alpha * cover)
            }
            Triple(Brush.radialGradient(*stops.toTypedArray(), center = center, radius = outer), outer, center)
        }
        onDrawBehind {
            drawRect(bgBrush)
            cachedGlows.forEach { (brush, outer, center) ->
                drawCircle(brush, outer, center)
            }
        }
    }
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
    val borderColor = palette.cardBorder.copy(alpha = (palette.cardBorder.alpha * rim).coerceIn(0.08f, 0.9f))
    val highlightAlpha = if (palette.isDark) (0.28f * rim).coerceIn(0.1f, 0.35f) else rim
    Column(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(6.dp.toPx())
                    lens(minOf(14.dp, shape.cornerRadius * 0.6f).toPx(), 32.dp.toPx())
                },
                highlight = { Highlight(width = 1.2.dp, alpha = highlightAlpha) },
                shadow = { Shadow(radius = 20.dp, color = palette.shadow) },
                onDrawSurface = { drawGlassSurface(fill, palette.cardSheen) },
            )
            .border(0.75.dp, borderColor, shape)
            .clip(shape)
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
    val palette = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    val contentColor = when {
        tint == null -> palette.ink
        tint == palette.accent -> palette.onAccent
        else -> Color.White
    }
    Row(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = { PillShape },
                effects = {
                    vibrancy()
                    blur(4.dp.toPx())
                    lens(minOf(12.dp.toPx(), size.minDimension / 2f), minOf(24.dp.toPx(), size.minDimension))
                },
                layerBlock = {
                    scaleX = scale
                    scaleY = scale
                },
                highlight = {
                    val alpha = when {
                        tint != null -> if (palette.isDark) 0.22f else 0.35f
                        palette.isDark -> 0.28f
                        else -> 0.95f
                    }
                    Highlight(width = 1.dp, alpha = alpha)
                },
                shadow = {
                    Shadow(
                        radius = if (tint != null) 14.dp else 12.dp,
                        color = if (tint != null) {
                            (if (palette.isDark) Color.Black else tint).copy(alpha = if (palette.isDark) 0.34f else 0.22f)
                        } else {
                            palette.shadow
                        },
                    )
                },
                onDrawSurface = {
                    if (tint != null) {
                        drawRect(tint.copy(alpha = 0.94f))
                        drawRect(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = if (palette.isDark) 0.08f else 0.14f), Color.Transparent),
                            ),
                        )
                    } else {
                        drawRect(palette.buttonFill)
                    }
                },
            )
            .then(
                if (tint == null) {
                    Modifier.border(0.75.dp, palette.buttonBorder, PillShape)
                } else {
                    Modifier.border(0.6.dp, Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.16f), PillShape)
                },
            )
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

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val track by animateColorAsState(if (checked) Glass.SwitchOn else Glass.SwitchOff, label = "track")
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "position")
    val knobWidth by animateDpAsState(if (pressed) 33.dp else 27.dp, label = "knobWidth")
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
                .size(51.dp, 31.dp)
                .background(track, PillShape)
                .border(0.6.dp, Color.Black.copy(alpha = 0.14f), PillShape),
        ) {
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            x = (2.dp + (47.dp - knobWidth) * position).roundToPx(),
                            y = 2.dp.roundToPx(),
                        )
                    }
                    .size(knobWidth, 27.dp)
                    .shadow(3.dp, PillShape)
                    .background(Color.White, PillShape)
                    .border(0.5.dp, Color.Black.copy(alpha = 0.08f), PillShape),
            )
        }
    }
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
