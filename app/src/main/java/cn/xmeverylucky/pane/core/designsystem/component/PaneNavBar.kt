package cn.xmeverylucky.pane.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneShadowColor
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 悬浮药丸底栏 + 液态色散水珠滑块：
 * 静止时呈现 M3 secondaryContainer 主题胶囊，点击切页或手指左右拖动时膨胀为折射水珠。
 * tab 顺序：0 = 闹钟，1 = 世界时钟，2 = 习惯，3 = 倒计时。
 */
@Composable
fun PaneLiquidGlassNavBar(
    selectedIndex: Int,
    isCompact: Boolean,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    val shadowColor = scheme.paneShadowColor
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dockHeight = if (isCompact) 60.dp else 64.dp
    val dockPadding = 5.dp
    val dockPaddingPx = with(density) { dockPadding.toPx() }
    val tabCount = 4

    val tabs = listOf(
        Triple(PaneIcons.Clock, stringResource(R.string.list_nav_alarms), 0),
        Triple(PaneIcons.WorldClock, stringResource(R.string.list_nav_world_clock_short), 1),
        Triple(PaneIcons.Droplet, stringResource(R.string.list_nav_habits_short), 2),
        Triple(PaneIcons.Hourglass, stringResource(R.string.list_nav_timer_short), 3),
    )

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isSliding by remember { mutableStateOf(false) }
    val indicatorPos = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex) {
        val target = selectedIndex.toFloat()
        if (!isDragging && abs(indicatorPos.value - target) > 0.01f) {
            isSliding = true
            try {
                indicatorPos.animateTo(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f),
                ) {
                    if (isSliding && abs(value - target) < 0.22f) {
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

    val dockSurface = if (isDark) {
        scheme.surfaceContainerHigh.copy(alpha = 0.92f)
    } else {
        scheme.surfaceContainerLowest.copy(alpha = 0.92f)
    }
    val dockBorder = scheme.outlineVariant.copy(alpha = if (isDark) 0.45f else 0.60f)
    val restingPillFill = scheme.secondaryContainer.copy(alpha = (if (isDark) 0.92f else 0.90f) * (1f - dropletProgress))
    val dropletBorder = if (isDark) {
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
                trackWidthPx = (size.width - dockPaddingPx * 2f).coerceAtLeast(1f)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(dockLayer)
                .shadow(
                    elevation = if (isDark) 8.dp else 10.dp,
                    shape = PillShape,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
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
                tabs.forEach { (iconRes, label, index) ->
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
                                painter = painterResource(iconRes),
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
                                alpha = (if (isDark) 0.50f else 1f) * dropletProgress,
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = (12f * dropletProgress).dp,
                                color = shadowColor.copy(alpha = shadowColor.alpha * dropletProgress),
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
