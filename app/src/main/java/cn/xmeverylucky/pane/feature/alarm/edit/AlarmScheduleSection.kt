package cn.xmeverylucky.pane.feature.alarm.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneSegmentedSelector
import cn.xmeverylucky.pane.core.designsystem.component.PaneSingleLineTextField
import cn.xmeverylucky.pane.core.designsystem.component.PaneSlider
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.narrowWeekdayLabel
import cn.xmeverylucky.pane.format.shortWeekday
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

internal enum class DateField { ONE_SHOT, SKIP, INCLUDE }

@Composable
internal fun NameInlineEditor(value: String, onValueChange: (String) -> Unit) {
    val nameA11y = stringResource(R.string.edit_name_a11y)
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        PaneSingleLineTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.edit_name_placeholder),
            contentDescription = nameA11y,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedRectangle(12.dp),
            fontSize = 16.sp,
            placeholderFontSize = 15.sp,
        )
    }
}

@Composable
internal fun modeShortLabel(mode: AlarmMode): String = when (mode) {
    AlarmMode.FIXED -> stringResource(R.string.edit_mode_fixed_short)
    AlarmMode.REPEAT_IN_WINDOW -> stringResource(R.string.edit_mode_repeat_short)
    AlarmMode.RANDOM_IN_WINDOW -> stringResource(R.string.edit_mode_random_short)
}

@Composable
internal fun ModeSelector(selected: AlarmMode, onSelect: (AlarmMode) -> Unit) {
    PaneSegmentedSelector(
        options = listOf(
            AlarmMode.FIXED to stringResource(R.string.edit_mode_fixed_short),
            AlarmMode.REPEAT_IN_WINDOW to stringResource(R.string.edit_mode_repeat_short),
            AlarmMode.RANDOM_IN_WINDOW to stringResource(R.string.edit_mode_random_short),
        ),
        selected = selected,
        onSelect = onSelect,
    )
}

@Composable
internal fun EditTimeSection(
    draft: Alarm,
    hasValidWindowPoints: Boolean,
    onPickTime: (TimeField) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        if (draft.mode == AlarmMode.FIXED) {
            TimeCell(
                label = stringResource(R.string.edit_time_label),
                time = draft.windowStart,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onPickTime(TimeField.START) },
            )
        } else {
            val end = draft.windowEnd ?: draft.windowStart
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TimeCell(
                    label = stringResource(R.string.edit_time_start),
                    time = draft.windowStart,
                    modifier = Modifier.weight(1f),
                    onClick = { onPickTime(TimeField.START) },
                )
                TimeCell(
                    label = stringResource(
                        if (end.isBefore(draft.windowStart)) {
                            R.string.edit_time_end_next_day
                        } else {
                            R.string.edit_time_end
                        },
                    ),
                    time = end,
                    modifier = Modifier.weight(1f),
                    onClick = { onPickTime(TimeField.END) },
                )
            }
        }
        if (draft.mode == AlarmMode.RANDOM_IN_WINDOW) {
            Text(
                text = stringResource(R.string.edit_random_hint),
                modifier = Modifier.padding(top = 8.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
        }
        if (!hasValidWindowPoints) {
            Text(
                text = stringResource(R.string.edit_invalid_grid_window_hint),
                modifier = Modifier.padding(top = 6.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = scheme.error,
            )
        }
    }
}

@Composable
private fun TimeCell(
    label: String,
    time: LocalTime,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val clickLabel = stringResource(R.string.edit_pick_time_a11y_format, label)
    Column(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedRectangle(12.dp))
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = scheme.onSurfaceVariant,
        )
        BasicText(
            text = time.hm(),
            style = clockStyle(30.sp, FontWeight.SemiBold).copy(
                lineHeight = 36.sp,
                color = scheme.onSurface,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 30.sp),
        )
    }
}

@Composable
internal fun IntervalInlineEditor(
    intervalMinutes: Int,
    onChange: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaneSlider(
            value = intervalMinutes.toFloat().coerceIn(1f, 120f),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 1f..120f,
            steps = 118,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(5, 10, 15, 30, 60).forEach { mins ->
                val selected = intervalMinutes == mins
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                        .clip(PillShape)
                        .background(if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.onSurface.copy(alpha = 0.06f))
                        .clickable { onChange(mins) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.edit_interval_chip_format, mins),
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RepeatInlineEditor(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onPickDate: (DateField) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val supportedYears = RegionConfig.workdayCalendar.supportedYears
    val effectiveScheduleMode = if (RegionConfig.supportsHolidaySchedule) draft.scheduleMode else ScheduleMode.WEEKDAYS

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (RegionConfig.supportsHolidaySchedule) {
            PaneSegmentedSelector(
                options = listOf(
                    ScheduleMode.WEEKDAYS to stringResource(R.string.edit_schedule_weekdays),
                    ScheduleMode.CN_WORKDAY to stringResource(R.string.edit_schedule_cn_workday),
                    ScheduleMode.CN_HOLIDAY to stringResource(R.string.edit_schedule_cn_holiday),
                ),
                selected = draft.scheduleMode,
                onSelect = { mode -> onChange(draft.copy(scheduleMode = mode)) },
            )
        }
        when (effectiveScheduleMode) {
            ScheduleMode.WEEKDAYS -> {
                val row1 = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY)
                val row2 = listOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row1.forEach { day ->
                            DayTogglePill(
                                day = day,
                                selected = draft.repeatsOn(day),
                                modifier = Modifier.weight(1f),
                                onToggle = {
                                    val nextWeekdays = draft.weekdays xor Alarm.dayBit(day)
                                    onChange(
                                        if (nextWeekdays == 0) {
                                            draft.copy(weekdays = 0, oneShotDate = null, oneShotDateExplicit = false)
                                        } else {
                                            draft.copy(weekdays = nextWeekdays)
                                        },
                                    )
                                },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        row2.forEach { day ->
                            DayTogglePill(
                                day = day,
                                selected = draft.repeatsOn(day),
                                modifier = Modifier.weight(1f),
                                onToggle = {
                                    val nextWeekdays = draft.weekdays xor Alarm.dayBit(day)
                                    onChange(
                                        if (nextWeekdays == 0) {
                                            draft.copy(weekdays = 0, oneShotDate = null, oneShotDateExplicit = false)
                                        } else {
                                            draft.copy(weekdays = nextWeekdays)
                                        },
                                    )
                                },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            ScheduleMode.CN_WORKDAY, ScheduleMode.CN_HOLIDAY -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(
                        if (effectiveScheduleMode == ScheduleMode.CN_WORKDAY) {
                            R.string.edit_cn_workday_desc_format
                        } else {
                            R.string.edit_cn_holiday_desc_format
                        },
                        supportedYears.first,
                        supportedYears.last,
                    ),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceVariant,
                )
                val todayYear = LocalDate.now().year
                val calendar = RegionConfig.workdayCalendar
                if (!calendar.isSupportedYear(todayYear) || !calendar.isSupportedYear(todayYear + 1)) {
                    calendar.maxSupportedYear?.let { maxYear ->
                        Text(
                            stringResource(R.string.holiday_calendar_outdated_format, maxYear),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = extended.warning,
                        )
                    }
                }
            }
        }

        if (draft.isRepeating) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.edit_skip_dates_label), fontSize = 13.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    draft.skipDates.sorted().forEach { date ->
                        DateChip(date) { onChange(draft.copy(skipDates = draft.skipDates - date)) }
                    }
                    AddChip { onPickDate(DateField.SKIP) }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.edit_include_dates_label), fontSize = 13.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    draft.includeDates.sorted().forEach { date ->
                        DateChip(date) { onChange(draft.copy(includeDates = draft.includeDates - date)) }
                    }
                    AddChip { onPickDate(DateField.INCLUDE) }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.edit_one_shot_label), fontSize = 13.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
                val oneShotText = draft.oneShotDate
                    ?.takeIf { draft.oneShotDateExplicit }
                    ?.let { stringResource(R.string.edit_one_shot_selected_format, it.toString()) }
                    ?: stringResource(R.string.edit_one_shot_next_available)
                Text(
                    oneShotText,
                    Modifier
                        .clip(PillShape)
                        .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                        .clickable(role = Role.Button) { onPickDate(DateField.ONE_SHOT) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 13.sp,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DayTogglePill(
    day: DayOfWeek,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedRectangle(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) scheme.primary else scheme.surfaceContainer)
            .then(if (selected) Modifier else Modifier.border(0.75.dp, scheme.paneOutlineHairline, shape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = day.shortWeekday() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.narrowWeekdayLabel(),
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
        )
    }
}

@Composable
private fun DateChip(date: LocalDate, onRemove: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val removeLabel = stringResource(R.string.common_remove)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(PillShape)
            .background(scheme.secondaryContainer.copy(alpha = 0.70f))
            .clickable(onClickLabel = removeLabel, onClick = onRemove)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("$date", fontSize = 13.sp, color = scheme.onSurface)
        Icon(painterResource(PaneIcons.Close), contentDescription = null, Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dash = scheme.primary.copy(alpha = 0.5f)
    Box(
        Modifier
            .heightIn(min = 36.dp)
            .clip(PillShape)
            .drawBehind {
                val w = 1.dp.toPx()
                drawRoundRect(
                    dash,
                    topLeft = Offset(w / 2, w / 2),
                    size = Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(size.height / 2),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.edit_add_chip), fontSize = 13.sp, color = scheme.primary)
    }
}
