package cn.xmeverylucky.pane.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.format.hm
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalTime
import kotlin.math.abs

/**
 * Step 1 · 时段起床微动画：根据当前 AlarmMode（时段重复 / 随机一次 / 定点）实时同步演示。
 */
@Composable
internal fun WakeUpPreviewAnimation(
    mode: AlarmMode,
    startTime: LocalTime,
    endTime: LocalTime,
    intervalMinutes: Int,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth().height(152.dp),
        shape = cardShape(24.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
            label = "wakeModeAnim",
            modifier = Modifier.fillMaxSize(),
        ) { targetMode ->
            when (targetMode) {
                AlarmMode.REPEAT_IN_WINDOW -> RepeatWindowNodesDemo(
                    startTime = startTime,
                    intervalMinutes = intervalMinutes,
                )
                AlarmMode.RANDOM_IN_WINDOW -> RandomWindowDemo(
                    startTime = startTime,
                    endTime = endTime,
                )
                AlarmMode.FIXED -> FixedAlarmDemo(startTime = startTime)
            }
        }
    }
}

@Composable
private fun RepeatWindowNodesDemo(
    startTime: LocalTime,
    intervalMinutes: Int,
) {
    // 0: 节点1点亮 -> 1: 节点2点亮 -> 2: 节点3点亮前点击提前醒来 -> 3: 剩余节点柔和变暗收起
    var phase by remember(startTime, intervalMinutes) { mutableIntStateOf(0) }
    LaunchedEffect(startTime, intervalMinutes) {
        while (true) {
            phase = 0
            delay(900)
            phase = 1
            delay(900)
            phase = 2
            delay(750)
            phase = 3
            delay(1750)
        }
    }

    val safeStep = intervalMinutes.coerceAtLeast(1).toLong()
    val nodes = remember(startTime, safeStep) {
        listOf(
            startTime.hm(),
            startTime.plusMinutes(safeStep).hm(),
            startTime.plusMinutes(safeStep * 2).hm(),
        )
    }

    val pulse = rememberInfiniteTransition(label = "repeatPulse")
    val rippleRadius by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "rippleRadius",
    )
    val rippleAlpha by pulse.animateFloat(
        initialValue = 0.42f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "rippleAlpha",
    )

    val trackColor = Glass.Track
    val accentColor = Glass.Accent
    val successColor = Glass.SwitchOn

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 42.dp)
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = 22.dp),
            ) {
                drawLine(
                    color = trackColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
                val progress = when (phase) {
                    0 -> 0f
                    1 -> 0.5f
                    else -> 0.5f
                }
                if (progress > 0f) {
                    drawLine(
                        color = if (phase == 3) successColor else accentColor,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width * progress, size.height / 2f),
                        strokeWidth = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                nodes.forEachIndexed { idx, label ->
                    val isRinging = (phase == 0 && idx == 0) || (phase == 1 && idx == 1)
                    val isDone = (phase >= 1 && idx == 0) || (phase >= 2 && idx == 1)
                    val isMuted = phase == 3 && idx == 2
                    val isPending = !isRinging && !isDone && !isMuted

                    val nodeScale by animateFloatAsState(
                        targetValue = when {
                            isRinging -> 1.12f
                            isMuted -> 0.86f
                            else -> 1f
                        },
                        animationSpec = tween(260),
                        label = "nodeScale$idx",
                    )
                    val nodeAlpha by animateFloatAsState(
                        targetValue = when {
                            isMuted -> 0.28f
                            isPending -> 0.62f
                            else -> 1f
                        },
                        animationSpec = tween(320),
                        label = "nodeAlpha$idx",
                    )
                    val circleColor by animateColorAsState(
                        targetValue = when {
                            isDone && phase == 3 -> Glass.SuccessFill
                            isRinging -> Glass.Accent
                            isDone -> Glass.Chip
                            else -> Glass.FillSubtle
                        },
                        animationSpec = tween(260),
                        label = "circleColor$idx",
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.alpha(nodeAlpha).scale(nodeScale),
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isRinging) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = accentColor.copy(alpha = rippleAlpha),
                                        radius = (size.minDimension / 2f) * rippleRadius,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(circleColor)
                                    .border(
                                        width = 0.8.dp,
                                        color = if (isDone && phase == 3) Glass.SuccessInk.copy(alpha = 0.45f) else Glass.Rim,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isDone && phase == 3) GlassIcons.CheckCircle else GlassIcons.Bell,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = when {
                                        isRinging -> Glass.OnAccent
                                        isDone && phase == 3 -> Glass.SuccessInk
                                        else -> Glass.InkSoft
                                    },
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = clockStyle(14.sp, if (isRinging) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (isRinging) Glass.Ink else Glass.InkSoft,
                        )
                    }
                }
            }
        }

        // 模拟「提前醒来 · 结束本轮」轻按反馈胶囊
        val buttonPressed = phase == 2
        val ended = phase == 3
        val pillScale by animateFloatAsState(
            targetValue = if (buttonPressed) 0.94f else 1f,
            animationSpec = tween(180),
            label = "endPillScale",
        )
        val pillBg by animateColorAsState(
            targetValue = when {
                ended -> Glass.SuccessFill
                buttonPressed -> Glass.Accent
                else -> Glass.Chip
            },
            animationSpec = tween(240),
            label = "endPillBg",
        )
        val pillFg by animateColorAsState(
            targetValue = when {
                ended -> Glass.SuccessInk
                buttonPressed -> Glass.OnAccent
                else -> Glass.InkSoft
            },
            animationSpec = tween(240),
            label = "endPillFg",
        )

        Row(
            modifier = Modifier
                .scale(pillScale)
                .clip(PillShape)
                .background(pillBg)
                .border(0.7.dp, if (ended) Glass.SuccessInk.copy(alpha = 0.25f) else Glass.Rim, PillShape)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (ended) GlassIcons.CheckCircle else GlassIcons.Clock,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = pillFg,
            )
            Text(
                text = stringResource(
                    if (ended) R.string.onboarding_anim_wake_muted else R.string.onboarding_anim_wake_end_round,
                ),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = pillFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RandomWindowDemo(
    startTime: LocalTime,
    endTime: LocalTime,
) {
    // 随机扫描后在某个时间点定格点亮
    val targets = remember { listOf(0.24f, 0.72f, 0.48f) }
    var step by remember(startTime, endTime) { mutableIntStateOf(0) }
    LaunchedEffect(startTime, endTime) {
        while (true) {
            step = 0
            delay(520)
            step = 1
            delay(520)
            step = 2
            delay(1800)
        }
    }
    val locked = step == 2
    val fraction by animateFloatAsState(
        targetValue = targets[step],
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "randomPos",
    )
    val spanMinutes = remember(startTime, endTime) {
        val raw = Duration.between(startTime, endTime).toMinutes()
        val positive = if (raw <= 0L) raw + 24 * 60 else raw
        positive.coerceIn(1L, 12 * 60L)
    }
    val pickedLabel = remember(startTime, spanMinutes) {
        startTime.plusMinutes((spanMinutes * 0.48f).toLong().coerceAtLeast(1L)).hm()
    }

    val trackColor = Glass.Track
    val accentColor = Glass.Accent
    val onAccent = Glass.OnAccent
    val successFill = Glass.SuccessFill
    val successInk = Glass.SuccessInk

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(startTime.hm(), style = clockStyle(16.sp, FontWeight.Normal), color = Glass.InkSoft)
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(if (locked) accentColor else Glass.Chip)
                    .border(0.7.dp, Glass.Rim, PillShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (locked) pickedLabel else "??:??",
                    style = clockStyle(16.sp, FontWeight.SemiBold),
                    color = if (locked) onAccent else Glass.InkSoft,
                )
            }
            Text(endTime.hm(), style = clockStyle(16.sp, FontWeight.Normal), color = Glass.InkSoft)
        }

        Canvas(
            modifier = Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 10.dp),
        ) {
            val cy = size.height / 2f
            drawLine(
                color = trackColor,
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val cx = size.width * fraction
            if (locked) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.22f),
                    radius = 16.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }
            drawCircle(
                color = accentColor,
                radius = 8.dp.toPx(),
                center = Offset(cx, cy),
            )
        }

        Row(
            modifier = Modifier
                .clip(PillShape)
                .background(if (locked) successFill else Glass.Chip)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                GlassIcons.Bell,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = if (locked) successInk else Glass.InkSoft,
            )
            Text(
                stringResource(R.string.onboarding_anim_wake_random_hint),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (locked) successInk else Glass.InkSoft,
            )
        }
    }
}

@Composable
private fun FixedAlarmDemo(startTime: LocalTime) {
    val transition = rememberInfiniteTransition(label = "fixedPulse")
    val wave by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "fixedWave",
    )
    val accentColor = Glass.Accent

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(110.dp)) {
                val baseR = 26.dp.toPx()
                val maxR = size.minDimension / 2f
                val r1 = baseR + (maxR - baseR) * wave
                drawCircle(
                    color = accentColor.copy(alpha = (1f - wave) * 0.28f),
                    radius = r1,
                    style = Stroke(width = 2.dp.toPx()),
                )
                val wave2 = (wave + 0.45f) % 1f
                val r2 = baseR + (maxR - baseR) * wave2
                drawCircle(
                    color = accentColor.copy(alpha = (1f - wave2) * 0.22f),
                    radius = r2,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
            Text(
                text = startTime.hm(),
                style = clockStyle(40.sp, FontWeight.Light),
                color = Glass.Ink,
            )
        }
        Text(
            text = stringResource(R.string.onboarding_anim_wake_fixed_hint),
            fontSize = 12.sp,
            color = Glass.InkSoft,
        )
    }
}

/**
 * Step 1 · 喝水轻提醒微动画：顶部横幅滑入 -> 右侧 +1 高亮轻按 -> 今日打卡数字弹跳 +1 & 柱条升高一格。
 */
@Composable
internal fun WaterHabitPreviewAnimation(
    modifier: Modifier = Modifier,
) {
    // 0: 初始(3次) -> 1: 顶部横幅滑入 -> 2: +1 按钮轻按高亮 + 数字3->4 + 柱条升高 -> 3: 横幅收回停顿
    var stage by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            stage = 0
            delay(550)
            stage = 1
            delay(1000)
            stage = 2
            delay(1050)
            stage = 3
            delay(1500)
        }
    }

    val bannerVisible = stage == 1 || stage == 2
    val plusPressed = stage == 2
    val checkedIn = stage >= 2

    val bannerOffsetY by animateDpAsState(
        targetValue = if (bannerVisible) 0.dp else (-46).dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "waterBannerY",
    )
    val bannerAlpha by animateFloatAsState(
        targetValue = if (bannerVisible) 1f else 0f,
        animationSpec = tween(280),
        label = "waterBannerAlpha",
    )
    val plusScale by animateFloatAsState(
        targetValue = if (plusPressed) 0.88f else 1f,
        animationSpec = tween(160),
        label = "waterPlusScale",
    )
    val todayBarFraction by animateFloatAsState(
        targetValue = if (checkedIn) 0.90f else 0.58f,
        animationSpec = tween(380, easing = FastOutSlowInEasing),
        label = "waterBarHeight",
    )
    val todayBarColor by animateColorAsState(
        targetValue = if (checkedIn) Glass.WaterBlue else Glass.WaterBlue.copy(alpha = 0.55f),
        animationSpec = tween(320),
        label = "waterBarColor",
    )

    GlassCard(
        modifier = modifier.fillMaxWidth().height(152.dp),
        shape = cardShape(24.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // 顶部模拟轻提醒横幅
            Box(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = bannerOffsetY)
                        .alpha(bannerAlpha)
                        .clip(cardShape(16.dp))
                        .background(Glass.Fill)
                        .border(0.8.dp, Glass.CardBorder, cardShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Glass.WaterTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            GlassIcons.WaterDrop,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Glass.WaterBlue,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.onboarding_anim_water_banner_title),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Glass.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.onboarding_anim_water_banner_sub),
                            fontSize = 10.5.sp,
                            color = Glass.InkSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .scale(plusScale)
                            .clip(PillShape)
                            .background(if (plusPressed) Glass.WaterBlue else Glass.WaterTint)
                            .border(0.7.dp, Glass.WaterBlue.copy(alpha = 0.45f), PillShape)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_anim_water_plus_one),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (plusPressed) Color.White else Glass.WaterBlue,
                        )
                    }
                }
            }

            // 下方今日打卡计数与迷你柱状条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape(16.dp))
                    .background(Glass.FillSubtle)
                    .border(0.6.dp, Glass.Rim, cardShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.onboarding_anim_water_today),
                            fontSize = 11.sp,
                            color = Glass.InkSoft,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AnimatedContent(
                                targetState = if (checkedIn) 4 else 3,
                                transitionSpec = {
                                    (slideInVertically { it / 2 } + fadeIn(tween(240))) togetherWith
                                        (slideOutVertically { -it / 2 } + fadeOut(tween(180)))
                                },
                                label = "waterCountBounce",
                            ) { count ->
                                Text(
                                    text = stringResource(R.string.onboarding_anim_water_count_format, count),
                                    style = clockStyle(24.sp, FontWeight.SemiBold),
                                    color = Glass.Ink,
                                )
                            }
                            if (checkedIn) {
                                Text(
                                    text = stringResource(R.string.onboarding_anim_water_plus_one),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Glass.SuccessInk,
                                )
                            }
                        }
                    }
                }

                // 迷你 5 柱状条，最右侧代表今日，打卡后平滑升高一格
                val barHeights = listOf(0.45f, 0.72f, 0.52f, 0.68f, todayBarFraction)
                Row(
                    modifier = Modifier.height(38.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    barHeights.forEachIndexed { idx, frac ->
                        val isToday = idx == barHeights.lastIndex
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .fillMaxHeight(frac)
                                .clip(PillShape)
                                .background(if (isToday) todayBarColor else Glass.ChartIdle.copy(alpha = 0.65f)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Step 2 · 卡片 1 通知权限微动画：顶部通知横幅滑入 + 铃声波纹。
 */
@Composable
internal fun NotificationPermissionAnimation(
    granted: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "notifAnim")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "notifPhase",
    )
    // 0..0.22 滑入, 0.22..0.78 停留并波动铃声, 0.78..1.0 上滑复位
    val slideFraction = when {
        granted -> 1f
        phase < 0.2f -> (phase / 0.2f)
        phase < 0.8f -> 1f
        else -> (1f - phase) / 0.2f
    }.coerceIn(0f, 1f)
    val wavePhase = ((phase - 0.2f) / 0.6f).coerceIn(0f, 1f)
    val accent = if (granted) Glass.SwitchOn else Glass.Accent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(cardShape(20.dp))
            .background(Glass.FillSubtle)
            .border(0.7.dp, Glass.Rim, cardShape(20.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // 顶部虚拟状态栏指示条
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .width(42.dp)
                .height(4.dp)
                .clip(PillShape)
                .background(Glass.Track),
        )

        // 顶部滑入横幅
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp, start = 18.dp, end = 18.dp)
                .offset(y = (-26).dp * (1f - slideFraction))
                .alpha(slideFraction)
                .fillMaxWidth()
                .clip(cardShape(16.dp))
                .background(Glass.Fill)
                .border(0.8.dp, Glass.CardBorder, cardShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    if (!granted && slideFraction > 0.8f) {
                        val r = 10.dp.toPx() + 8.dp.toPx() * wavePhase
                        drawCircle(
                            color = accent.copy(alpha = (1f - wavePhase) * 0.35f),
                            radius = r,
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (granted) Glass.SuccessFill else Glass.Chip),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (granted) GlassIcons.CheckCircle else GlassIcons.Bell,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (granted) Glass.SuccessInk else Glass.Ink,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_anim_notif_banner),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(6.dp)
                        .clip(PillShape)
                        .background(Glass.Track),
                )
            }
        }
    }
}

/**
 * Step 2 · 卡片 2 准时响铃 & 锁屏弹出微动画：模拟锁屏屏幕亮起并弹出全屏闹钟卡片。
 */
@Composable
internal fun ExactLockScreenAnimation(
    granted: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "lockAnim")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lockGlow",
    )
    val glowAlpha = if (granted) 0.92f else (0.35f + 0.65f * t)
    val slideX = if (granted) 0.55f else t

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(cardShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        if (Glass.IsDark) Color(0xFF10192B) else Color(0xFF1C2434),
                        if (Glass.IsDark) Color(0xFF192742) else Color(0xFF28344B),
                    ),
                ),
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), cardShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().alpha(glowAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (granted) GlassIcons.CheckCircle else GlassIcons.Bell,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = if (granted) Glass.SwitchOn else Color.White.copy(alpha = 0.78f),
                )
                Text(
                    text = stringResource(R.string.onboarding_wakeup_default_label),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }
            Text(
                text = "07:00",
                style = clockStyle(36.sp, FontWeight.ExtraLight),
                color = Color.White,
            )
            // 底部锁屏滑动关闭轨道微动画
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(26.dp)
                    .clip(PillShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.20f), PillShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_anim_lock_slide),
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.align(Alignment.Center),
                )
                Box(
                    modifier = Modifier
                        .offset(x = (92 * slideX).dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

/**
 * Step 2 · 卡片 3 防止手机杀后台微动画：开关拨动变绿 + 盾牌打勾。
 */
@Composable
internal fun BackgroundShieldAnimation(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "bgShieldAnim")
    val animT by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bgToggleT",
    )
    val toggleProgress = if (active) 1f else ((animT - 0.15f) / 0.55f).coerceIn(0f, 1f)
    val switchOn = Glass.SwitchOn
    val switchOff = Glass.SwitchOff
    val trackColor = lerpColor(switchOff, switchOn, toggleProgress)
    val shieldBg = lerpColor(Glass.Chip, Glass.SuccessFill, toggleProgress)
    val shieldTint = lerpColor(Glass.InkSoft, Glass.SuccessInk, toggleProgress)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(126.dp)
            .clip(cardShape(20.dp))
            .background(Glass.FillSubtle)
            .border(0.7.dp, Glass.Rim, cardShape(20.dp))
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 开关拨动示意
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.size(width = 56.dp, height = 32.dp)) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    )
                    val knobR = (size.height - 6.dp.toPx()) / 2f
                    val minX = 3.dp.toPx() + knobR
                    val maxX = size.width - 3.dp.toPx() - knobR
                    drawCircle(
                        color = Color.White,
                        radius = knobR,
                        center = Offset(minX + (maxX - minX) * toggleProgress, size.height / 2f),
                    )
                }
                Text(
                    text = stringResource(R.string.onboarding_anim_bg_toggle),
                    fontSize = 11.5.sp,
                    color = Glass.InkSoft,
                )
            }

            Icon(
                imageVector = GlassIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp).alpha(0.45f + 0.45f * toggleProgress),
                tint = Glass.InkSoft,
            )

            // 盾牌打勾光环
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .scale(0.94f + 0.08f * toggleProgress)
                    .clip(CircleShape)
                    .background(shieldBg)
                    .border(1.dp, shieldTint.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GlassIcons.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = shieldTint,
                )
            }
        }
    }
}

/**
 * Step 3 · 10 秒倒计时圆环微动画。
 */
@Composable
internal fun LockScreenCountdownRing(
    remainingSeconds: Int,
    totalSeconds: Int = 10,
    modifier: Modifier = Modifier,
) {
    val targetFraction = (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "countdownSweep",
    )
    val trackColor = Glass.Track
    val accentColor = Glass.Accent

    Box(
        modifier = modifier.size(136.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$remainingSeconds",
                style = clockStyle(52.sp, FontWeight.ExtraLight),
                color = Glass.Ink,
            )
            Text(
                text = stringResource(R.string.lock_test_countdown_seconds_label),
                fontSize = 11.5.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

/**
 * Step 3 · 电源键锁屏示意微动画（未开始测试时展示）。
 */
@Composable
internal fun PowerLockDemoAnimation(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "powerLockAnim")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "powerPhase",
    )
    val screenDim = (t * 1.1f).coerceIn(0f, 1f)
    val keyPress = if (abs(t - 0.35f) < 0.16f) 1f else 0f
    val accent = Glass.Accent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape(20.dp))
            .background(Glass.FillSubtle)
            .border(0.7.dp, Glass.Rim, cardShape(20.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 迷你手机 + 右侧电源键轻按脉冲
        Box(modifier = Modifier.size(width = 58.dp, height = 84.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val bodyWidth = size.width - 8.dp.toPx()
                val bodyHeight = size.height
                drawRoundRect(
                    color = lerpColor(Color(0xFF334155), Color(0xFF0F172A), screenDim),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    size = Size(bodyWidth, bodyHeight),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                // 右侧电源键
                val keyX = bodyWidth + 1.5.dp.toPx() - keyPress * 1.5.dp.toPx()
                drawRoundRect(
                    color = if (keyPress > 0f) accent else Color(0xFF94A3B8),
                    topLeft = Offset(keyX, bodyHeight * 0.28f),
                    size = Size(4.dp.toPx(), 18.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
            Text(
                text = if (screenDim > 0.6f) "10s" else "07:00",
                style = clockStyle(12.sp, FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.Center).offset(x = (-4).dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step3_hint_power),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Ink,
            )
            Text(
                text = stringResource(R.string.onboarding_step3_lock_sub),
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f,
    )
}
