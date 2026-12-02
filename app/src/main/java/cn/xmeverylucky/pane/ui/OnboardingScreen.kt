package cn.xmeverylucky.pane.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.formatRemaining
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.TestRingOutcome
import cn.xmeverylucky.pane.ring.TestRingResult
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

private enum class OnboardingScene {
    WAKE_UP,
    WATER,
}

private enum class QuickTimeTarget {
    WAKE_START,
    WATER_START,
    WATER_END,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    permissions: ReliabilityPermissionState,
    alarmZone: ZoneId,
    existingAlarmCount: Int,
    testScheduledAt: Instant?,
    testResult: TestRingResult?,
    isReplay: Boolean = false,
    createWakeUpTemplate: () -> Alarm,
    createWaterTemplate: () -> Alarm,
    onSaveAlarm: (Alarm) -> Alarm,
    onStartLockScreenTest: () -> Unit,
    onCancelLockScreenTest: () -> Unit,
    onDismissReliabilityGuide: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onFinish: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val backgroundLayer = rememberLayerBackdrop()

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var selectedScene by rememberSaveable { mutableStateOf(OnboardingScene.WAKE_UP) }
    var savedAlarmId by rememberSaveable { mutableStateOf<Long?>(null) }

    var wakeUpDraft by remember { mutableStateOf(createWakeUpTemplate()) }
    var waterDraft by remember { mutableStateOf(createWaterTemplate()) }
    var timePickerTarget by remember { mutableStateOf<QuickTimeTarget?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var savingInFlight by remember { mutableStateOf(false) }

    val previewOnlyReplay = isReplay && existingAlarmCount > 0

    fun finishSafely(markReliabilityDismissed: Boolean = false) {
        if (testScheduledAt != null) {
            onCancelLockScreenTest()
        }
        if (markReliabilityDismissed) {
            onDismissReliabilityGuide()
        }
        onFinish()
    }

    BackHandler(enabled = currentStep > 0) {
        currentStep = (currentStep - 1).coerceAtLeast(0)
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                // 顶部栏：返回 + 3 段式步骤进度条 + 跳过
                OnboardingTopBar(
                    currentStep = currentStep,
                    isReplay = isReplay,
                    onBack = { currentStep = (currentStep - 1).coerceAtLeast(0) },
                    onSkip = { finishSafely() },
                )

                Spacer(Modifier.height(6.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(240))) togetherWith
                                (slideOutHorizontally(tween(240)) { -it / 4 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(280)) { -it / 3 } + fadeIn(tween(240))) togetherWith
                                (slideOutHorizontally(tween(240)) { it / 4 } + fadeOut(tween(180)))
                        }
                    },
                    label = "onboardingStep",
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) { step ->
                    when (step) {
                        0 -> OnboardingStep1CreateAlarm(
                            scene = selectedScene,
                            wakeUpDraft = wakeUpDraft,
                            waterDraft = waterDraft,
                            previewOnlyReplay = previewOnlyReplay,
                            saveFeedback = saveFeedback,
                            savingInFlight = savingInFlight,
                            onSelectScene = { selectedScene = it },
                            onUpdateWakeUp = { wakeUpDraft = it },
                            onUpdateWater = { waterDraft = it },
                            onOpenTimePicker = { timePickerTarget = it },
                            onPrimaryAction = {
                                if (savingInFlight) return@OnboardingStep1CreateAlarm
                                if (previewOnlyReplay) {
                                    currentStep = 1
                                    return@OnboardingStep1CreateAlarm
                                }
                                savingInFlight = true
                                val baseDraft = if (selectedScene == OnboardingScene.WAKE_UP) wakeUpDraft else waterDraft
                                val toSave = savedAlarmId?.let { baseDraft.copy(id = it) } ?: baseDraft
                                val saved = onSaveAlarm(toSave)
                                savedAlarmId = saved.id
                                val now = Instant.now()
                                val next = NextTriggerCalculator.nextIncludingSnooze(saved, now, alarmZone)
                                saveFeedback = if (next != null) {
                                    context.getString(
                                        R.string.onboarding_step1_saved_format,
                                        formatRemaining(now, next),
                                    )
                                } else {
                                    context.getString(R.string.onboarding_step1_saved_fallback)
                                }
                                scope.launch {
                                    delay(820)
                                    saveFeedback = null
                                    savingInFlight = false
                                    currentStep = 1
                                }
                            },
                        )

                        1 -> OnboardingStep2Permissions(
                            permissions = permissions,
                            onRequestNotification = onRequestNotification,
                            onRequestExactAlarm = onRequestExactAlarm,
                            onRequestFullScreen = onRequestFullScreen,
                            onOpenBackgroundRun = onOpenBackgroundRun,
                            onOpenAutostart = onOpenAutostart,
                            onOpenLockScreenNotification = onOpenLockScreenNotification,
                            onOpenBackgroundPopup = onOpenBackgroundPopup,
                            onNextStep = { currentStep = 2 },
                            onSkipToHome = { finishSafely() },
                        )

                        else -> OnboardingStep3LockTest(
                            permissions = permissions,
                            testScheduledAt = testScheduledAt,
                            testResult = testResult,
                            isReplay = isReplay,
                            onStartTest = onStartLockScreenTest,
                            onCancelTest = onCancelLockScreenTest,
                            onRequestNotification = onRequestNotification,
                            onRequestExactAlarm = onRequestExactAlarm,
                            onRequestFullScreen = onRequestFullScreen,
                            onOpenBackgroundRun = onOpenBackgroundRun,
                            onOpenLockScreenNotification = onOpenLockScreenNotification,
                            onOpenBackgroundPopup = onOpenBackgroundPopup,
                            onCompleteSuccess = { finishSafely(markReliabilityDismissed = true) },
                            onSkipForNow = { finishSafely(markReliabilityDismissed = false) },
                        )
                    }
                }
            }
        }
    }

    timePickerTarget?.let { target ->
        val initialTime = when (target) {
            QuickTimeTarget.WAKE_START -> wakeUpDraft.windowStart
            QuickTimeTarget.WATER_START -> waterDraft.windowStart
            QuickTimeTarget.WATER_END -> waterDraft.windowEnd ?: LocalTime.of(18, 0)
        }
        QuickTimePickerDialog(
            initial = initialTime,
            onDismiss = { timePickerTarget = null },
            onConfirm = { picked ->
                when (target) {
                    QuickTimeTarget.WAKE_START -> {
                        val oldEnd = wakeUpDraft.windowEnd
                        val span = if (oldEnd != null) {
                            val raw = Duration.between(wakeUpDraft.windowStart, oldEnd).toMinutes()
                            (if (raw <= 0L) raw + 24 * 60 else raw).coerceIn(10L, 180L)
                        } else {
                            30L
                        }
                        wakeUpDraft = wakeUpDraft.copy(
                            windowStart = picked,
                            windowEnd = if (wakeUpDraft.mode == AlarmMode.FIXED) null else picked.plusMinutes(span),
                        )
                    }
                    QuickTimeTarget.WATER_START -> {
                        waterDraft = waterDraft.copy(windowStart = picked)
                    }
                    QuickTimeTarget.WATER_END -> {
                        waterDraft = waterDraft.copy(windowEnd = picked)
                    }
                }
                timePickerTarget = null
            },
        )
    }
}

@Composable
private fun OnboardingTopBar(
    currentStep: Int,
    isReplay: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(44.dp),
    ) {
        if (currentStep > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .clip(PillShape)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(GlassIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp), tint = Glass.InkSoft)
                Text(stringResource(R.string.onboarding_step_back), fontSize = 14.sp, color = Glass.InkSoft)
            }
        }

        // 居中 3 段式步骤进度条
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { idx ->
                val active = idx == currentStep
                val done = idx < currentStep
                val width by animateDpAsState(if (active) 24.dp else 8.dp, label = "stepBarW$idx")
                val color by animateColorAsState(
                    when {
                        active -> Glass.Accent
                        done -> Glass.SwitchOn.copy(alpha = 0.72f)
                        else -> Glass.Ink.copy(alpha = 0.16f)
                    },
                    label = "stepBarC$idx",
                )
                Box(
                    modifier = Modifier
                        .size(width = width, height = 6.dp)
                        .clip(PillShape)
                        .background(color),
                )
            }
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier.align(Alignment.CenterEnd),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                stringResource(if (isReplay) R.string.onboarding_done else R.string.onboarding_skip),
                fontSize = 14.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

// =================================================================================================
// Step 1 · 建第一个闹钟 + 双场景微动画
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingStep1CreateAlarm(
    scene: OnboardingScene,
    wakeUpDraft: Alarm,
    waterDraft: Alarm,
    previewOnlyReplay: Boolean,
    saveFeedback: String?,
    savingInFlight: Boolean,
    onSelectScene: (OnboardingScene) -> Unit,
    onUpdateWakeUp: (Alarm) -> Unit,
    onUpdateWater: (Alarm) -> Unit,
    onOpenTimePicker: (QuickTimeTarget) -> Unit,
    onPrimaryAction: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_step1_title),
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Glass.Ink,
            )

            // 顶部双场景分段胶囊：[ 时段起床（默认） | 喝水轻提醒 ]
            SceneToggleCapsule(
                selected = scene,
                onSelect = onSelectScene,
            )

            // 联动纯 Compose 微动画区
            AnimatedContent(
                targetState = scene,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "sceneAnimSwitch",
            ) { currentScene ->
                when (currentScene) {
                    OnboardingScene.WAKE_UP -> WakeUpPreviewAnimation(
                        mode = wakeUpDraft.mode,
                        startTime = wakeUpDraft.windowStart,
                        endTime = wakeUpDraft.windowEnd ?: wakeUpDraft.windowStart.plusMinutes(30),
                        intervalMinutes = wakeUpDraft.intervalMinutes,
                    )
                    OnboardingScene.WATER -> WaterHabitPreviewAnimation()
                }
            }

            if (previewOnlyReplay) {
                Text(
                    text = stringResource(R.string.onboarding_step1_replay_hint),
                    fontSize = 12.sp,
                    color = Glass.InkSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape(14.dp))
                        .background(Glass.FillSubtle)
                        .border(0.6.dp, Glass.Rim, cardShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            // 轻量快捷配置卡（绝不嵌入完整 AlarmEditScreen）
            AnimatedContent(
                targetState = scene,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                label = "sceneConfigSwitch",
            ) { currentScene ->
                when (currentScene) {
                    OnboardingScene.WAKE_UP -> WakeUpQuickConfigCard(
                        draft = wakeUpDraft,
                        onChange = onUpdateWakeUp,
                        onPickStart = { onOpenTimePicker(QuickTimeTarget.WAKE_START) },
                    )
                    OnboardingScene.WATER -> WaterQuickConfigCard(
                        draft = waterDraft,
                        onChange = onUpdateWater,
                        onPickStart = { onOpenTimePicker(QuickTimeTarget.WATER_START) },
                        onPickEnd = { onOpenTimePicker(QuickTimeTarget.WATER_END) },
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 保存反馈或主按钮
        AnimatedContent(
            targetState = saveFeedback,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
            label = "saveFeedbackBar",
        ) { feedback ->
            if (feedback != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(PillShape)
                        .background(Glass.SuccessFill)
                        .border(0.8.dp, Glass.SuccessInk.copy(alpha = 0.3f), PillShape)
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        GlassIcons.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = Glass.SuccessInk,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = feedback,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Glass.SuccessInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                LiquidButton(
                    onClick = { if (!savingInFlight) onPrimaryAction() },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    tint = if (scene == OnboardingScene.WATER && !previewOnlyReplay) Glass.WaterBlue else Glass.Accent,
                ) {
                    Text(
                        text = stringResource(
                            when {
                                previewOnlyReplay -> R.string.onboarding_step1_next_preview
                                scene == OnboardingScene.WATER -> R.string.onboarding_step1_save_water
                                else -> R.string.onboarding_step1_save_wakeup
                            },
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneToggleCapsule(
    selected: OnboardingScene,
    onSelect: (OnboardingScene) -> Unit,
) {
    // 默认「时段起床」态下，给「喝水轻提醒」胶囊克制的呼吸水滴/微光提示
    val breathe = rememberInfiniteTransition(label = "waterHintBreathe")
    val dropScale by breathe.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dropScale",
    )
    val glowAlpha by breathe.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glowAlpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(Glass.SegmentTrack)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val wakeSelected = selected == OnboardingScene.WAKE_UP
        val waterSelected = selected == OnboardingScene.WATER

        // 胶囊 1：时段起床
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .then(if (wakeSelected) Modifier.shadow(2.dp, PillShape, spotColor = Glass.Shadow) else Modifier)
                .clip(PillShape)
                .background(if (wakeSelected) Glass.SegmentActive else Color.Transparent)
                .clickable(role = Role.Tab, onClick = { onSelect(OnboardingScene.WAKE_UP) })
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                GlassIcons.Clock,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = if (wakeSelected) Glass.Ink else Glass.InkSoft,
            )
            BasicText(
                text = stringResource(R.string.onboarding_step1_scene_wakeup),
                style = TextStyle(
                    fontSize = 13.5.sp,
                    fontWeight = if (wakeSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (wakeSelected) Glass.Ink else Glass.InkSoft,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 13.5.sp),
            )
        }

        // 胶囊 2：喝水轻提醒（未选中时带克制呼吸水滴 + 微光点）
        Row(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .then(if (waterSelected) Modifier.shadow(2.dp, PillShape, spotColor = Glass.Shadow) else Modifier)
                .clip(PillShape)
                .background(if (waterSelected) Glass.SegmentActive else Color.Transparent)
                .clickable(role = Role.Tab, onClick = { onSelect(OnboardingScene.WATER) })
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                GlassIcons.WaterDrop,
                contentDescription = null,
                modifier = Modifier
                    .size(14.dp)
                    .scale(if (wakeSelected) dropScale else 1f),
                tint = Glass.WaterBlue,
            )
            BasicText(
                text = stringResource(R.string.onboarding_step1_scene_water),
                style = TextStyle(
                    fontSize = 13.5.sp,
                    fontWeight = if (waterSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (waterSelected) Glass.Ink else Glass.InkSoft,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 13.5.sp),
            )
            if (wakeSelected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(glowAlpha)
                        .clip(CircleShape)
                        .background(Glass.WaterBlue),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WakeUpQuickConfigCard(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onPickStart: () -> Unit,
) {
    val quickTimes = remember {
        listOf(
            LocalTime.of(6, 30),
            LocalTime.of(7, 0),
            LocalTime.of(7, 30),
            LocalTime.of(8, 0),
        )
    }
    val intervals = remember { listOf(5, 10, 15) }
    val endTime = draft.windowEnd ?: draft.windowStart.plusMinutes(30)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 时间行：大号时间点击微调 + 快捷时间胶囊
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedRectangle(12.dp))
                    .clickable(role = Role.Button, onClick = onPickStart)
                    .padding(vertical = 2.dp, horizontal = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step1_time_label),
                    fontSize = 11.5.sp,
                    color = Glass.InkSoft,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = draft.windowStart.hm(),
                        style = clockStyle(34.sp, FontWeight.Light),
                        color = Glass.Ink,
                    )
                    if (draft.mode != AlarmMode.FIXED) {
                        Text(
                            text = " – ${endTime.hm()}",
                            style = clockStyle(18.sp, FontWeight.Light),
                            color = Glass.InkSoft,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                quickTimes.forEach { t ->
                    val selected = draft.windowStart == t
                    QuickChoiceChip(
                        label = t.hm(),
                        selected = selected,
                        onClick = {
                            onChange(
                                draft.copy(
                                    windowStart = t,
                                    windowEnd = if (draft.mode == AlarmMode.FIXED) null else t.plusMinutes(30),
                                ),
                            )
                        },
                    )
                }
            }
        }

        GlassDivider()

        // 模式切换（同步联动微动画）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_mode_label),
                fontSize = 11.5.sp,
                color = Glass.InkSoft,
            )
            GlassSegmentedSelector(
                options = listOf(
                    AlarmMode.REPEAT_IN_WINDOW to stringResource(R.string.onboarding_step1_mode_repeat),
                    AlarmMode.RANDOM_IN_WINDOW to stringResource(R.string.onboarding_step1_mode_random),
                    AlarmMode.FIXED to stringResource(R.string.onboarding_step1_mode_fixed),
                ),
                selected = draft.mode,
                onSelect = { mode ->
                    onChange(
                        draft.copy(
                            mode = mode,
                            windowEnd = if (mode == AlarmMode.FIXED) null else (draft.windowEnd ?: draft.windowStart.plusMinutes(30)),
                        ),
                    )
                },
            )
        }

        if (draft.mode == AlarmMode.REPEAT_IN_WINDOW) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step1_interval_label),
                    fontSize = 12.sp,
                    color = Glass.InkSoft,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    intervals.forEach { min ->
                        QuickChoiceChip(
                            label = stringResource(R.string.edit_interval_value_format, min),
                            selected = draft.intervalMinutes == min,
                            onClick = { onChange(draft.copy(intervalMinutes = min)) },
                        )
                    }
                }
            }
        }

        GlassDivider()

        // 周期切换（cn 支持法定工作日含调休，global 为周一至周五/每天/周末）
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_cycle_label),
                fontSize = 11.5.sp,
                color = Glass.InkSoft,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (RegionConfig.supportsHolidaySchedule) {
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_cn_workday),
                        selected = draft.scheduleMode == ScheduleMode.CN_WORKDAY,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.CN_WORKDAY, weekdays = 0)) },
                    )
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_everyday),
                        selected = draft.scheduleMode == ScheduleMode.WEEKDAYS && draft.weekdays == Alarm.EVERYDAY,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.WEEKDAYS, weekdays = Alarm.EVERYDAY)) },
                    )
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_mon_fri),
                        selected = draft.scheduleMode == ScheduleMode.WEEKDAYS && draft.weekdays == Alarm.MON_TO_FRI,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.WEEKDAYS, weekdays = Alarm.MON_TO_FRI)) },
                    )
                } else {
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_mon_fri),
                        selected = draft.scheduleMode == ScheduleMode.WEEKDAYS && draft.weekdays == Alarm.MON_TO_FRI,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.WEEKDAYS, weekdays = Alarm.MON_TO_FRI)) },
                    )
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_everyday),
                        selected = draft.scheduleMode == ScheduleMode.WEEKDAYS && draft.weekdays == Alarm.EVERYDAY,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.WEEKDAYS, weekdays = Alarm.EVERYDAY)) },
                    )
                    QuickChoiceChip(
                        label = stringResource(R.string.onboarding_step1_cycle_weekend),
                        selected = draft.scheduleMode == ScheduleMode.WEEKDAYS && draft.weekdays == Alarm.SAT_SUN,
                        onClick = { onChange(draft.copy(scheduleMode = ScheduleMode.WEEKDAYS, weekdays = Alarm.SAT_SUN)) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaterQuickConfigCard(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
) {
    val presets = remember {
        listOf(
            LocalTime.of(9, 0) to LocalTime.of(18, 0),
            LocalTime.of(9, 0) to LocalTime.of(21, 0),
            LocalTime.of(10, 0) to LocalTime.of(19, 0),
        )
    }
    val intervals = remember { listOf(45, 60, 90, 120) }
    val endTime = draft.windowEnd ?: LocalTime.of(18, 0)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_water_range_label),
                fontSize = 11.5.sp,
                color = Glass.InkSoft,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = draft.windowStart.hm(),
                    style = clockStyle(30.sp, FontWeight.Light),
                    color = Glass.Ink,
                    modifier = Modifier
                        .clip(RoundedRectangle(10.dp))
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, RoundedRectangle(10.dp))
                        .clickable(role = Role.Button, onClick = onPickStart)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Text("–", fontSize = 18.sp, color = Glass.InkSoft)
                Text(
                    text = endTime.hm(),
                    style = clockStyle(30.sp, FontWeight.Light),
                    color = Glass.Ink,
                    modifier = Modifier
                        .clip(RoundedRectangle(10.dp))
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, RoundedRectangle(10.dp))
                        .clickable(role = Role.Button, onClick = onPickEnd)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                presets.forEach { (start, end) ->
                    QuickChoiceChip(
                        label = "${start.hm()}–${end.hm()}",
                        selected = draft.windowStart == start && endTime == end,
                        activeColor = Glass.WaterBlue,
                        onClick = { onChange(draft.copy(windowStart = start, windowEnd = end)) },
                    )
                }
            }
        }

        GlassDivider()

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_interval_label),
                fontSize = 11.5.sp,
                color = Glass.InkSoft,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                intervals.forEach { min ->
                    QuickChoiceChip(
                        label = stringResource(R.string.edit_interval_value_format, min),
                        selected = draft.intervalMinutes == min,
                        activeColor = Glass.WaterBlue,
                        onClick = { onChange(draft.copy(intervalMinutes = min)) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedRectangle(12.dp))
                .background(Glass.WaterTint)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                GlassIcons.WaterDrop,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Glass.WaterBlue,
            )
            Text(
                text = stringResource(R.string.onboarding_step1_water_badge),
                fontSize = 12.sp,
                color = Glass.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QuickChoiceChip(
    label: String,
    selected: Boolean,
    activeColor: Color? = null,
    onClick: () -> Unit,
) {
    val bgColor = when {
        !selected -> Glass.Chip
        activeColor != null -> activeColor
        else -> Glass.Accent
    }
    val fgColor = when {
        !selected -> Glass.Ink
        activeColor != null -> Color.White
        else -> Glass.OnAccent
    }
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = fgColor,
        maxLines = 1,
        modifier = Modifier
            .clip(PillShape)
            .background(bgColor)
            .border(0.6.dp, if (selected) Color.Transparent else Glass.Rim, PillShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickTimePickerDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.edit_time_dialog_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.common_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

// =================================================================================================
// Step 2 · 3 张横向滑动权限卡片（带微动画示意）
// =================================================================================================

@Composable
private fun OnboardingStep2Permissions(
    permissions: ReliabilityPermissionState,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onNextStep: () -> Unit,
    onSkipToHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val brandGuide = remember(context) { RegionConfig.oemSupport.brandGuide(context) }

    val card0Done = permissions.notificationGranted && permissions.ringChannelHigh
    val needsFullScreen = Build.VERSION.SDK_INT >= 34
    val card1Done = permissions.exactAlarmGranted &&
        (!needsFullScreen || permissions.fullScreenGranted) &&
        !permissions.lockScreenPopupFailed
    val card2Done = RegionConfig.showBatteryOptimizationGuide && permissions.batteryIgnoring
    // 国产 ROM 需用户手动确认「锁屏通知」和「后台弹出界面」，记录点击状态避免未看清就自动翻走
    var lockNotifChecked by rememberSaveable { mutableStateOf(!RegionConfig.showBatteryOptimizationGuide) }
    var bgPopupChecked by rememberSaveable { mutableStateOf(!RegionConfig.showBatteryOptimizationGuide) }

    val card0Ready = card0Done && lockNotifChecked
    val card1Ready = card1Done && bgPopupChecked

    val initialPage = remember {
        when {
            !card0Ready -> 0
            !card1Ready -> 1
            else -> 2
        }
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { 3 })

    // 监听权限状态从 false -> true，延迟 400ms 自动平滑翻到下一张未完成卡片
    var prevCard0 by remember { mutableStateOf(card0Ready) }
    var prevCard1 by remember { mutableStateOf(card1Ready) }

    LaunchedEffect(card0Ready) {
        if (!prevCard0 && card0Ready && pagerState.currentPage == 0) {
            delay(400)
            val nextTarget = if (!card1Ready) 1 else 2
            pagerState.animateScrollToPage(nextTarget)
        }
        prevCard0 = card0Ready
    }
    LaunchedEffect(card1Ready) {
        if (!prevCard1 && card1Ready && pagerState.currentPage == 1) {
            delay(400)
            pagerState.animateScrollToPage(2)
        }
        prevCard1 = card1Ready
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step2_title),
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Glass.Ink,
            )
            Text(
                text = stringResource(R.string.onboarding_step2_subtitle),
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = Glass.InkSoft,
            )
        }

        Spacer(Modifier.height(14.dp))

        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(horizontal = 2.dp),
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                when (page) {
                    0 -> PermissionCardNotification(
                        granted = permissions.notificationGranted,
                        ringChannelHigh = permissions.ringChannelHigh,
                        lockNotifChecked = lockNotifChecked,
                        onRequest = onRequestNotification,
                        onOpenLockScreenNotification = {
                            lockNotifChecked = true
                            onOpenLockScreenNotification()
                        },
                    )
                    1 -> PermissionCardExactAndLock(
                        exactGranted = permissions.exactAlarmGranted,
                        fullScreenGranted = permissions.fullScreenGranted,
                        needsFullScreen = needsFullScreen,
                        popupFailed = permissions.lockScreenPopupFailed,
                        bgPopupChecked = bgPopupChecked,
                        allReady = card1Ready,
                        onRequestExact = onRequestExactAlarm,
                        onRequestFullScreen = onRequestFullScreen,
                        onOpenBackgroundPopup = {
                            bgPopupChecked = true
                            onOpenBackgroundPopup()
                        },
                    )
                    else -> PermissionCardBackground(
                        brandLabel = brandGuide.brandLabel,
                        batteryIgnoring = permissions.batteryIgnoring,
                        showBatteryBadge = RegionConfig.showBatteryOptimizationGuide && permissions.batteryIgnoring,
                        onOpenBackgroundRun = onOpenBackgroundRun,
                        onOpenAutostart = onOpenAutostart,
                    )
                }
            }
        }

        // 卡片圆点指示器
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val doneFlags = listOf(card0Ready, card1Ready, card2Done)
            repeat(3) { idx ->
                val active = pagerState.currentPage == idx
                val dotW by animateDpAsState(if (active) 22.dp else 8.dp, label = "permDotW$idx")
                val dotColor by animateColorAsState(
                    when {
                        active -> Glass.Accent
                        doneFlags[idx] -> Glass.SwitchOn.copy(alpha = 0.72f)
                        else -> Glass.Ink.copy(alpha = 0.20f)
                    },
                    label = "permDotC$idx",
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(width = dotW, height = 8.dp)
                        .clip(PillShape)
                        .background(dotColor)
                        .clickable { scope.launch { pagerState.animateScrollToPage(idx) } },
                )
            }
        }

        LiquidButton(
            onClick = onNextStep,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            tint = Glass.Accent,
        ) {
            Text(
                text = stringResource(R.string.onboarding_step2_cta),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        TextButton(
            onClick = onSkipToHome,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_step2_skip),
                fontSize = 13.5.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

@Composable
private fun PermissionCardNotification(
    granted: Boolean,
    ringChannelHigh: Boolean,
    lockNotifChecked: Boolean,
    onRequest: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
) {
    val allReady = granted && ringChannelHigh && lockNotifChecked
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PermissionCardHeader(
            title = stringResource(R.string.onboarding_perm_card1_title),
            granted = allReady,
        )
        NotificationPermissionAnimation(granted = allReady)
        Text(
            text = stringResource(R.string.onboarding_perm_card1_desc),
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = Glass.InkSoft,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!granted) {
                LiquidButton(
                    onClick = onRequest,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    tint = Glass.Accent,
                ) {
                    Text(
                        stringResource(R.string.onboarding_perm_card1_btn),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            // 始终允许一键直达「闹钟响铃」锁屏通知与横幅设置（国产 ROM 无法通过 API 检测锁屏显示开关）
            LiquidButton(
                onClick = onOpenLockScreenNotification,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                tint = if (granted && (!ringChannelHigh || !lockNotifChecked)) Glass.Accent else null,
            ) {
                if (allReady) {
                    Icon(GlassIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Glass.SuccessInk)
                }
                Text(
                    stringResource(R.string.onboarding_perm_card1_btn_lock_notif),
                    fontSize = 14.sp,
                    fontWeight = if (granted && !allReady) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PermissionCardExactAndLock(
    exactGranted: Boolean,
    fullScreenGranted: Boolean,
    needsFullScreen: Boolean,
    popupFailed: Boolean,
    bgPopupChecked: Boolean,
    allReady: Boolean,
    onRequestExact: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val systemGranted = exactGranted && (!needsFullScreen || fullScreenGranted)
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PermissionCardHeader(
            title = stringResource(R.string.onboarding_perm_card2_title),
            granted = allReady,
        )
        ExactLockScreenAnimation(granted = allReady)
        Text(
            text = stringResource(R.string.onboarding_perm_card2_desc),
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = Glass.InkSoft,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniPermPill(
                label = stringResource(R.string.onboarding_perm_card2_exact_chip),
                granted = exactGranted,
                modifier = Modifier.weight(1f),
            )
            if (needsFullScreen) {
                MiniPermPill(
                    label = stringResource(R.string.onboarding_perm_card2_fullscreen_chip),
                    granted = fullScreenGranted,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!exactGranted) {
                LiquidButton(
                    onClick = onRequestExact,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    tint = Glass.Accent,
                ) {
                    Text(
                        stringResource(R.string.onboarding_perm_card2_btn_exact),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else if (needsFullScreen && !fullScreenGranted) {
                LiquidButton(
                    onClick = onRequestFullScreen,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    tint = Glass.Accent,
                ) {
                    Text(
                        stringResource(R.string.onboarding_perm_card2_btn_fullscreen),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            // 直达厂商「锁屏显示 & 后台弹出界面」设置，避免只响铃不弹关闭页
            LiquidButton(
                onClick = onOpenBackgroundPopup,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                tint = if (systemGranted && (popupFailed || !bgPopupChecked)) Glass.Accent else null,
            ) {
                if (allReady) {
                    Icon(GlassIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Glass.SuccessInk)
                }
                Text(
                    stringResource(R.string.onboarding_perm_card2_btn_bg_popup),
                    fontSize = 14.sp,
                    fontWeight = if (systemGranted && !allReady) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PermissionCardBackground(
    brandLabel: String,
    batteryIgnoring: Boolean,
    showBatteryBadge: Boolean,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PermissionCardHeader(
            title = stringResource(R.string.onboarding_perm_card3_title),
            granted = showBatteryBadge,
        )
        Text(
            text = stringResource(R.string.onboarding_perm_card3_brand_format, brandLabel),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.Ink,
            modifier = Modifier
                .clip(PillShape)
                .background(Glass.Chip)
                .border(0.6.dp, Glass.Rim, PillShape)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
        BackgroundShieldAnimation(active = showBatteryBadge)
        Text(
            text = stringResource(R.string.onboarding_perm_card3_desc),
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            color = Glass.InkSoft,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LiquidButton(
                onClick = onOpenBackgroundRun,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                tint = if (showBatteryBadge) null else Glass.Accent,
            ) {
                if (showBatteryBadge) {
                    Icon(GlassIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Glass.SuccessInk)
                }
                Text(
                    stringResource(R.string.onboarding_perm_card3_btn_bg),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            LiquidButton(
                onClick = onOpenAutostart,
                modifier = Modifier.fillMaxWidth().height(44.dp),
            ) {
                Text(
                    stringResource(R.string.onboarding_perm_card3_btn_autostart),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun PermissionCardHeader(
    title: String,
    granted: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Glass.Ink,
            modifier = Modifier.weight(1f),
        )
        if (granted) {
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(Glass.SuccessFill)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    GlassIcons.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = Glass.SuccessInk,
                )
                Text(
                    stringResource(R.string.onboarding_perm_ready),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.SuccessInk,
                )
            }
        }
    }
}

@Composable
private fun MiniPermPill(
    label: String,
    granted: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(PillShape)
            .background(if (granted) Glass.SuccessFill else Glass.FillSubtle)
            .border(0.6.dp, if (granted) Glass.SuccessInk.copy(alpha = 0.25f) else Glass.Rim, PillShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = if (granted) GlassIcons.CheckCircle else GlassIcons.Info,
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            tint = if (granted) Glass.SuccessInk else Glass.InkSoft,
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = if (granted) Glass.SuccessInk else Glass.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GrantedStateBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(PillShape)
            .background(Glass.SuccessFill)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            GlassIcons.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = Glass.SuccessInk,
        )
        Text(
            text = stringResource(R.string.onboarding_perm_granted),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.SuccessInk,
        )
    }
}

// =================================================================================================
// Step 3 · 嵌入式「10 秒锁屏实测」
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingStep3LockTest(
    permissions: ReliabilityPermissionState,
    testScheduledAt: Instant?,
    testResult: TestRingResult?,
    isReplay: Boolean,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onCompleteSuccess: () -> Unit,
    onSkipForNow: () -> Unit,
) {
    var hasStartedTestInSession by rememberSaveable { mutableStateOf(false) }
    var remainingSeconds by remember(testScheduledAt) { mutableIntStateOf(0) }
    LaunchedEffect(testScheduledAt) {
        if (testScheduledAt == null) {
            remainingSeconds = 0
            return@LaunchedEffect
        }
        hasStartedTestInSession = true
        while (true) {
            val diffMs = testScheduledAt.toEpochMilli() - System.currentTimeMillis()
            if (diffMs <= 0L) {
                remainingSeconds = 0
                break
            }
            remainingSeconds = ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            delay(250)
        }
    }

    val missingCorePerms = !permissions.notificationGranted || !permissions.exactAlarmGranted
    val missingFullScreen = Build.VERSION.SDK_INT >= 34 && !permissions.fullScreenGranted
    val isCountingDown = remainingSeconds > 0
    val popupBlocked = permissions.lockScreenPopupFailed || testResult?.outcome == TestRingOutcome.FAILED_LOCKED
    val testPassed = !popupBlocked && testResult?.outcome == TestRingOutcome.PASSED_LOCKED
    val testDelayed = !popupBlocked && testResult?.outcome == TestRingOutcome.DELAYED
    val testUnlocked = !popupBlocked && testResult?.outcome == TestRingOutcome.PASSED_UNLOCKED
    // 若本次已发起过 10 秒测试且倒计时已结束，但仍未收到全屏弹出成功回调（如在 4 秒内从通知栏关铃），按未弹出兜底引导修复
    val testEndedWithoutPopup = !isCountingDown && hasStartedTestInSession && testResult == null && !popupBlocked

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_step3_title),
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Glass.Ink,
                )
                Text(
                    text = stringResource(R.string.onboarding_step3_subtitle),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = Glass.InkSoft,
                )
            }

            // 核心状态卡片：倒计时 / 测试成功 / 弹窗被拦截 / 延迟或未锁屏 / 待开始
            when {
                isCountingDown -> {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = Glass.Fill,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            LockScreenCountdownRing(remainingSeconds = remainingSeconds)
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step3_lock_now),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Glass.Ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_step3_lock_sub),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Glass.InkSoft,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            onClick = {
                                hasStartedTestInSession = false
                                onCancelTest()
                            },
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                stringResource(R.string.reliability_test_cancel),
                                fontSize = 14.sp,
                                color = Glass.Danger,
                            )
                        }
                    }
                }

                testPassed -> {
                    val delayText = String.format(Locale.US, "%.1f", (testResult?.delayMs ?: 0L) / 1000.0)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = Glass.SuccessFill,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .align(Alignment.CenterHorizontally)
                                .clip(CircleShape)
                                .background(Glass.SurfaceBase.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                GlassIcons.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = Glass.SuccessInk,
                            )
                        }
                        Text(
                            text = stringResource(R.string.onboarding_step3_pass_title),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Glass.SuccessInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.onboarding_step3_pass_desc_format, delayText),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Glass.Ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                popupBlocked || testEndedWithoutPopup -> {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = Glass.WarningFill,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatusBadge(text = stringResource(R.string.reliability_test_badge_failed), isWarning = true)
                        Text(
                            text = stringResource(
                                if (popupBlocked) R.string.onboarding_step3_fail_title else R.string.onboarding_step3_no_popup_title,
                            ),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Glass.WarningInk,
                        )
                        Text(
                            text = stringResource(R.string.onboarding_step3_fail_desc),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Glass.WarningInk,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidButton(
                                onClick = onOpenBackgroundPopup,
                                modifier = Modifier.height(38.dp),
                                tint = Glass.Accent,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                            ) {
                                Text(
                                    stringResource(R.string.onboarding_step3_fix_popup),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            LiquidButton(
                                onClick = onOpenLockScreenNotification,
                                modifier = Modifier.height(38.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) {
                                Text(
                                    stringResource(R.string.onboarding_perm_card1_btn_lock_notif),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (missingFullScreen) {
                                LiquidButton(
                                    onClick = onRequestFullScreen,
                                    modifier = Modifier.height(38.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.lock_test_action_fix_fullscreen),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                testDelayed -> {
                    val delayText = String.format(Locale.US, "%.1f", (testResult?.delayMs ?: 0L) / 1000.0)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = Glass.WarningFill,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatusBadge(
                            text = stringResource(R.string.reliability_test_badge_delayed_format, delayText),
                            isWarning = true,
                        )
                        Text(
                            text = stringResource(R.string.lock_test_result_delayed_desc_format, delayText),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Glass.WarningInk,
                        )
                        LiquidButton(
                            onClick = onOpenBackgroundRun,
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Text(
                                stringResource(R.string.lock_test_action_fix_bg),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                testUnlocked -> {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(26.dp),
                        fill = Glass.FillSoft,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatusBadge(text = stringResource(R.string.reliability_test_badge_unlocked), isWarning = true)
                        Text(
                            text = stringResource(R.string.lock_test_result_unlocked_desc),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Glass.Ink,
                        )
                    }
                }

                else -> {
                    PowerLockDemoAnimation()
                }
            }

            // 前置权限保护：缺失通知或精确闹钟（或 Android 14+ 全屏通知）时提供一键补开
            if (!isCountingDown && (missingCorePerms || missingFullScreen)) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = Glass.WarningFill,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_step3_perm_guard),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = Glass.WarningInk,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!permissions.notificationGranted) {
                            LiquidButton(
                                onClick = onRequestNotification,
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Text(
                                    stringResource(R.string.onboarding_perm_card1_btn),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (!permissions.exactAlarmGranted) {
                            LiquidButton(
                                onClick = onRequestExactAlarm,
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Text(
                                    stringResource(R.string.onboarding_perm_card2_btn_exact),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (missingFullScreen) {
                            LiquidButton(
                                onClick = onRequestFullScreen,
                                modifier = Modifier.height(34.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Text(
                                    stringResource(R.string.onboarding_perm_card2_btn_fullscreen),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 底部主按钮
        if (!isCountingDown) {
            if (testPassed) {
                LiquidButton(
                    onClick = onCompleteSuccess,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    tint = Glass.Accent,
                ) {
                    Text(
                        text = stringResource(if (isReplay) R.string.onboarding_done else R.string.onboarding_step3_enter_pane),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                LiquidButton(
                    onClick = {
                        when {
                            !permissions.notificationGranted -> onRequestNotification()
                            !permissions.exactAlarmGranted -> onRequestExactAlarm()
                            else -> onStartTest()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    tint = Glass.Accent,
                ) {
                    Text(
                        text = stringResource(
                            if (popupBlocked || testEndedWithoutPopup || testDelayed || testUnlocked) {
                                R.string.onboarding_step3_retest
                            } else {
                                R.string.onboarding_step3_start_btn
                            },
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 底部始终保留次级按钮：稍后再测，直接进入
        if (!testPassed) {
            TextButton(
                onClick = onSkipForNow,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp),
            ) {
                Text(
                    text = stringResource(if (isReplay) R.string.onboarding_step3_later_replay else R.string.onboarding_step3_later),
                    fontSize = 13.5.sp,
                    color = Glass.InkSoft,
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun OnboardingScreenPreview() {
    GlassTheme {
        OnboardingScreen(
            permissions = ReliabilityPermissionState(
                notificationGranted = false,
                exactAlarmGranted = true,
                fullScreenGranted = false,
                batteryIgnoring = false,
                ringChannelHigh = true,
            ),
            alarmZone = ZoneId.of("Asia/Shanghai"),
            existingAlarmCount = 0,
            testScheduledAt = null,
            testResult = null,
            createWakeUpTemplate = {
                Alarm(
                    label = "起床",
                    mode = AlarmMode.REPEAT_IN_WINDOW,
                    windowStart = LocalTime.of(7, 0),
                    windowEnd = LocalTime.of(7, 30),
                    intervalMinutes = 5,
                    scheduleMode = ScheduleMode.CN_WORKDAY,
                )
            },
            createWaterTemplate = {
                Alarm(
                    label = "喝水提醒",
                    mode = AlarmMode.REPEAT_IN_WINDOW,
                    windowStart = LocalTime.of(9, 0),
                    windowEnd = LocalTime.of(18, 0),
                    intervalMinutes = 60,
                    weekdays = Alarm.EVERYDAY,
                    reminderStyle = ReminderStyle.GENTLE,
                    habitType = HabitType.WATER,
                )
            },
            onSaveAlarm = { it.copy(id = 1L) },
            onStartLockScreenTest = {},
            onCancelLockScreenTest = {},
            onDismissReliabilityGuide = {},
            onRequestNotification = {},
            onRequestExactAlarm = {},
            onRequestFullScreen = {},
            onOpenBackgroundRun = {},
            onOpenAutostart = {},
            onOpenLockScreenNotification = {},
            onOpenBackgroundPopup = {},
            onFinish = {},
        )
    }
}
