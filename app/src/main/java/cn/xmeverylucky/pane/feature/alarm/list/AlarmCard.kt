package cn.xmeverylucky.pane.feature.alarm.list

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSwitch
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.describeDays
import cn.xmeverylucky.pane.format.describeMainTime
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.formatShortMonthDay
import cn.xmeverylucky.pane.format.formatShortSkipDate
import cn.xmeverylucky.pane.format.formatSkipButtonLabel
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.narrowWeekdayLabel
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortWeekday
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlarmCard(
    alarm: Alarm,
    now: Instant,
    appZone: ZoneId,
    expanded: Boolean,
    horizontalPadding: Dp,
    onToggleExpand: () -> Unit,
    onPickQuickTime: () -> Unit,
    onEdit: () -> Unit,
    onQuickUpdate: (Alarm) -> Unit,
    onToggle: (Boolean) -> Unit,
    onSkipNext: (LocalDate) -> Unit,
    onClearSkips: () -> Unit,
    onCancelSnooze: () -> Unit,
    onDelete: () -> Unit,
) {
    val next = remember(alarm, now, appZone) {
        if (alarm.enabled) NextTriggerCalculator.nextIncludingSnooze(alarm, now, appZone) else null
    }
    val snoozing = next != null && alarm.snoozeAt != null && next.toEpochMilli() == alarm.snoozeAt
    val ownZone = remember(alarm.zoneId, appZone) { NextTriggerCalculator.zoneOf(alarm, appZone) }
    val todayInOwnZone = now.atZone(ownZone).toLocalDate()
    val fixedZone = remember(alarm.zoneId, appZone) {
        alarm.zoneId?.let {
            try {
                ZoneId.of(it)
            } catch (_: DateTimeException) {
                null
            }
        }?.takeIf { it.rules != appZone.rules }
    }
    val holidayOutdatedMaxYear = remember(alarm.scheduleMode, next, todayInOwnZone) {
        if (!RegionConfig.supportsHolidaySchedule) return@remember null
        if (alarm.scheduleMode != ScheduleMode.CN_WORKDAY && alarm.scheduleMode != ScheduleMode.CN_HOLIDAY) return@remember null
        val calendar = RegionConfig.workdayCalendar
        val checkYear = next?.atZone(ownZone)?.year ?: todayInOwnZone.year
        val outdated = !calendar.isSupportedYear(todayInOwnZone.year) || !calendar.isSupportedYear(checkYear)
        if (outdated) calendar.maxSupportedYear else null
    }
    val activeSkips = remember(alarm.skipDates, alarm.windowStart, alarm.windowEnd, now, ownZone) {
        activeUpcomingDates(alarm.skipDates, alarm, now, ownZone)
    }
    val activeIncludes = remember(
        alarm.includeDates,
        alarm.skipDates,
        alarm.scheduleMode,
        alarm.weekdays,
        alarm.windowStart,
        alarm.windowEnd,
        now,
        ownZone,
    ) {
        if (alarm.isRepeating) {
            activeUpcomingDates(alarm.includeDates, alarm, now, ownZone).filterNot { it in alarm.skipDates }
        } else {
            emptyList()
        }
    }
    val skipDate = remember(alarm, now, appZone) {
        if (alarm.enabled && alarm.isRepeating) {
            NextTriggerCalculator.nextOccurrenceDate(alarm, now, appZone)
        } else {
            null
        }
    }
    var menu by remember { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val isDark = extended.isDark
    val primaryColor = if (alarm.enabled) scheme.onSurface else scheme.onSurfaceVariant
    val secondaryColor = scheme.onSurfaceVariant
    val alarmTitle = alarm.label.ifBlank { alarm.windowStart.hm() }
    val switchA11y = stringResource(R.string.list_switch_a11y_format, alarmTitle)
    val cancelSnoozeLabel = stringResource(R.string.list_cancel_snooze)
    val restoreSkipsLabel = stringResource(R.string.list_restore_skips)
    val deleteLabel = stringResource(R.string.alarm_delete)
    val editLabel = stringResource(R.string.list_menu_edit)
    val quickTimeA11y = stringResource(R.string.list_card_quick_time_a11y)
    val expandA11y = stringResource(
        if (expanded) R.string.list_card_collapse_a11y else R.string.list_card_expand_a11y,
    )
    val skipActionLabel = skipDate?.let {
        "${formatSkipButtonLabel(it, todayInOwnZone)} (${formatShortMonthDay(it)})"
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "alarmExpandChevron",
    )

    val a11yActions = buildList {
        if (snoozing) add(CustomAccessibilityAction(cancelSnoozeLabel) { onCancelSnooze(); true })
        if (skipDate != null && skipActionLabel != null) {
            add(CustomAccessibilityAction(skipActionLabel) { onSkipNext(skipDate); true })
        }
        if (activeSkips.isNotEmpty()) add(CustomAccessibilityAction(restoreSkipsLabel) { onClearSkips(); true })
        add(CustomAccessibilityAction(editLabel) { onEdit(); true })
        add(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
    }

    val styleTag = if (alarm.reminderStyle == ReminderStyle.GENTLE && !alarm.label.contains(stringResource(R.string.alarm_style_gentle))) {
        stringResource(R.string.alarm_style_gentle)
    } else {
        null
    }
    val statusOrDays = if (alarm.enabled) describeDays(alarm) else stringResource(R.string.list_alarm_off)
    val topMeta = listOfNotNull(alarm.label.ifBlank { null }, styleTag, statusOrDays).joinToString(" · ")

    Box(Modifier.fillMaxWidth()) {
        PaneTonalCard(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { customActions = a11yActions },
            shape = cardShape(22.dp),
            fill = if (alarm.enabled) scheme.paneCardFill else scheme.surfaceContainer,
            rim = if (alarm.enabled) 0.95f else 0.58f,
            onClick = onToggleExpand,
            onLongClick = { menu = true },
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = topMeta,
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (alarm.enabled) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(scheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.06f))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = expandA11y,
                            onClick = onToggleExpand,
                        )
                        .semantics { contentDescription = expandA11y },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(PaneIcons.ChevronDown),
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation),
                        tint = secondaryColor,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedRectangle(12.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = quickTimeA11y,
                            onClick = onPickQuickTime,
                        )
                        .padding(vertical = 2.dp),
                ) {
                    Text(
                        text = describeMainTime(alarm),
                        style = clockStyle(36.sp, FontWeight.SemiBold).copy(lineHeight = 42.sp),
                        color = primaryColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(12.dp))
                PaneSwitch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics { contentDescription = switchA11y },
                )
            }

            if (fixedZone != null) {
                val referenceDate = (next ?: now).atZone(fixedZone).toLocalDate()
                val convertedZdt = alarm.windowStart.atDate(referenceDate)
                    .atZone(fixedZone)
                    .withZoneSameInstant(appZone)
                val convertedTimeText = if (convertedZdt.toLocalDate() != referenceDate) {
                    "${formatRelativeDay(convertedZdt.toLocalDate(), referenceDate)} ${convertedZdt.toLocalTime().hm()}"
                } else {
                    convertedZdt.toLocalTime().hm()
                }
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(PaneIcons.Globe), contentDescription = null, Modifier.size(12.dp), tint = secondaryColor)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(
                            R.string.list_fixed_zone_equiv_format,
                            placeName(fixedZone),
                            placeName(appZone),
                            convertedTimeText,
                        ),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = secondaryColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (holidayOutdatedMaxYear != null) {
                Text(
                    stringResource(R.string.holiday_calendar_outdated_short_format, holidayOutdatedMaxYear),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = extended.warning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (activeSkips.isNotEmpty()) {
                val dateList = activeSkips.take(2).joinToString(", ") { formatShortSkipDate(it, todayInOwnZone) }
                val summaryText = if (activeSkips.size > 2) {
                    stringResource(R.string.list_dates_more_format, dateList, activeSkips.size)
                } else {
                    dateList
                }
                Text(
                    stringResource(R.string.list_skipped_dates_format, summaryText),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = secondaryColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (activeIncludes.isNotEmpty()) {
                val dateList = activeIncludes.take(2).joinToString(", ") { formatShortSkipDate(it, todayInOwnZone) }
                val summaryText = if (activeIncludes.size > 2) {
                    stringResource(R.string.list_dates_more_format, dateList, activeIncludes.size)
                } else {
                    dateList
                }
                Text(
                    stringResource(R.string.list_extra_dates_format, summaryText),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = secondaryColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (snoozing) {
                Text(
                    stringResource(R.string.list_card_snoozing_format, next.atZone(appZone).toLocalTime().hm()),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PaneDivider()

                    if (alarm.scheduleMode == ScheduleMode.WEEKDAYS) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DayOfWeek.entries.forEach { day ->
                                InlineWeekdayCircle(
                                    day = day,
                                    selected = alarm.repeatsOn(day),
                                    onToggle = {
                                        val nextWeekdays = alarm.weekdays xor Alarm.dayBit(day)
                                        val updated = if (nextWeekdays == 0) {
                                            alarm.copy(weekdays = 0, oneShotDate = null, oneShotDateExplicit = false)
                                        } else {
                                            alarm.copy(weekdays = nextWeekdays)
                                        }
                                        onQuickUpdate(updated)
                                    },
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (snoozing) {
                            InlineActionChip(label = cancelSnoozeLabel, active = true, onClick = onCancelSnooze)
                        }
                        if (skipDate != null && skipActionLabel != null) {
                            InlineActionChip(
                                label = formatSkipButtonLabel(skipDate, todayInOwnZone),
                                active = false,
                                onClick = { onSkipNext(skipDate) },
                            )
                        }
                        if (activeSkips.isNotEmpty()) {
                            InlineActionChip(label = restoreSkipsLabel, active = false, onClick = onClearSkips)
                        }
                        InlineActionChip(
                            label = stringResource(
                                if (alarm.vibrate) R.string.list_card_vibrate_on else R.string.list_card_vibrate_off,
                            ),
                            active = alarm.vibrate,
                            onClick = { onQuickUpdate(alarm.copy(vibrate = !alarm.vibrate)) },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(PillShape)
                                .clickable(role = Role.Button, onClick = onDelete)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = deleteLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.error,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(PillShape)
                                .background(scheme.onSurface.copy(alpha = if (isDark) 0.12f else 0.06f))
                                .clickable(role = Role.Button, onClick = onEdit)
                                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.list_card_more_edit),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                            Icon(
                                painter = painterResource(PaneIcons.ChevronRight),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.align(Alignment.TopEnd).padding(end = horizontalPadding)) {
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                shape = RoundedRectangle(16.dp),
            ) {
                if (snoozing) {
                    DropdownMenuItem(
                        text = { Text(cancelSnoozeLabel) },
                        onClick = { menu = false; onCancelSnooze() },
                    )
                }
                if (skipDate != null && skipActionLabel != null) {
                    DropdownMenuItem(
                        text = { Text(skipActionLabel) },
                        onClick = { menu = false; onSkipNext(skipDate) },
                    )
                }
                if (activeSkips.isNotEmpty()) {
                    DropdownMenuItem(
                        text = { Text(restoreSkipsLabel) },
                        onClick = { menu = false; onClearSkips() },
                    )
                }
                DropdownMenuItem(
                    text = { Text(editLabel) },
                    onClick = { menu = false; onEdit() },
                )
                DropdownMenuItem(
                    text = { Text(deleteLabel, color = scheme.error) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun InlineWeekdayCircle(
    day: DayOfWeek,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else scheme.surfaceContainer)
            .then(if (selected) Modifier else Modifier.border(0.75.dp, scheme.paneOutlineHairline, CircleShape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = day.shortWeekday() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.narrowWeekdayLabel(),
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
        )
    }
}

@Composable
private fun InlineActionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(PillShape)
            .background(if (active) scheme.primary.copy(alpha = 0.14f) else scheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.05f))
            .border(
                width = 0.5.dp,
                color = if (active) scheme.primary.copy(alpha = 0.35f) else scheme.paneOutlineHairline,
                shape = PillShape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) scheme.primary else scheme.onSurfaceVariant,
        )
    }
}

private fun activeUpcomingDates(
    dates: Set<LocalDate>,
    alarm: Alarm,
    now: Instant,
    alarmZone: ZoneId,
): List<LocalDate> {
    if (dates.isEmpty()) return emptyList()
    val localNow = now.atZone(alarmZone)
    val today = localNow.toLocalDate()
    val end = alarm.windowEnd
    val inCrossMidnightTail = end != null && end.isBefore(alarm.windowStart) && !localNow.toLocalTime().isAfter(end)
    val cutoff = if (inCrossMidnightTail) today.minusDays(1) else today
    return dates.filter { !it.isBefore(cutoff) }.sorted()
}
