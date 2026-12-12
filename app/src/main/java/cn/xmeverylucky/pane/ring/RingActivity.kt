package cn.xmeverylucky.pane.ring

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.RingBehavior
import cn.xmeverylucky.pane.format.describeWindow
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.region.withRegionLocale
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
import cn.xmeverylucky.pane.ui.glassBackground
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

class RingActivity : ComponentActivity() {

    private val instanceToken: Long = tracker.nextToken()
    private var initialAlarmId by mutableLongStateOf(-1L)
    private var safeguardNudgeSeq by mutableIntStateOf(0)
    private var isStarted = false

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase.withRegionLocale())
    }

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
        setContent {
            val themeMode by App.of(this).settings.themeMode.collectAsState()
            GlassTheme(themeMode) {
                val ringing by RingService.ringing.collectAsState()
                LaunchedEffect(ringing) { if (ringing == null) finish() }
                BackHandler(enabled = true) {
                    val currentRinging = ringing
                    if (currentRinging == null) {
                        finish()
                        return@BackHandler
                    }
                    val currentId = currentRinging.alarmId
                    val isTest = currentId == RingService.TEST_ALARM_ID
                    val app = App.of(this@RingActivity)
                    val alarm = if (isTest) null else app.store.get(currentId)
                    val behavior = currentRinging.behavior
                    val action = resolveBackAction(alarm, isTest, behavior)
                    if (action != null) {
                        DiagLog.log("Alarm#$currentId RingActivity back gesture -> $action")
                        RingService.send(
                            context = this@RingActivity,
                            action = action,
                            alarmId = currentId,
                            forceStop = action == RingService.ACTION_DISMISS,
                        )
                        finish()
                    } else {
                        DiagLog.log("Alarm#$currentId RingActivity back gesture blocked by final window safeguard")
                        safeguardNudgeSeq += 1
                    }
                }
                RingScreen(
                    alarmId = ringing?.alarmId ?: initialAlarmId,
                    triggerDelayMs = ringing?.triggerDelayMs ?: 0L,
                    ringingBehavior = ringing?.behavior,
                    safeguardNudgeSeq = safeguardNudgeSeq,
                    onAction = { action, alarmId, forceStop ->
                        RingService.send(this, action, alarmId, forceStop = forceStop)
                        finish()
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        isStarted = true
        val activeId = currentAlarmId()
        tracker.onStart(instanceToken, activeId)
        DiagLog.log("Alarm#$activeId RingActivity displayed")
        if (activeId != -1L) {
            RingService.onRingActivityShown(this, activeId)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = intent.getLongExtra(RingService.EXTRA_ALARM_ID, -1)
        if (id != -1L) {
            initialAlarmId = id
            if (isStarted) {
                tracker.onUpdateAlarm(instanceToken, id)
                DiagLog.log("Alarm#$id RingActivity updated in foreground")
                RingService.onRingActivityShown(this, id)
            }
        }
    }

    override fun onStop() {
        isStarted = false
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        tracker.onStop(
            token = instanceToken,
            alarmId = currentAlarmId(),
            isInteractive = interactive,
            isChangingConfigurations = isChangingConfigurations,
            isFinishing = isFinishing,
            nowElapsedMs = SystemClock.elapsedRealtime(),
        )
        super.onStop()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            val currentRinging = RingService.ringing.value
            val currentId = currentRinging?.alarmId ?: initialAlarmId
            val isTest = currentId == RingService.TEST_ALARM_ID
            val app = App.of(this)
            val alarm = if (isTest) null else app.store.get(currentId)
            val behavior = currentRinging?.behavior ?: NextTriggerCalculator.evaluateRingBehavior(
                alarm = alarm,
                isTest = isTest,
                firedAt = currentRinging?.firedAt ?: Instant.now(),
                defaultZone = app.settings.alarmZone(),
            )
            val action = hardwareKeyAction(keyCode, alarm, isTest, behavior)
            if (event.repeatCount == 0) {
                if (action != null) {
                    DiagLog.log("Alarm#$currentId RingActivity hardware key=$keyCode -> $action")
                    RingService.send(
                        context = this,
                        action = action,
                        alarmId = currentId,
                        forceStop = action == RingService.ACTION_DISMISS,
                    )
                    finish()
                } else {
                    // 时段闹钟最后一次兜底期间拦截音量键并提醒用户滑动关闭，防止误调低系统闹钟音量
                    DiagLog.log("Alarm#$currentId RingActivity hardware key=$keyCode blocked by final window safeguard")
                    safeguardNudgeSeq += 1
                }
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
        isStarted = false
        tracker.onDestroy(instanceToken)
        super.onDestroy()
    }

    private fun currentAlarmId(): Long =
        RingService.ringing.value?.alarmId ?: initialAlarmId

    companion object {
        private val tracker = RingActivityTracker()

        fun launchIntent(context: Context, alarmId: Long): Intent =
            Intent(context, RingActivity::class.java)
                .putExtra(RingService.EXTRA_ALARM_ID, alarmId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)

        internal fun isForegroundFor(alarmId: Long): Boolean =
            tracker.isForegroundFor(alarmId)

        internal fun consumeForegroundForScreenOff(alarmId: Long, nowElapsedMs: Long): Boolean =
            tracker.consumeForegroundForScreenOff(alarmId, nowElapsedMs)

        internal fun onScreenOn() {
            tracker.onScreenOn()
        }

        internal fun clearPendingScreenOff() {
            tracker.clearPendingScreenOff()
        }

        /**
         * 统一返回键 / 侧滑手势路由：
         * - 测试闹钟、习惯打卡闹钟、时段重复非末次、不可贪睡闹钟：直接停铃并关闭页面
         * - 普通单次可贪睡闹钟：映射为贪睡并关闭页面，绝不允许界面消失而后台持续狂响
         * - 时段闹钟末次兜底期：返回 null 拦截返回手势并晃动提示滑动关闭
         */
        internal fun resolveBackAction(
            alarm: Alarm?,
            isTest: Boolean,
            behavior: RingBehavior,
        ): String? = when {
            isTest -> RingService.ACTION_DISMISS
            alarm == null -> RingService.ACTION_DISMISS
            behavior.isFinalWindowSafeguard -> null
            alarm.habitType != HabitType.NONE -> RingService.ACTION_DISMISS
            alarm.mode == AlarmMode.REPEAT_IN_WINDOW -> RingService.ACTION_DISMISS
            !behavior.canSnooze -> RingService.ACTION_DISMISS
            else -> RingService.ACTION_SNOOZE
        }

        /**
         * 统一实体按键（音量+ / 音量- / 亮屏电源键）路由：
         * - 测试闹钟、习惯打卡闹钟、普通时段闹钟非末次：关闭本次响铃（不触发贪睡）
         * - 普通单次闹钟（准时响 / 随机一次）：停铃并自动触发整分贪睡兜底
         * - 普通时段闹钟末次兜底：完全禁用实体按键，返回 null 强制滑动关闭
         */
        internal fun resolveHardwareKeyAction(
            alarm: Alarm?,
            isTest: Boolean,
            behavior: RingBehavior,
        ): String? = when {
            isTest -> RingService.ACTION_DISMISS
            alarm == null -> RingService.ACTION_DISMISS
            behavior.isFinalWindowSafeguard -> null
            alarm.habitType != HabitType.NONE -> RingService.ACTION_DISMISS
            alarm.mode == AlarmMode.REPEAT_IN_WINDOW -> RingService.ACTION_DISMISS
            !behavior.canSnooze -> RingService.ACTION_DISMISS
            else -> RingService.ACTION_SNOOZE
        }

        internal fun hardwareKeyAction(
            keyCode: Int,
            alarm: Alarm?,
            isTest: Boolean,
            behavior: RingBehavior,
        ): String? = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN ->
                resolveHardwareKeyAction(alarm, isTest, behavior)
            else -> null
        }
    }
}

@Composable
private fun RingScreen(
    alarmId: Long,
    triggerDelayMs: Long = 0L,
    ringingBehavior: RingBehavior? = null,
    safeguardNudgeSeq: Int = 0,
    onAction: (String, Long, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val app = remember(context) { App.of(context) }
    val alarms by app.store.alarms.collectAsState()
    val alarm = remember(alarms, alarmId) { alarms.firstOrNull { it.id == alarmId } }
    val zoneState by app.settings.zone.collectAsState()
    val appZone = remember(zoneState.activeId) { app.settings.alarmZone() }
    val zone = remember(alarm?.zoneId, appZone) {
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
    val behavior = remember(ringingBehavior, alarm, isTest, appZone) {
        ringingBehavior ?: NextTriggerCalculator.evaluateRingBehavior(alarm, isTest, Instant.now(), appZone)
    }
    val testDesc = if (triggerDelayMs > RingPopupPolicy.MAX_ACCEPTABLE_DELAY_MS) {
        stringResource(
            R.string.ring_test_delayed_format,
            String.format(Locale.US, "%.1f", triggerDelayMs / 1000.0),
        )
    } else {
        stringResource(R.string.ring_test_passed_desc)
    }
    val defaultAlarmLabel = stringResource(R.string.alarm_default_label)
    RingScreenContent(
        zoneName = zoneName,
        timeText = timeText.value,
        label = if (isTest) stringResource(R.string.lock_test_screen_title) else alarm?.label?.ifBlank { defaultAlarmLabel } ?: defaultAlarmLabel,
        windowDesc = if (isTest) testDesc else windowDesc,
        snoozeMinutes = alarm?.snoozeMinutes ?: 5,
        showSnooze = !isTest && behavior.canSnooze,
        showEndWindow = !isTest && alarm?.mode == AlarmMode.REPEAT_IN_WINDOW && !behavior.isFinalWindowSafeguard && behavior.canSnooze,
        showSkip = isTest,
        isFinalWindowSafeguard = behavior.isFinalWindowSafeguard,
        safeguardNudgeSeq = safeguardNudgeSeq,
        dismissSecondaryLabel = stringResource(if (isTest) R.string.ring_end_test else R.string.ring_skip),
        onDismiss = { onAction(RingService.ACTION_DISMISS, alarmId, true) },
        onSnooze = { onAction(RingService.ACTION_SNOOZE, alarmId, false) },
        onEndWindow = { onAction(RingService.ACTION_END_WINDOW, alarmId, false) },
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
    isFinalWindowSafeguard: Boolean = false,
    safeguardNudgeSeq: Int = 0,
    dismissSecondaryLabel: String = stringResource(R.string.ring_skip),
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onEndWindow: () -> Unit,
) {
    val backgroundLayer = rememberLayerBackdrop()
    val bannerScale = remember { Animatable(1f) }
    val bannerShakeDp = remember { Animatable(0f) }
    LaunchedEffect(safeguardNudgeSeq) {
        if (safeguardNudgeSeq > 0) {
            launch {
                bannerScale.animateTo(1.04f, tween(90))
                bannerScale.animateTo(1f, tween(160))
            }
            bannerShakeDp.snapTo(0f)
            bannerShakeDp.animateTo(-10f, tween(45))
            bannerShakeDp.animateTo(10f, tween(55))
            bannerShakeDp.animateTo(-6f, tween(50))
            bannerShakeDp.animateTo(6f, tween(45))
            bannerShakeDp.animateTo(0f, tween(45))
        }
    }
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
                        if (isFinalWindowSafeguard) {
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(x = bannerShakeDp.value.dp)
                                    .scale(bannerScale.value),
                                shape = cardShape(20.dp),
                                fill = Glass.WarningFill,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Shield,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Glass.WarningInk,
                                    )
                                    Text(
                                        text = stringResource(R.string.ring_final_safeguard_banner),
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Glass.WarningInk,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        SlideToDismissButton(
                            onDismiss = onDismiss,
                            modifier = Modifier.fillMaxWidth().height(58.dp),
                        )
                        if (showSnooze) {
                            LiquidButton(
                                onClick = onSnooze,
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                            ) {
                                Text(
                                    stringResource(R.string.ring_snooze_button_format, snoozeMinutes),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (showEndWindow) {
                            LiquidButton(
                                onClick = onEndWindow,
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                            ) {
                                Text(
                                    stringResource(R.string.ring_end_window_button),
                                    fontSize = 14.sp,
                                    color = Glass.InkSoft,
                                )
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
        label = "Morning",
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(7, 0),
        windowEnd = LocalTime.of(7, 30),
        intervalMinutes = 5,
        snoozeMinutes = 5,
    )
    GlassTheme {
        RingScreenContent(
            zoneName = "Shanghai",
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
    val slideAccessibility = stringResource(R.string.ring_slide_to_dismiss_a11y)

    BoxWithConstraints(
        modifier = modifier
            .shadow(10.dp, PillShape, spotColor = Glass.Shadow)
            .clip(PillShape)
            .background(Glass.ButtonFill)
            .border(0.8.dp, Glass.Rim, PillShape)
            .padding(innerPadding)
            .semantics { contentDescription = slideAccessibility },
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxOffsetPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
        var offsetPx by remember { mutableFloatStateOf(0f) }
        var dismissed by remember { mutableStateOf(false) }
        var resetJob by remember { mutableStateOf<Job?>(null) }
        val clampedOffsetPx = offsetPx.coerceIn(0f, maxOffsetPx)
        val progress = (clampedOffsetPx / maxOffsetPx).coerceIn(0f, 1f)

        Text(
            text = stringResource(R.string.ring_slide_to_dismiss),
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
