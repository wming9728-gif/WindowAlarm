package cn.xmeverylucky.pane.ring

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.ui.EditGlows
import cn.xmeverylucky.pane.ui.Glass
import cn.xmeverylucky.pane.ui.GlassCard
import cn.xmeverylucky.pane.ui.GlassDivider
import cn.xmeverylucky.pane.ui.GlassIcons
import cn.xmeverylucky.pane.ui.GlassTheme
import cn.xmeverylucky.pane.ui.LiquidButton
import cn.xmeverylucky.pane.ui.LocalGlassBackdrop
import cn.xmeverylucky.pane.ui.PillShape
import cn.xmeverylucky.pane.ui.applyPaneWindowBackground
import cn.xmeverylucky.pane.ui.cardShape
import cn.xmeverylucky.pane.ui.clockStyle
import cn.xmeverylucky.pane.ui.describeWindow
import cn.xmeverylucky.pane.ui.glassBackground
import cn.xmeverylucky.pane.ui.hm
import cn.xmeverylucky.pane.ui.placeName
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

class RingActivity : ComponentActivity() {

    private var initialAlarmId by mutableLongStateOf(-1L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyPaneWindowBackground(this, App.of(this).settings.themeMode.value)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            )
        } else {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val id = intent.getLongExtra(RingService.EXTRA_ALARM_ID, -1)
        initialAlarmId = id
        DiagLog.log("闹钟#$id 响铃界面已显示")
        shown = true
        RingService.onRingActivityShown(this, id)
        setContent {
            val themeMode by App.of(this).settings.themeMode.collectAsState()
            GlassTheme(themeMode) {
                val ringing by RingService.ringing.collectAsState()
                LaunchedEffect(ringing) { if (ringing == null) finish() }
                RingScreen(
                    alarmId = ringing?.alarmId ?: initialAlarmId,
                    triggerDelayMs = ringing?.triggerDelayMs ?: 0L,
                    onAction = { action, alarmId ->
                        RingService.send(this, action, alarmId)
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = intent.getLongExtra(RingService.EXTRA_ALARM_ID, -1)
        if (id != -1L) {
            initialAlarmId = id
            RingService.onRingActivityShown(this, id)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val currentId = RingService.ringing.value?.alarmId ?: initialAlarmId
        val action = hardwareKeyAction(keyCode, currentId)
        if (action != null) {
            if (event.repeatCount == 0) {
                DiagLog.log("闹钟#$currentId 响铃界面收到实体按键 keyCode=$keyCode -> $action")
                RingService.send(this, action, currentId)
                finish()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onDestroy() {
        if (isFinishing) shown = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var shown = false
            private set

        internal fun hardwareKeyAction(keyCode: Int, alarmId: Long): String? = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP ->
                if (alarmId == RingService.TEST_ALARM_ID) RingService.ACTION_DISMISS else RingService.ACTION_SNOOZE
            KeyEvent.KEYCODE_VOLUME_DOWN ->
                if (alarmId == RingService.TEST_ALARM_ID) RingService.ACTION_DISMISS else RingService.ACTION_END_WINDOW
            else -> null
        }
    }
}

@Composable
private fun RingScreen(alarmId: Long, triggerDelayMs: Long = 0L, onAction: (String, Long) -> Unit) {
    val context = LocalContext.current
    val app = remember(context) { App.of(context) }
    val alarms by app.store.alarms.collectAsState()
    val alarm = remember(alarms, alarmId) { alarms.firstOrNull { it.id == alarmId } }
    val zoneState by app.settings.zone.collectAsState()
    val zone = remember(alarm?.zoneId, zoneState.activeId) {
        val appZone = app.settings.alarmZone()
        alarm?.let { NextTriggerCalculator.zoneOf(it, appZone) } ?: appZone
    }
    val zoneName = remember(zone) { placeName(zone) }
    val windowDesc = remember(alarm) { alarm?.let(::describeWindow) }
    val timeText = remember(zone) { mutableStateOf(LocalTime.now(zone).hm()) }
    LaunchedEffect(zone) {
        while (true) {
            timeText.value = LocalTime.now(zone).hm()
            val waitMs = (60_000L - System.currentTimeMillis() % 60_000L).coerceIn(500L, 60_000L)
            delay(waitMs)
        }
    }

    val isTest = alarmId == RingService.TEST_ALARM_ID
    val testDesc = if (triggerDelayMs > RingPopupPolicy.MAX_ACCEPTABLE_DELAY_MS) {
        "已弹出，但唤醒延迟 ${String.format(Locale.US, "%.1f", triggerDelayMs / 1000.0)} 秒（超过 2 秒）"
    } else {
        "弹出成功 · 防拦截配置已生效"
    }
    RingScreenContent(
        zoneName = zoneName,
        timeText = timeText.value,
        label = if (isTest) "锁屏模拟响铃测试" else alarm?.label?.ifBlank { "闹钟" } ?: "闹钟",
        windowDesc = if (isTest) testDesc else windowDesc,
        snoozeMinutes = alarm?.snoozeMinutes ?: 5,
        showSnooze = !isTest,
        showEndWindow = !isTest && alarm?.mode == AlarmMode.REPEAT_IN_WINDOW,
        showSkip = isTest || alarm == null || alarm.mode == AlarmMode.FIXED,
        dismissSecondaryLabel = if (isTest) "结束测试" else "跳过",
        onDismiss = { onAction(RingService.ACTION_DISMISS, alarmId) },
        onSnooze = { onAction(RingService.ACTION_SNOOZE, alarmId) },
        onEndWindow = { onAction(RingService.ACTION_END_WINDOW, alarmId) },
    )
}

@Composable
private fun RingScreenContent(
    zoneName: String,
    timeText: String,
    label: String,
    windowDesc: String?,
    snoozeMinutes: Int,
    showSnooze: Boolean = true,
    showEndWindow: Boolean,
    showSkip: Boolean,
    dismissSecondaryLabel: String = "跳过",
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onEndWindow: () -> Unit,
) {
    val backgroundLayer = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .navigationBarsPadding(),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = maxHeight)
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.height(16.dp))
                    GlassCard(
                        Modifier.fillMaxWidth(),
                        shape = cardShape(32.dp),
                        fill = Glass.FillSoft,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            zoneName,
                            fontSize = 13.sp,
                            color = Glass.InkSoft,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            timeText,
                            style = clockStyle(84.sp, FontWeight.ExtraLight),
                            color = Glass.Ink,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        GlassDivider(Modifier.padding(vertical = 6.dp))
                        Text(
                            label,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Glass.Ink,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                        )
                        if (windowDesc != null) {
                            Text(
                                windowDesc,
                                fontSize = 14.sp,
                                color = Glass.InkSoft,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SlideToDismissButton(
                            onDismiss = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                        )
                        if (showSnooze) {
                            LiquidButton(
                                onClick = onSnooze,
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                            ) {
                                Text("贪睡 $snoozeMinutes 分钟", fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        if (showEndWindow) {
                            LiquidButton(
                                onClick = onEndWindow,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                            ) {
                                Text("结束本轮（今天这个时段不再响）", fontSize = 14.sp, color = Glass.InkSoft)
                            }
                        } else if (showSkip) {
                            LiquidButton(
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                            ) {
                                Text(dismissSecondaryLabel, fontSize = 15.sp, color = Glass.InkSoft)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun RingScreenPreview() {
    val sample = Alarm(
        label = "起床闹钟",
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(7, 0),
        windowEnd = LocalTime.of(7, 30),
        intervalMinutes = 5,
        snoozeMinutes = 5,
    )
    GlassTheme {
        RingScreenContent(
            zoneName = "上海",
            timeText = "07:15",
            label = sample.label,
            windowDesc = describeWindow(sample),
            snoozeMinutes = sample.snoozeMinutes,
            showEndWindow = true,
            showSkip = false,
            onDismiss = {},
            onSnooze = {},
            onEndWindow = {},
        )
    }
}

@Composable
private fun SlideToDismissButton(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val thumbSize = 50.dp
    val innerPadding = 4.dp

    BoxWithConstraints(
        modifier = modifier
            .shadow(10.dp, PillShape, spotColor = Glass.Shadow)
            .clip(PillShape)
            .background(Glass.ButtonFill)
            .border(0.8.dp, Glass.Rim, PillShape)
            .padding(innerPadding)
            .semantics { contentDescription = "向右滑动关闭闹钟" },
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxOffsetPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
        var offsetPx by remember { mutableFloatStateOf(0f) }
        var dismissed by remember { mutableStateOf(false) }
        var resetJob by remember { mutableStateOf<Job?>(null) }
        val clampedOffsetPx = offsetPx.coerceIn(0f, maxOffsetPx)
        val progress = (clampedOffsetPx / maxOffsetPx).coerceIn(0f, 1f)

        Text(
            text = "向右滑动关闭",
            color = Glass.Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.Center)
                .alpha((1f - progress * 1.4f).coerceIn(0f, 1f)),
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(clampedOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .shadow(4.dp, PillShape)
                .clip(PillShape)
                .background(Glass.Accent)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        if (dismissed) return@rememberDraggableState
                        resetJob?.cancel()
                        val next = (offsetPx + delta).coerceIn(0f, maxOffsetPx)
                        offsetPx = next
                        if (next >= maxOffsetPx * 0.96f) {
                            dismissed = true
                            offsetPx = maxOffsetPx
                            currentOnDismiss()
                        }
                    },
                    onDragStarted = {
                        resetJob?.cancel()
                    },
                    onDragStopped = {
                        if (dismissed) return@draggable
                        if (offsetPx >= maxOffsetPx * 0.78f) {
                            dismissed = true
                            offsetPx = maxOffsetPx
                            currentOnDismiss()
                        } else {
                            val start = offsetPx
                            resetJob?.cancel()
                            resetJob = scope.launch {
                                animate(
                                    initialValue = start,
                                    targetValue = 0f,
                                    animationSpec = tween(220),
                                ) { value, _ ->
                                    offsetPx = value
                                }
                            }
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                GlassIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = Glass.OnAccent,
            )
        }
    }
}
