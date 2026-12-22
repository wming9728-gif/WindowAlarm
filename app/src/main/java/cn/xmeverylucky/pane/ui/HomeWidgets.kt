package cn.xmeverylucky.pane.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.formatRemainingSummary
import cn.xmeverylucky.pane.format.formatZoneOffsetDiff
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.mdE
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

private val QuickNapPresets = listOf(15, 20, 30)

@Composable
fun QuickNapWidgetCard(
    activeNap: Pair<Alarm, Instant>?,
    now: Instant,
    appZone: ZoneId,
    horizontalPadding: Dp,
    onScheduleNap: (Int) -> Unit,
    onCancelNap: (Alarm) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WidgetCardHeader(
                iconRes = PaneIcons.Clock,
                title = stringResource(R.string.widget_quick_nap_title),
                badgeText = if (activeNap != null) {
                    stringResource(R.string.widget_quick_nap_active_badge)
                } else {
                    stringResource(R.string.widget_quick_nap_idle_badge)
                },
                badgeFill = if (activeNap != null) {
                    scheme.primary.copy(alpha = if (isDark) 0.24f else 0.12f)
                } else {
                    scheme.surfaceContainerHigh
                },
                badgeTextColor = if (activeNap != null) scheme.primary else scheme.onSurfaceVariant,
            )

            if (activeNap != null) {
                val (napAlarm, targetInstant) = activeNap
                val targetTime = ZonedDateTime.ofInstant(targetInstant, appZone).toLocalTime()
                val remaining = formatRemainingSummary(now, targetInstant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = targetTime.hm(),
                            style = clockStyle(30.sp, FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = if (remaining.isSoon) {
                                remaining.text
                            } else {
                                stringResource(R.string.widget_quick_nap_remaining_format, remaining.text)
                            },
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    WidgetActionPill(
                        label = stringResource(R.string.widget_quick_nap_cancel),
                        emphasized = false,
                        onClick = { onCancelNap(napAlarm) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickNapPresets.forEach { minutes ->
                    NapPresetPill(
                        label = stringResource(R.string.widget_quick_nap_preset_format, minutes),
                        modifier = Modifier.weight(1f),
                        onClick = { onScheduleNap(minutes) },
                    )
                }
            }
        }
    }
}

@Composable
fun SleepDurationWidgetCard(
    nextFullAlarm: Pair<Alarm, Instant>?,
    now: Instant,
    appZone: ZoneId,
    horizontalPadding: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val targetLabel = nextFullAlarm?.let { (_, instant) ->
                formatCompactNextAlarm(instant, now, appZone)
            }
            WidgetCardHeader(
                iconRes = PaneIcons.Moon,
                title = stringResource(R.string.widget_sleep_duration_title),
                badgeText = targetLabel,
                badgeFill = scheme.surfaceContainerHigh,
                badgeTextColor = scheme.onSurfaceVariant,
            )

            if (nextFullAlarm == null) {
                Text(
                    text = stringResource(R.string.widget_sleep_duration_empty),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                val (_, nextInstant) = nextFullAlarm
                val totalMinutes = Duration.between(now, nextInstant).toMinutes().coerceAtLeast(0L)
                if (totalMinutes > 24L * 60L) {
                    Text(
                        text = stringResource(R.string.widget_sleep_duration_over_24h),
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.widget_sleep_duration_over_24h_desc_format,
                            formatCompactNextAlarm(nextInstant, now, appZone),
                        ),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = scheme.onSurfaceVariant,
                    )
                } else {
                    val hours = (totalMinutes / 60L).toInt()
                    val mins = (totalMinutes % 60L).toInt()
                    val cycles = (totalMinutes / 90L).toInt()
                    val durationText = when {
                        hours > 0 && mins > 0 -> stringResource(R.string.widget_sleep_duration_hm_format, hours, mins)
                        hours > 0 -> stringResource(R.string.widget_sleep_duration_h_format, hours)
                        else -> stringResource(R.string.widget_sleep_duration_m_format, mins.coerceAtLeast(1))
                    }
                    val cycleHint = if (cycles >= 1) {
                        stringResource(R.string.widget_sleep_duration_cycles_format, cycles)
                    } else {
                        stringResource(R.string.widget_sleep_duration_short_nap_hint)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = durationText,
                                style = clockStyle(26.sp, FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = cycleHint,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TomorrowHolidayWidgetCard(
    alarms: List<Alarm>,
    now: Instant,
    appZone: ZoneId,
    horizontalPadding: Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val isDark = extended.isDark
    val tomorrow = remember(now, appZone) {
        now.atZone(appZone).toLocalDate().plusDays(1)
    }
    val calendar = RegionConfig.workdayCalendar
    val tomorrowSupported = calendar.isSupportedYear(tomorrow.year)
    val maxSupportedYear = calendar.maxSupportedYear
    val isHoliday = calendar.isOfficialHoliday(tomorrow)
    val isMakeup = calendar.isMakeupWorkday(tomorrow)
    val isWorkday = calendar.isWorkday(tomorrow)

    val tomorrowAlarmCount = remember(alarms, tomorrow, appZone) {
        countAlarmsFiringOnDate(alarms, tomorrow, appZone)
    }

    val badgeLabel = when {
        isHoliday -> stringResource(R.string.widget_tomorrow_badge_holiday)
        isMakeup -> stringResource(R.string.widget_tomorrow_badge_makeup)
        isWorkday -> stringResource(R.string.widget_tomorrow_badge_workday)
        else -> stringResource(R.string.widget_tomorrow_badge_weekend)
    }
    val restGreen = if (isDark) Color(0xFF34D399) else Color(0xFF15803D)
    val badgeColor = when {
        isMakeup -> Color(0xFFD97706)
        isHoliday || !isWorkday -> restGreen
        else -> scheme.onSurfaceVariant
    }
    val badgeFill = when {
        isMakeup -> Color(0xFFD97706).copy(alpha = if (isDark) 0.24f else 0.14f)
        isHoliday || !isWorkday -> restGreen.copy(alpha = if (isDark) 0.22f else 0.14f)
        else -> scheme.surfaceContainerHigh
    }
    val dateLine = tomorrow.mdE()
    val countLine = if (tomorrowAlarmCount > 0) {
        stringResource(R.string.widget_tomorrow_alarm_count_format, tomorrowAlarmCount)
    } else {
        stringResource(R.string.widget_tomorrow_alarm_count_zero)
    }

    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WidgetCardHeader(
                iconRes = PaneIcons.Calendar,
                title = stringResource(R.string.widget_tomorrow_holiday_title),
                badgeText = badgeLabel,
                badgeFill = badgeFill,
                badgeTextColor = badgeColor,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = dateLine,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                )
                Text(
                    text = countLine,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isMakeup) {
                Text(
                    text = stringResource(R.string.widget_tomorrow_makeup_hint),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFD97706),
                )
            }
            if (!tomorrowSupported && maxSupportedYear != null) {
                Text(
                    text = stringResource(R.string.holiday_calendar_outdated_format, maxSupportedYear),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = extended.warning,
                )
            }
        }
    }
}

@Composable
fun TravelTimezoneWidgetCard(
    zoneState: AppSettings.ZoneState,
    alarmZone: ZoneId,
    now: Instant,
    horizontalPadding: Dp,
    onSwitchBackHome: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val homeZoneId = zoneState.home ?: return
    val homeZone = remember(homeZoneId) { runCatching { ZoneId.of(homeZoneId) }.getOrNull() } ?: return
    val awayZdt = ZonedDateTime.ofInstant(now, alarmZone)
    val homeZdt = ZonedDateTime.ofInstant(now, homeZone)
    val awayTime = awayZdt.toLocalTime()
    val homeTime = homeZdt.toLocalTime()
    val homeDaySuffix = if (homeZdt.toLocalDate() != awayZdt.toLocalDate()) {
        " · ${formatRelativeDay(homeZdt.toLocalDate(), awayZdt.toLocalDate())}"
    } else {
        ""
    }
    val awayName = placeName(alarmZone)
    val homeName = placeName(homeZone)

    val offsetDiffSeconds = alarmZone.rules.getOffset(now).totalSeconds - homeZone.rules.getOffset(now).totalSeconds
    val diffText = if (offsetDiffSeconds == 0) {
        stringResource(R.string.widget_travel_diff_same)
    } else {
        formatZoneOffsetDiff(offsetDiffSeconds)
    }

    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WidgetCardHeader(
                iconRes = PaneIcons.WorldClock,
                title = stringResource(R.string.widget_travel_timezone_title),
                badgeText = diffText,
                badgeFill = scheme.surfaceContainerHigh,
                badgeTextColor = scheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.widget_travel_current_label, awayName),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = awayTime.hm(),
                            style = clockStyle(22.sp, FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.widget_travel_home_label, homeName) + homeDaySuffix,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = homeTime.hm(),
                            style = clockStyle(22.sp, FontWeight.Normal),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                WidgetActionPill(
                    label = stringResource(R.string.widget_travel_switch_back),
                    emphasized = true,
                    onClick = onSwitchBackHome,
                )
            }
        }
    }
}

@Composable
private fun WidgetCardHeader(
    @DrawableRes iconRes: Int,
    title: String,
    badgeText: String? = null,
    badgeFill: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    badgeTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = scheme.onSurfaceVariant,
            )
            Text(
                text = title,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(badgeFill)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    text = badgeText,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = badgeTextColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun NapPresetPill(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedRectangle(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .alpha(if (pressed) 0.72f else 1f)
            .background(scheme.surfaceContainerHigh)
            .border(
                width = 0.6.dp,
                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f),
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WidgetActionPill(
    label: String,
    emphasized: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill = if (emphasized) scheme.primary else scheme.surfaceContainerHigh
    val textColor = if (emphasized) scheme.onPrimary else scheme.onSurface
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(PillShape)
            .alpha(if (pressed) 0.72f else 1f)
            .background(fill)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
        )
    }
}

internal fun findActiveQuickNap(
    alarms: List<Alarm>,
    now: Instant,
    appZone: ZoneId,
): Pair<Alarm, Instant>? = alarms
    .filter { it.enabled && it.autoDeleteAfterDismiss }
    .mapNotNull { alarm ->
        NextTriggerCalculator.nextIncludingSnooze(alarm, now, appZone)?.let { alarm to it }
    }
    .minByOrNull { it.second }

internal fun findNextFullScreenAlarm(
    alarms: List<Alarm>,
    now: Instant,
    appZone: ZoneId,
): Pair<Alarm, Instant>? = alarms
    .filter { it.enabled && it.reminderStyle == ReminderStyle.FULL_ALARM }
    .mapNotNull { alarm ->
        NextTriggerCalculator.nextIncludingSnooze(alarm, now, appZone)?.let { alarm to it }
    }
    .minByOrNull { it.second }

internal fun countAlarmsFiringOnDate(
    alarms: List<Alarm>,
    targetDate: LocalDate,
    appZone: ZoneId,
): Int {
    val probeStart = targetDate.atStartOfDay(appZone).toInstant().minusSeconds(1)
    return alarms.count { alarm ->
        if (!alarm.enabled || alarm.autoDeleteAfterDismiss) return@count false
        val next = NextTriggerCalculator.next(alarm, probeStart, appZone) ?: return@count false
        next.atZone(appZone).toLocalDate() == targetDate
    }
}
