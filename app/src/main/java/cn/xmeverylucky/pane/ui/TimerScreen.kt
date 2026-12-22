package cn.xmeverylucky.pane.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.timer.TimerEngine
import cn.xmeverylucky.pane.timer.TimerSnapshot
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * 纯展示与意图派发的倒计时界面：
 * 不持有计时业务状态，不驱动归零判定，也不触碰任何硬件音频或震动资源；
 * 所有计时、后台精准调度与响铃震动均由 Application 级 TimerController 与 TimerAlertService 独立托管。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    snapshot: TimerSnapshot,
    onSetDuration: (Long) -> Unit,
    onAdjustDuration: (Long) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onAddOneMinute: () -> Unit,
    onDismissFinished: () -> Unit,
    onRestart: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // 仅驱动本页可见期间的界面帧刷新，离开组合树即停止重绘，绝不影响底层走表与到期响铃
    var nowElapsedMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(snapshot.isRunning, snapshot.sessionToken) {
        nowElapsedMs = SystemClock.elapsedRealtime()
        while (snapshot.isRunning) {
            delay(100L)
            nowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    val remainingMs = snapshot.remainingAt(nowElapsedMs)
    val progress = snapshot.progressAt(nowElapsedMs)

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactWidth = screenWidthDp < 360
    val horizontalPadding = if (isCompactWidth) 12.dp else 16.dp
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val scrollState = rememberScrollState()
    val settingsA11y = stringResource(R.string.settings_title)

    val displaySec = ((remainingMs + 999L) / 1_000L).coerceAtLeast(0L)
    val hours = (displaySec / 3_600L).toInt()
    val minutes = ((displaySec % 3_600L) / 60L).toInt()
    val seconds = (displaySec % 60L).toInt()
    val formattedClock = TimerEngine.formatClock(remainingMs)

    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = horizontalPadding)
                            .padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.timer_title),
                            modifier = Modifier.weight(1f).padding(start = 4.dp),
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClickLabel = settingsA11y, onClick = onOpenSettings)
                                .semantics { contentDescription = settingsA11y },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(PaneIcons.Settings),
                                contentDescription = null,
                                modifier = Modifier.size(23.dp),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .fadeTopEdge(enabled = scrollState.canScrollBackward)
                            .verticalScroll(scrollState)
                            .padding(
                                start = horizontalPadding,
                                top = 8.dp,
                                end = horizontalPadding,
                                bottom = 96.dp + navBottom,
                            ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PaneTonalCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape(24.dp),
                            fill = scheme.paneCardFill,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(216.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val trackColor = scheme.surfaceContainerHighest
                                val activeColor = if (snapshot.isFinished) scheme.error else scheme.onSurface
                                Canvas(modifier = Modifier.size(204.dp)) {
                                    val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                    drawArc(
                                        color = activeColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = formattedClock,
                                        style = clockStyle(
                                            size = if (hours > 0) 38.sp else 48.sp,
                                            weight = FontWeight.SemiBold,
                                        ),
                                        color = if (snapshot.isFinished) scheme.error else scheme.onSurface,
                                        maxLines = 1,
                                    )
                                    when {
                                        snapshot.isFinished -> Text(
                                            text = stringResource(R.string.timer_finished_title),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.error,
                                        )
                                        snapshot.isRunning && snapshot.endAtEpochMs > 0L -> {
                                            val finishHm = Instant.ofEpochMilli(snapshot.endAtEpochMs)
                                                .atZone(ZoneId.systemDefault())
                                                .toLocalTime()
                                                .hm()
                                            Text(
                                                text = stringResource(R.string.timer_finish_at_format, finishHm),
                                                fontSize = 13.sp,
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            if (!snapshot.isRunning && !snapshot.isFinished) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_hour),
                                        value = hours,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { onAdjustDuration(-3_600_000L) },
                                        onPlus = { onAdjustDuration(3_600_000L) },
                                    )
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_minute),
                                        value = minutes,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { onAdjustDuration(-60_000L) },
                                        onPlus = { onAdjustDuration(60_000L) },
                                    )
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_second),
                                        value = seconds,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { onAdjustDuration(-10_000L) },
                                        onPlus = { onAdjustDuration(10_000L) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                when {
                                    snapshot.isFinished -> {
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_finished_stop),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = onDismissFinished,
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_finished_restart),
                                            primary = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = onRestart,
                                        )
                                    }
                                    snapshot.isRunning -> {
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_pause),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = onPause,
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_plus_one_min),
                                            primary = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = onAddOneMinute,
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_reset),
                                            primary = false,
                                            modifier = Modifier.weight(0.8f),
                                            onClick = onReset,
                                        )
                                    }
                                    else -> {
                                        val isPaused = snapshot.isPaused
                                        TimerActionButton(
                                            label = stringResource(
                                                if (isPaused) R.string.timer_resume else R.string.timer_start,
                                            ),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = onStartOrResume,
                                        )
                                        if (isPaused) {
                                            TimerActionButton(
                                                label = stringResource(R.string.timer_reset),
                                                primary = false,
                                                modifier = Modifier.weight(1f),
                                                onClick = onReset,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        PaneTonalCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape(20.dp),
                            fill = scheme.paneCardFill,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.timer_presets_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(1, 3, 5, 10, 15, 30).forEach { mins ->
                                    val presetMs = mins * 60_000L
                                    val selected = snapshot.totalDurationMs == presetMs && !snapshot.isRunning
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(PillShape)
                                            .background(if (selected) scheme.primaryContainer else scheme.secondaryContainer.copy(alpha = 0.70f))
                                            .then(if (selected) Modifier else Modifier.border(0.6.dp, scheme.paneOutlineHairline, PillShape))
                                            .clickable(role = Role.Button) { onSetDuration(presetMs) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.timer_preset_min_format, mins),
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
        }
    }
}

@Composable
private fun TimerUnitStepper(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedRectangle(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(0.5.dp, scheme.paneOutlineHairline, shape)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = label, fontSize = 11.sp, color = scheme.onSurfaceVariant)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                    .clickable(role = Role.Button, onClick = onMinus),
                contentAlignment = Alignment.Center,
            ) {
                Text("−", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
            }
            Text(
                text = String.format(Locale.US, "%02d", value),
                style = clockStyle(16.sp, FontWeight.SemiBold),
                color = scheme.onSurface,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                    .clickable(role = Role.Button, onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
            }
        }
    }
}

@Composable
private fun TimerActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (primary) scheme.primaryContainer else scheme.secondaryContainer.copy(alpha = 0.70f)
    val fg = if (primary) scheme.onPrimaryContainer else scheme.onSurface
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(PillShape)
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(0.6.dp, scheme.paneOutlineHairline, PillShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
        )
    }
}
