package cn.xmeverylucky.pane.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import cn.xmeverylucky.pane.R

val LocalFollowSystemFont = staticCompositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
private fun outfitFont(weight: FontWeight) =
    Font(R.font.outfit, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val OutfitFontFamily = FontFamily(
    outfitFont(FontWeight.ExtraLight),
    outfitFont(FontWeight.Light),
    outfitFont(FontWeight.Normal),
    outfitFont(FontWeight.SemiBold),
)

private val BaseClockStyle = TextStyle(
    fontFamily = OutfitFontFamily,
    letterSpacing = (-0.02).em,
    fontFeatureSettings = "tnum",
)

@Composable
@ReadOnlyComposable
fun clockStyle(size: TextUnit, weight: FontWeight = FontWeight.ExtraLight): TextStyle {
    val followSystem = LocalFollowSystemFont.current
    return BaseClockStyle.copy(
        fontFamily = if (followSystem) FontFamily.Default else OutfitFontFamily,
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

internal val OutfitTypography = paneTypography(OutfitFontFamily)
internal val SystemTypography = paneTypography(FontFamily.Default)
