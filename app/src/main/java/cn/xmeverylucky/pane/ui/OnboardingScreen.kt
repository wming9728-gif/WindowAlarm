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
import androidx.compose.ui.graphics.vector.ImageVector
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
import cn.xmeverylucky.pane.format.formatRemainingSummary
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

private enum class OnboardingTimeTarget {
    START,
    END,
}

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
    onOpenBackgroundPopup: () -> Unit = {},
    onOpenAdvancedReliability: () -> Unit = {},
    onFinish: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var savedAlarmId by rememberSaveable { mutableStateOf<Long?>(null) }

    val initialTemplate = remember { createWakeUpTemplate() }
    var wakeUpDraft by rememberSaveable(stateSaver = alarmDraftSaver(initialTemplate)) {
        mutableStateOf(initialTemplate)
    }
    var editingTimeTarget by remember { mutableStateOf<OnboardingTimeTarget?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var savingInFlight by remember { mutableStateOf(false) }

    val hasValidGrid = remember(wakeUpDraft.mode, wakeUpDraft.windowStart, wakeUpDraft.windowEnd, wakeUpDraft.intervalMinutes) {
        NextTriggerCalculator.hasValidWindowPoints(wakeUpDraft)
    }
    val previewOnlyReplay = isReplay && existingAlarmCount > 0

    BackHandler(enabled = currentStep > 0) {
        currentStep = (currentStep - 1).coerceAtLeast(0)
    }

    Box(Modifier.fillMaxSize().glassBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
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
                            hasValidGrid = hasValidGrid,
                            previewOnlyReplay = previewOnlyReplay,
                            saveFeedback = saveFeedback,
                            savingInFlight = savingInFlight,
                            onUpdateWakeUp = { wakeUpDraft = it },
                            onOpenStartTimePicker = { editingTimeTarget = OnboardingTimeTarget.START },
                            onOpenEndTimePicker = { editingTimeTarget = OnboardingTimeTarget.END },
                            onPrimaryAction = {
                                if (savingInFlight) return@OnboardingStep1CreateAlarm
                                if (previewOnlyReplay) {
                                    currentStep = 1
                                    return@OnboardingStep1CreateAlarm
                                }
                                val toSave = savedAlarmId?.let { wakeUpDraft.copy(id = it) } ?: wakeUpDraft
                                if (!NextTriggerCalculator.hasValidWindowPoints(toSave)) {
                                    return@OnboardingStep1CreateAlarm
                                }
                                savingInFlight = true
                                val saved = onSaveAlarm(toSave)
                                savedAlarmId = saved.id
                                val now = Instant.now()
                                val next = NextTriggerCalculator.nextIncludingSnooze(saved, now, alarmZone)
                                saveFeedback = if (next != null) {
                                    val remaining = formatRemainingSummary(now, next)
                                    if (remaining.isSoon) {
                                        context.getString(R.string.onboarding_step1_saved_fallback)
                                    } else {
                                        context.getString(
                                            R.string.onboarding_step1_saved_format,
                                            remaining.text,
                                        )
                                    }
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
                            onOpenBackgroundPopup = onOpenBackgroundPopup,
                            onOpenAdvancedReliability = onOpenAdvancedReliability,
                            onFinish = onFinish,
                        )
                    }
                }
            }
    }

    editingTimeTarget?.let { target ->
        val initialTime = when (target) {
            OnboardingTimeTarget.START -> wakeUpDraft.windowStart
            OnboardingTimeTarget.END -> wakeUpDraft.windowEnd ?: wakeUpDraft.windowStart.plusMinutes(30)
        }
        val dialogTitle = when (target) {
            OnboardingTimeTarget.START -> stringResource(R.string.edit_time_start)
            OnboardingTimeTarget.END -> stringResource(R.string.edit_time_end)
        }
        QuickTimePickerDialog(
            title = dialogTitle,
            initial = initialTime,
            onDismiss = { editingTimeTarget = null },
            onConfirm = { picked ->
                wakeUpDraft = when (target) {
                    OnboardingTimeTarget.START -> {
                        val oldEnd = wakeUpDraft.windowEnd
                        val span = if (oldEnd != null) {
                            val raw = Duration.between(wakeUpDraft.windowStart, oldEnd).toMinutes()
                            (if (raw <= 0L) raw + 24 * 60 else raw).coerceIn(10L, 180L)
                        } else {
                            30L
                        }
                        wakeUpDraft.copy(
                            windowStart = picked,
                            windowEnd = if (wakeUpDraft.mode == AlarmMode.FIXED) null else picked.plusMinutes(span),
                        )
                    }
                    OnboardingTimeTarget.END -> {
                        val safeEnd = if (picked == wakeUpDraft.windowStart) {
                            picked.plusMinutes(wakeUpDraft.intervalMinutes.coerceAtLeast(5).toLong())
                        } else {
                            picked
                        }
                        wakeUpDraft.copy(windowEnd = safeEnd)
                    }
                }
                editingTimeTarget = null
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

@Composable
private fun OnboardingStep1CreateAlarm(
    wakeUpDraft: Alarm,
    hasValidGrid: Boolean,
    previewOnlyReplay: Boolean,
    saveFeedback: String?,
    savingInFlight: Boolean,
    onUpdateWakeUp: (Alarm) -> Unit,
    onOpenStartTimePicker: () -> Unit,
    onOpenEndTimePicker: () -> Unit,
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
                onPickStart = onOpenStartTimePicker,
                onPickEnd = onOpenEndTimePicker,
            )

            if (!hasValidGrid) {
                Text(
                    text = stringResource(R.string.edit_invalid_grid_window_hint),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = Glass.WarningInk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape(14.dp))
                        .background(Glass.WarningFill)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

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
                val canProceed = previewOnlyReplay || hasValidGrid
                LiquidButton(
                    onClick = { if (!savingInFlight && canProceed) onPrimaryAction() },
                    enabled = canProceed && !savingInFlight,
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
    onPickEnd: () -> Unit,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.padding(vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step1_time_label),
                    fontSize = 11.5.sp,
                    color = Glass.InkSoft,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = draft.windowStart.hm(),
                        style = clockStyle(34.sp, FontWeight.Light),
                        color = Glass.Ink,
                        modifier = Modifier
                            .clip(RoundedRectangle(10.dp))
                            .clickable(role = Role.Button, onClick = onPickStart)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    if (draft.mode != AlarmMode.FIXED) {
                        Text(
                            text = "–",
                            style = clockStyle(18.sp, FontWeight.Light),
                            color = Glass.InkSoft,
                            modifier = Modifier.padding(bottom = 5.dp, start = 1.dp, end = 1.dp),
                        )
                        Text(
                            text = endTime.hm(),
                            style = clockStyle(18.sp, FontWeight.Medium),
                            color = Glass.InkSoft,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .clip(RoundedRectangle(8.dp))
                                .background(Glass.Chip)
                                .clickable(role = Role.Button, onClick = onPickEnd)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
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
                            val span = draft.windowEnd?.let { oldEnd ->
                                val raw = Duration.between(draft.windowStart, oldEnd).toMinutes()
                                (if (raw <= 0L) raw + 24 * 60 else raw).coerceIn(10L, 180L)
                            } ?: 30L
                            onChange(
                                draft.copy(
                                    windowStart = t,
                                    windowEnd = if (draft.mode == AlarmMode.FIXED) null else t.plusMinutes(span),
                                ),
                            )
                        },
                    )
                }
            }
        }

        GlassDivider()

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
    title: String = stringResource(R.string.edit_time_dialog_title),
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
                title,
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

@Composable
private fun OnboardingStep2Permissions(
    permissions: ReliabilityPermissionState,
    isReplay: Boolean,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenBackgroundPopup: () -> Unit = {},
    onOpenAdvancedReliability: () -> Unit = {},
    onFinish: () -> Unit,
) {
    val showBatteryItem = RegionConfig.showBatteryOptimizationGuide
    val showExactItem = !permissions.exactAlarmGranted
    val showFullScreenItem = Build.VERSION.SDK_INT >= 34 && !permissions.fullScreenGranted
    var bgPopupVisited by rememberSaveable { mutableStateOf(false) }

    val allCoreReady = permissions.notificationGranted &&
        (!showBatteryItem || (permissions.batteryIgnoring && bgPopupVisited)) &&
        !showExactItem &&
        !showFullScreenItem

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_step2_title),
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = Glass.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (allCoreReady) {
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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Glass.SuccessInk,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.onboarding_step2_subtitle),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = Glass.InkSoft,
                )
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape(26.dp),
                fill = Glass.Fill,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OnboardingPermissionRow(
                    icon = GlassIcons.Bell,
                    title = stringResource(R.string.onboarding_perm_notif_title),
                    desc = stringResource(R.string.onboarding_perm_simple_notif_desc),
                    granted = permissions.notificationGranted,
                    onRequest = onRequestNotification,
                )

                if (showBatteryItem) {
                    GlassDivider()
                    OnboardingPermissionRow(
                        icon = GlassIcons.Shield,
                        title = stringResource(R.string.reliability_bg_title),
                        desc = stringResource(R.string.onboarding_perm_simple_bg_desc),
                        granted = permissions.batteryIgnoring,
                        onRequest = onOpenBackgroundRun,
                    )
                    GlassDivider()
                    OnboardingPermissionRow(
                        icon = GlassIcons.BellCheck,
                        title = stringResource(R.string.lock_test_oem_popup_title),
                        desc = stringResource(R.string.onboarding_perm_simple_popup_desc),
                        granted = bgPopupVisited && !permissions.lockScreenPopupFailed,
                        grantedLabel = stringResource(R.string.onboarding_perm_visited),
                        allowClickWhenGranted = true,
                        onRequest = {
                            bgPopupVisited = true
                            onOpenBackgroundPopup()
                        },
                    )
                }

                if (showExactItem) {
                    GlassDivider()
                    OnboardingPermissionRow(
                        icon = GlassIcons.Clock,
                        title = stringResource(R.string.onboarding_perm_exact_title),
                        desc = stringResource(R.string.onboarding_perm_exact_desc),
                        granted = false,
                        onRequest = onRequestExactAlarm,
                    )
                }

                if (showFullScreenItem) {
                    GlassDivider()
                    OnboardingPermissionRow(
                        icon = GlassIcons.BellCheck,
                        title = stringResource(R.string.onboarding_perm_fullscreen_title),
                        desc = stringResource(R.string.onboarding_perm_fullscreen_desc),
                        granted = false,
                        onRequest = onRequestFullScreen,
                    )
                }
            }

            // 进阶厂商设置（锁屏显示 / 自启动）降级为可选入口，不强迫新手现在跳系统页
            if (showBatteryItem) {
                GlassLightCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = Glass.FillSubtle,
                    onClick = onOpenAdvancedReliability,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_perm_advanced_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Glass.Ink,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_perm_advanced_desc),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = Glass.InkSoft,
                            )
                        }
                        Icon(
                            imageVector = GlassIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = Glass.InkSoft,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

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

        if (!isReplay && !allCoreReady) {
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
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    desc: String,
    granted: Boolean,
    grantedLabel: String = stringResource(R.string.onboarding_perm_granted),
    allowClickWhenGranted: Boolean = false,
    onRequest: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (granted) Glass.SuccessFill else Glass.Accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (granted) GlassIcons.CheckCircle else icon,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = if (granted) Glass.SuccessInk else Glass.Accent,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Ink,
            )
            Text(
                text = desc,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
        }
        if (granted) {
            Text(
                text = grantedLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.SuccessInk,
                modifier = Modifier
                    .clip(PillShape)
                    .background(Glass.SuccessFill)
                    .then(
                        if (allowClickWhenGranted) {
                            Modifier.clickable(role = Role.Button, onClick = onRequest)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        } else {
            LiquidButton(
                onClick = onRequest,
                modifier = Modifier.height(36.dp),
                tint = Glass.Accent,
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_perm_action),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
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
                fullScreenGranted = true,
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
            onOpenAdvancedReliability = {},
            onFinish = {},
        )
    }
}
