package cn.xmeverylucky.pane.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.core.designsystem.theme.paneShadowColor
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle

fun cardShape(radius: Dp = 28.dp): RoundedRectangle = RoundedRectangle(radius)

val PillShape: Capsule = Capsule(RoundedCornerStyle.Circular)

@Composable
fun Modifier.paneBackground(): Modifier = background(MaterialTheme.colorScheme.surfaceContainerLow)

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

@Composable
fun PaneDivider(modifier: Modifier = Modifier) {
    val alpha = if (PaneTheme.extendedColors.isDark) 0.36f else 0.48f
    Box(
        modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)),
    )
}

@Composable
fun PaneCard(
    modifier: Modifier = Modifier,
    shape: RoundedRectangle = cardShape(),
    fill: Color = MaterialTheme.colorScheme.paneCardFill,
    rim: Float = 1f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = PaneTheme.extendedColors.isDark
    val shadowColor = MaterialTheme.colorScheme.paneShadowColor
    val baseBorder = MaterialTheme.colorScheme.paneOutlineHairline
    val borderColor = baseBorder.copy(alpha = (baseBorder.alpha * rim).coerceIn(0.12f, 0.72f))
    Column(
        modifier
            .shadow(
                elevation = if (isDark) 4.dp else 6.dp,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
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

@Composable
fun PaneTonalCard(
    modifier: Modifier = Modifier,
    shape: RoundedRectangle = cardShape(22.dp),
    fill: Color = MaterialTheme.colorScheme.paneCardFill,
    rim: Float = 0.85f,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = PaneTheme.extendedColors.isDark
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.06f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "tonalCardPress",
    )
    val baseBorder = MaterialTheme.colorScheme.paneOutlineHairline
    val borderColor = baseBorder.copy(alpha = (baseBorder.alpha * rim * 0.80f).coerceIn(0.10f, 0.65f))
    val pressOverlayColor = if (isDark) Color.White else Color.Black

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
