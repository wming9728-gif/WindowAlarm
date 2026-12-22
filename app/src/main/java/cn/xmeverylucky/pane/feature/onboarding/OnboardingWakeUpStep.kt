package cn.xmeverylucky.pane.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LiquidButton
import cn.xmeverylucky.pane.core.designsystem.component.PaneCard
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSegmentedSelector
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import java.time.Duration
import java.time.LocalTime

@Composable
internal fun OnboardingWakeUpStep(
    wakeUpDraft: Alarm,
    hasValidGrid: Boolean,
    saveFeedback: String?,
    savingInFlight: Boolean,
    onUpdateWakeUp: (Alarm) -> Unit,
    onOpenStartTimePicker: () -> Unit,
    onOpenEndTimePicker: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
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
                color = scheme.onSurface,
            )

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
                    color = extended.warning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape(14.dp))
                        .background(extended.warningContainer)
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
                        .background(extended.successContainer)
                        .border(0.8.dp, extended.success.copy(alpha = 0.3f), PillShape)
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(PaneIcons.CheckCircle),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = extended.success,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = feedback,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extended.success,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                LiquidButton(
                    onClick = { if (!savingInFlight && hasValidGrid) onPrimaryAction() },
                    enabled = hasValidGrid && !savingInFlight,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    tint = scheme.primary,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_step1_save_wakeup),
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
    val scheme = MaterialTheme.colorScheme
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

    PaneCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_step1_time_label),
                    fontSize = 11.5.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = draft.windowStart.hm(),
                        style = clockStyle(34.sp, FontWeight.Light),
                        color = scheme.onSurface,
                        modifier = Modifier
                            .clip(RoundedRectangle(10.dp))
                            .clickable(role = Role.Button, onClick = onPickStart)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    if (draft.mode != AlarmMode.FIXED) {
                        Text(
                            text = "–",
                            style = clockStyle(18.sp, FontWeight.Light),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp, end = 2.dp),
                        )
                        Text(
                            text = endTime.hm(),
                            style = clockStyle(18.sp, FontWeight.Medium),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedRectangle(8.dp))
                                .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                                .clickable(role = Role.Button, onClick = onPickEnd)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // 独立换行展示快捷时间预设，避免与大号时间区间同行挤压导致右侧按钮被截断
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickTimes.forEach { t ->
                    QuickChoiceChip(
                        label = t.hm(),
                        selected = draft.windowStart == t,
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

        PaneDivider()

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_mode_label),
                fontSize = 11.5.sp,
                color = scheme.onSurfaceVariant,
            )
            PaneSegmentedSelector(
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_step1_interval_label),
                    fontSize = 11.5.sp,
                    color = scheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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

        PaneDivider()

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.onboarding_step1_cycle_label),
                fontSize = 11.5.sp,
                color = scheme.onSurfaceVariant,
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
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) scheme.onPrimary else scheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(PillShape)
            .background(if (selected) scheme.primary else scheme.secondaryContainer.copy(alpha = 0.70f))
            .border(0.6.dp, if (selected) Color.Transparent else scheme.paneOutlineHairline, PillShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
