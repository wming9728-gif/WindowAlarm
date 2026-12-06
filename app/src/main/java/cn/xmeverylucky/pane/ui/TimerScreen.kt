package cn.xmeverylucky.pane.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.format.hm
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private const val DEFAULT_TIMER_MS = 5 * 60_000L
private const val MAX_TIMER_MS = 23 * 3_600_000L + 59 * 60_000L + 59_000L

/**
 * 跨 Tab 保活的倒计时状态控制器：切去闹钟/世界时钟/习惯页再返回，倒计时仍精准走表。
 */
@Stable
class TimerSessionState {
    var totalDurationMs by mutableLongStateOf(DEFAULT_TIMER_MS)
        private set
    var remainingMs by mutableLongStateOf(DEFAULT_TIMER_MS)
        private set
    var isRunning by mutableStateOf(false)
        private set
    var isFinished by mutableStateOf(false)
        private set
    var endAtEpochMs by mutableLongStateOf(0L)
        private set

    val isIdle: Boolean
        get() = !isRunning && !isFinished && remainingMs == totalDurationMs

    val progress: Float
        get() = if (totalDurationMs <= 0L) 0f else (remainingMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

    fun setDuration(durationMs: Long) {
        val clamped = durationMs.coerceIn(1_000L, MAX_TIMER_MS)
        totalDurationMs = clamped
        remainingMs = clamped
        isRunning = false
        isFinished = false
        endAtEpochMs = 0L
    }

    fun adjustIdleDuration(deltaMs: Long) {
        if (isRunning || isFinished) return
        val next = (totalDurationMs + deltaMs).coerceIn(1_000L, MAX_TIMER_MS)
        totalDurationMs = next
        remainingMs = next
    }

    fun startOrResume(nowMs: Long = System.currentTimeMillis()) {
        if (remainingMs <= 0L) {
            remainingMs = totalDurationMs
        }
        isFinished = false
        isRunning = true
        endAtEpochMs = nowMs + remainingMs
    }

    fun pause(nowMs: Long = System.currentTimeMillis()) {
        if (!isRunning) return
        remainingMs = (endAtEpochMs - nowMs).coerceAtLeast(0L)
        isRunning = false
        endAtEpochMs = 0L
    }

    fun reset() {
        isRunning = false
        isFinished = false
        endAtEpochMs = 0L
        remainingMs = totalDurationMs
    }

    fun addOneMinute(nowMs: Long = System.currentTimeMillis()) {
        val added = 60_000L
        totalDurationMs = (totalDurationMs + added).coerceAtMost(MAX_TIMER_MS)
        if (isRunning) {
            endAtEpochMs += added
            remainingMs = (endAtEpochMs - nowMs).coerceAtLeast(0L)
        } else {
            remainingMs = (remainingMs + added).coerceAtMost(MAX_TIMER_MS)
        }
    }

    fun tick(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!isRunning) return false
        val left = (endAtEpochMs - nowMs).coerceAtLeast(0L)
        remainingMs = left
        if (left == 0L) {
            isRunning = false
            isFinished = true
            endAtEpochMs = 0L
            return true
        }
        return false
    }

    fun dismissFinished() {
        isFinished = false
        remainingMs = totalDurationMs
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    timerState: TimerSessionState,
    globalVibrate: Boolean,
    onSelectMainTab: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    showBottomNav: Boolean = true,
) {
    val context = LocalContext.current
    var activeRingtone by remember { mutableStateOf<Ringtone?>(null) }

    fun stopAlert() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
    }

    fun triggerFinishedAlert() {
        stopAlert()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val r = RingtoneManager.getRingtone(context, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                r?.isLooping = false
            }
            r?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            r?.play()
            activeRingtone = r
        }
        if (globalVibrate) {
            vibrateTimerFinished(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAlert() }
    }

    LaunchedEffect(timerState.isRunning) {
        while (timerState.isRunning) {
            if (timerState.tick()) {
                triggerFinishedAlert()
                break
            }
            delay(100L)
        }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactWidth = screenWidthDp < 360
    val horizontalPadding = if (isCompactWidth) 12.dp else 16.dp
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val scrollState = rememberScrollState()
    val settingsA11y = stringResource(R.string.settings_title)

    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()

    val displaySec = ((timerState.remainingMs + 999L) / 1_000L).coerceAtLeast(0L)
    val hours = (displaySec / 3_600L).toInt()
    val minutes = ((displaySec % 3_600L) / 60L).toInt()
    val seconds = (displaySec % 60L).toInt()
    val formattedClock = if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(pageLayer)) {
            Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(ListGlows))
            CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(topInsets),
                ) {
                    // 顶栏：左上角大标题「倒计时」 + 右上设置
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
                            color = Glass.Ink,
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
                                imageVector = GlassIcons.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(23.dp),
                                tint = Glass.HomeIconTint,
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
                        // 主倒计时环形玻璃卡
                        GlassLightCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape(24.dp),
                            fill = Glass.HomeCardOnFill,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            // 环形进度与大号时钟
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(216.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val trackColor = Glass.Track
                                val activeColor = if (timerState.isFinished) Glass.Danger else Glass.Ink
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
                                        sweepAngle = 360f * timerState.progress,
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
                                        color = if (timerState.isFinished) Glass.Danger else Glass.Ink,
                                        maxLines = 1,
                                    )
                                    when {
                                        timerState.isFinished -> Text(
                                            text = stringResource(R.string.timer_finished_title),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Glass.Danger,
                                        )
                                        timerState.isRunning && timerState.endAtEpochMs > 0L -> {
                                            val finishHm = Instant.ofEpochMilli(timerState.endAtEpochMs)
                                                .atZone(ZoneId.systemDefault())
                                                .toLocalTime()
                                                .hm()
                                            Text(
                                                text = stringResource(R.string.timer_finish_at_format, finishHm),
                                                fontSize = 13.sp,
                                                color = Glass.InkSoft,
                                            )
                                        }
                                    }
                                }
                            }

                            // 空闲态：时 / 分 / 秒直观步进微调
                            if (!timerState.isRunning && !timerState.isFinished) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_hour),
                                        value = hours,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { timerState.adjustIdleDuration(-3_600_000L) },
                                        onPlus = { timerState.adjustIdleDuration(3_600_000L) },
                                    )
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_minute),
                                        value = minutes,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { timerState.adjustIdleDuration(-60_000L) },
                                        onPlus = { timerState.adjustIdleDuration(60_000L) },
                                    )
                                    TimerUnitStepper(
                                        label = stringResource(R.string.timer_unit_second),
                                        value = seconds,
                                        modifier = Modifier.weight(1f),
                                        onMinus = { timerState.adjustIdleDuration(-10_000L) },
                                        onPlus = { timerState.adjustIdleDuration(10_000L) },
                                    )
                                }
                            }

                            // 操作按钮行
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                when {
                                    timerState.isFinished -> {
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_finished_stop),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                stopAlert()
                                                timerState.dismissFinished()
                                            },
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_finished_restart),
                                            primary = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                stopAlert()
                                                timerState.reset()
                                                timerState.startOrResume()
                                            },
                                        )
                                    }
                                    timerState.isRunning -> {
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_pause),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = { timerState.pause() },
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_plus_one_min),
                                            primary = false,
                                            modifier = Modifier.weight(1f),
                                            onClick = { timerState.addOneMinute() },
                                        )
                                        TimerActionButton(
                                            label = stringResource(R.string.timer_reset),
                                            primary = false,
                                            modifier = Modifier.weight(0.8f),
                                            onClick = {
                                                stopAlert()
                                                timerState.reset()
                                            },
                                        )
                                    }
                                    else -> {
                                        val isPaused = !timerState.isIdle
                                        TimerActionButton(
                                            label = stringResource(
                                                if (isPaused) R.string.timer_resume else R.string.timer_start,
                                            ),
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                            onClick = { timerState.startOrResume() },
                                        )
                                        if (isPaused) {
                                            TimerActionButton(
                                                label = stringResource(R.string.timer_reset),
                                                primary = false,
                                                modifier = Modifier.weight(1f),
                                                onClick = { timerState.reset() },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 快捷时长预设玻璃卡
                        GlassLightCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape(20.dp),
                            fill = Glass.LayoutRowFill,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.timer_presets_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Glass.InkSoft,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(1, 3, 5, 10, 15, 30).forEach { mins ->
                                    val presetMs = mins * 60_000L
                                    val selected = timerState.totalDurationMs == presetMs && !timerState.isRunning
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clip(PillShape)
                                            .background(if (selected) Glass.HomeFabFill else Glass.Chip)
                                            .then(if (selected) Modifier else Modifier.border(0.6.dp, Glass.Rim, PillShape))
                                            .clickable(role = Role.Button) {
                                                stopAlert()
                                                timerState.setDuration(presetMs)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.timer_preset_min_format, mins),
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) Glass.HomeFabIcon else Glass.Ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 共享 4 项透明液态水珠导航栏（选中 index = 3「倒计时」）
        if (showBottomNav) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = horizontalPadding)
                    .padding(bottom = 12.dp),
            ) {
                PaneLiquidGlassNavBar(
                    selectedIndex = 3,
                    pageBackdrop = pageLayer,
                    isCompact = isCompactWidth,
                    onSelectTab = onSelectMainTab,
                )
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
    val shape = RoundedRectangle(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Glass.FillSoft)
            .border(0.5.dp, Glass.Rim, shape)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = label, fontSize = 11.sp, color = Glass.InkSoft)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Glass.Chip)
                    .clickable(role = Role.Button, onClick = onMinus),
                contentAlignment = Alignment.Center,
            ) {
                Text("−", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Glass.Ink)
            }
            Text(
                text = String.format(Locale.US, "%02d", value),
                style = clockStyle(16.sp, FontWeight.SemiBold),
                color = Glass.Ink,
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Glass.Chip)
                    .clickable(role = Role.Button, onClick = onPlus),
                contentAlignment = Alignment.Center,
            ) {
                Text("+", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Glass.Ink)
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
    val bg = if (primary) Glass.HomeFabFill else Glass.Chip
    val fg = if (primary) Glass.HomeFabIcon else Glass.Ink
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(PillShape)
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(0.6.dp, Glass.Rim, PillShape))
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

private fun vibrateTimerFinished(context: Context) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 300, 180, 300, 180, 450), -1),
        )
    }
}
