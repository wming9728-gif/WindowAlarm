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
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.formatRemaining
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    permissions: ReliabilityPermissionState,
    alarmZone: ZoneId,
    existingAlarmCount: Int,
    isReplay: Boolean = false,
    createWakeUpTemplate: () -> Alarm,
    onSaveAlarm: (Alarm) -> Alarm,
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
    var savedAlarmId by rememberSaveable { mutableStateOf<Long?>(null) }

    var wakeUpDraft by remember { mutableStateOf(createWakeUpTemplate()) }
    var showTimePicker by remember { mutableStateOf(false) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var savingInFlight by remember { mutableStateOf(false) }

    val previewOnlyReplay = isReplay && existingAlarmCount > 0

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
                // 顶部栏：返回 + 2 段式步骤进度条 + 跳过
                OnboardingTopBar(
                    currentStep = currentStep,
                    isReplay = isReplay,
                    onBack = { currentStep = (currentStep - 1).coerceAtLeast(0) },
                    onSkip = onFinish,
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
                            wakeUpDraft = wakeUpDraft,
                            previewOnlyReplay = previewOnlyReplay,
                            saveFeedback = saveFeedback,
                            savingInFlight = savingInFlight,
                            onUpdateWakeUp = { wakeUpDraft = it },
                            onOpenTimePicker = { showTimePicker = true },
                            onPrimaryAction = {
                                if (savingInFlight) return@OnboardingStep1CreateAlarm
                                if (previewOnlyReplay) {
                                    currentStep = 1
                                    return@OnboardingStep1CreateAlarm
                                }
                                savingInFlight = true
                                val toSave = savedAlarmId?.let { wakeUpDraft.copy(id = it) } ?: wakeUpDraft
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

                        else -> OnboardingStep2Permissions(
                            permissions = permissions,
                            isReplay = isReplay,
                            onRequestNotification = onRequestNotification,
                            onRequestExactAlarm = onRequestExactAlarm,
                            onRequestFullScreen = onRequestFullScreen,
                            onOpenBackgroundRun = onOpenBackgroundRun,
                            onOpenAutostart = onOpenAutostart,
                            onOpenLockScreenNotification = onOpenLockScreenNotification,
                            onOpenBackgroundPopup = onOpenBackgroundPopup,
                            onFinish = onFinish,
                        )
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        QuickTimePickerDialog(
            initial = wakeUpDraft.windowStart,
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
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
                showTimePicker = false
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

        // 居中 2 段式步骤进度条
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(2) { idx ->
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
// Step 1 · 建第一个时段起床闹钟
// =================================================================================================

@Composable
private fun OnboardingStep1CreateAlarm(
    wakeUpDraft: Alarm,
    previewOnlyReplay: Boolean,
    saveFeedback: String?,
    savingInFlight: Boolean,
    onUpdateWakeUp: (Alarm) -> Unit,
    onOpenTimePicker: () -> Unit,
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

            WakeUpPreviewAnimation(
                mode = wakeUpDraft.mode,
                startTime = wakeUpDraft.windowStart,
                endTime = wakeUpDraft.windowEnd ?: wakeUpDraft.windowStart.plusMinutes(30),
                intervalMinutes = wakeUpDraft.intervalMinutes,
            )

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

            WakeUpQuickConfigCard(
                draft = wakeUpDraft,
                onChange = onUpdateWakeUp,
                onPickStart = onOpenTimePicker,
            )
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
                    tint = Glass.Accent,
                ) {
                    Text(
                        text = stringResource(
                            if (previewOnlyReplay) R.string.onboarding_step1_next_preview else R.string.onboarding_step1_save_wakeup,
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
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
    isReplay: Boolean,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onFinish: () -> Unit,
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
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            tint = Glass.Accent,
        ) {
            Text(
                text = stringResource(if (isReplay) R.string.onboarding_done else R.string.onboarding_step3_enter_pane),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (!isReplay) {
            TextButton(
                onClick = onFinish,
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
            onSaveAlarm = { it.copy(id = 1L) },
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
