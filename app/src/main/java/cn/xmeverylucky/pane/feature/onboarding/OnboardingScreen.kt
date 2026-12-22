package cn.xmeverylucky.pane.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.format.formatRemainingSummary
import cn.xmeverylucky.pane.ui.ReliabilityPermissionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalTime

private enum class OnboardingTimeTarget { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    permissions: ReliabilityPermissionState,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onOpenAdvancedReliability: () -> Unit,
    onFinish: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val wakeUpDraft = uiState.wakeUpDraft
    val currentStep = uiState.currentStep
    val alarmZone = viewModel.alarmZone

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editingTimeTarget by remember { mutableStateOf<OnboardingTimeTarget?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var savingInFlight by remember { mutableStateOf(false) }

    val hasValidGrid = remember(wakeUpDraft.mode, wakeUpDraft.windowStart, wakeUpDraft.windowEnd, wakeUpDraft.intervalMinutes) {
        NextTriggerCalculator.hasValidWindowPoints(wakeUpDraft)
    }

    BackHandler(enabled = currentStep > 0) {
        viewModel.goToStep(currentStep - 1)
    }

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            OnboardingTopBar(
                currentStep = currentStep,
                onBack = { viewModel.goToStep(currentStep - 1) },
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
                    0 -> OnboardingWakeUpStep(
                        wakeUpDraft = wakeUpDraft,
                        hasValidGrid = hasValidGrid,
                        saveFeedback = saveFeedback,
                        savingInFlight = savingInFlight,
                        onUpdateWakeUp = viewModel::updateDraft,
                        onOpenStartTimePicker = { editingTimeTarget = OnboardingTimeTarget.START },
                        onOpenEndTimePicker = { editingTimeTarget = OnboardingTimeTarget.END },
                        onPrimaryAction = {
                            if (savingInFlight) return@OnboardingWakeUpStep
                            val saved = viewModel.saveWakeUpDraft() ?: return@OnboardingWakeUpStep
                            savingInFlight = true
                            val now = Instant.now()
                            val next = NextTriggerCalculator.nextIncludingSnooze(saved, now, alarmZone)
                            saveFeedback = if (next != null) {
                                val remaining = formatRemainingSummary(now, next)
                                if (remaining.isSoon) {
                                    context.getString(R.string.onboarding_step1_saved_fallback)
                                } else {
                                    context.getString(R.string.onboarding_step1_saved_format, remaining.text)
                                }
                            } else {
                                context.getString(R.string.onboarding_step1_saved_fallback)
                            }
                            scope.launch {
                                delay(820)
                                saveFeedback = null
                                savingInFlight = false
                                viewModel.goToStep(1)
                            }
                        },
                    )
                    else -> OnboardingPermissionStep(
                        permissions = permissions,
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
                val updated = when (target) {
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
                viewModel.updateDraft(updated)
                editingTimeTarget = null
            },
        )
    }
}

@Composable
private fun OnboardingTopBar(
    currentStep: Int,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxWidth().height(44.dp)) {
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
                Icon(painterResource(PaneIcons.ChevronLeft), contentDescription = null, modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                Text(stringResource(R.string.onboarding_step_back), fontSize = 14.sp, color = scheme.onSurfaceVariant)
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
                        active -> scheme.primary
                        done -> scheme.primary.copy(alpha = 0.72f)
                        else -> scheme.onSurface.copy(alpha = 0.16f)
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
                stringResource(R.string.onboarding_skip),
                fontSize = 14.sp,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickTimePickerDialog(
    title: String,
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
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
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
