package cn.xmeverylucky.pane.feature.alarm.edit

import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSegmentedSelector
import cn.xmeverylucky.pane.core.designsystem.component.PaneSlider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSwitch
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.data.RingtoneFiles
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import com.kyant.shapes.RoundedRectangle
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
internal fun AlarmMoreSettingsSection(
    draft: Alarm,
    isNew: Boolean,
    alarmZone: ZoneId,
    importing: Boolean,
    globalVibrate: Boolean,
    onChange: (Alarm) -> Unit,
    onPickZone: () -> Unit,
    onPickSystem: () -> Unit,
    onPickMusic: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PaneDivider()

        val silentLabel = stringResource(R.string.edit_ringtone_silent)
        val defaultNotifLabel = stringResource(R.string.edit_ringtone_default_notif)
        val defaultAlarmLabel = stringResource(R.string.edit_ringtone_default_alarm)
        val defaultFallbackLabel = stringResource(R.string.edit_ringtone_default)
        val ringtoneTitle = remember(
            draft.ringtoneUri,
            draft.reminderStyle,
            silentLabel,
            defaultNotifLabel,
            defaultAlarmLabel,
            defaultFallbackLabel,
        ) {
            val uri = draft.ringtoneUri
            when (uri) {
                Alarm.SILENT_URI -> silentLabel
                null -> if (draft.reminderStyle == ReminderStyle.GENTLE) defaultNotifLabel else defaultAlarmLabel
                else -> RingtoneFiles.displayName(context, uri)
                    ?: try {
                        RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context)
                    } catch (_: SecurityException) {
                        null
                    }
                    ?: defaultFallbackLabel
            }
        }
        var menu by remember { mutableStateOf(false) }
        val pickRingtoneA11y = stringResource(R.string.edit_pick_ringtone_a11y)
        SettingRow(Modifier.clickable(onClickLabel = pickRingtoneA11y) { menu = true }) {
            Text(
                stringResource(if (draft.reminderStyle == ReminderStyle.GENTLE) R.string.edit_tone_label else R.string.edit_ringtone_label),
                fontSize = 15.sp,
                color = scheme.onSurface,
            )
            Spacer(Modifier.width(12.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (draft.ringtoneUri != Alarm.SILENT_URI) {
                    RingtonePreviewButton(draft.ringtoneUri, draft.reminderStyle)
                }
                Box(Modifier.weight(1f, fill = false)) {
                    ValueWithChevron(if (importing) stringResource(R.string.edit_ringtone_importing) else ringtoneTitle)
                    DropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        shape = RoundedRectangle(16.dp),
                    ) {
                        DropdownMenuItem(
                            text = { Text(silentLabel) },
                            onClick = {
                                menu = false
                                onChange(draft.copy(ringtoneUri = Alarm.SILENT_URI, vibrate = true))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (draft.reminderStyle == ReminderStyle.GENTLE) defaultNotifLabel else defaultAlarmLabel) },
                            onClick = {
                                menu = false
                                onChange(draft.copy(ringtoneUri = null))
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_ringtone_system)) },
                            onClick = { menu = false; onPickSystem() },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_ringtone_local)) },
                            enabled = !importing,
                            onClick = { menu = false; onPickMusic() },
                        )
                    }
                }
            }
        }

        PaneDivider()

        val vibrateInteraction = remember { MutableInteractionSource() }
        Column {
            SettingRow(
                Modifier.toggleable(
                    value = draft.vibrate,
                    interactionSource = vibrateInteraction,
                    indication = null,
                    role = Role.Switch,
                    onValueChange = { onChange(draft.copy(vibrate = it)) },
                ),
            ) {
                Text(stringResource(R.string.edit_vibrate_label), Modifier.weight(1f), fontSize = 15.sp, color = scheme.onSurface)
                PaneSwitch(checked = draft.vibrate, onCheckedChange = null, interactionSource = vibrateInteraction)
            }
            if (!globalVibrate) {
                Text(
                    stringResource(R.string.edit_global_vibrate_off_hint),
                    Modifier.padding(bottom = 4.dp),
                    fontSize = 12.sp,
                    color = extended.warning,
                )
            }
        }

        PaneDivider()

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(if (draft.reminderStyle == ReminderStyle.GENTLE) R.string.edit_snooze_gentle_label else R.string.edit_snooze_label),
                    fontSize = 15.sp,
                    color = scheme.onSurface,
                )
                Text(
                    stringResource(R.string.edit_snooze_minutes_format, draft.snoozeMinutes),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                )
            }
            PaneSlider(
                value = draft.snoozeMinutes.toFloat(),
                onValueChange = { onChange(draft.copy(snoozeMinutes = it.roundToInt())) },
                valueRange = 1f..30f,
                steps = 28,
            )
        }

        PaneDivider()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_reminder_style_label), fontSize = 15.sp, color = scheme.onSurface)
            PaneSegmentedSelector(
                options = listOf(
                    ReminderStyle.FULL_ALARM to stringResource(R.string.alarm_style_full),
                    ReminderStyle.GENTLE to stringResource(R.string.alarm_style_gentle),
                ),
                selected = draft.reminderStyle,
                onSelect = { style -> onChange(draft.copy(reminderStyle = style)) },
            )
            Text(
                stringResource(
                    if (draft.reminderStyle == ReminderStyle.GENTLE) {
                        R.string.edit_reminder_style_gentle_desc
                    } else {
                        R.string.edit_reminder_style_full_desc
                    },
                ),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
        }

        PaneDivider()

        val waterLabel = stringResource(R.string.habit_template_water_label)
        val standLabel = stringResource(R.string.habit_template_stand_label)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_habit_label), fontSize = 15.sp, color = scheme.onSurface)
            PaneSegmentedSelector(
                options = listOf(
                    HabitType.NONE to stringResource(R.string.edit_habit_none),
                    HabitType.WATER to stringResource(R.string.edit_habit_water_option),
                    HabitType.STAND to stringResource(R.string.edit_habit_stand_option),
                ),
                selected = draft.habitType,
                onSelect = { type ->
                    val autoLabel = when {
                        draft.label.isNotBlank() -> draft.label
                        type == HabitType.WATER -> waterLabel
                        type == HabitType.STAND -> standLabel
                        else -> ""
                    }
                    onChange(draft.copy(habitType = type, label = autoLabel))
                },
            )
            if (draft.habitType != HabitType.NONE) {
                Text(
                    stringResource(R.string.edit_habit_desc),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        PaneDivider()

        val zone = NextTriggerCalculator.zoneOf(draft, alarmZone)
        Column(Modifier.clickable(onClick = onPickZone).padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.edit_zone_row_label), fontSize = 15.sp, color = scheme.onSurface)
                Spacer(Modifier.width(12.dp))
                ValueWithChevron(
                    if (draft.zoneId == null) {
                        stringResource(R.string.edit_zone_follow_value_format, placeName(alarmZone))
                    } else {
                        "${placeName(zone)} · ${shortUtcOffset(zone)}"
                    },
                    Modifier.weight(1f).wrapContentWidth(Alignment.End),
                )
            }
            Text(
                if (draft.zoneId == null) {
                    stringResource(R.string.edit_zone_follow_hint_format, draft.windowStart.hm())
                } else {
                    stringResource(R.string.edit_zone_fixed_hint_format, placeName(zone), draft.windowStart.hm())
                },
                Modifier.padding(top = 4.dp),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
        }

        if (!isNew) {
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedRectangle(14.dp))
                    .clickable(role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.alarm_delete),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.error,
                )
            }
        }
    }
}

@Composable
private fun SettingRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ValueWithChevron(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            Modifier.weight(1f, fill = false),
            fontSize = 14.sp,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(painterResource(PaneIcons.ChevronRight), contentDescription = null, Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
    }
}
