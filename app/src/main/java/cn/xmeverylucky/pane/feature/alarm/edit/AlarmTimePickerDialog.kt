package cn.xmeverylucky.pane.feature.alarm.edit

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneCompactTextField
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.formatRemainingSummary
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import java.io.IOException
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

internal enum class TimeField { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AlarmTimeDialog(
    initial: LocalTime,
    draft: Alarm,
    field: TimeField,
    alarmZone: ZoneId,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberTimePickerState(initial.hour, initial.minute, is24Hour = true)
    var useKeyboardInput by remember { mutableStateOf(false) }
    var timeModified by remember { mutableStateOf(false) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(state.hour, state.minute) {
        if (!initialized) {
            initialized = true
        } else {
            timeModified = true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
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
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.edit_time_dialog_title), fontSize = 14.sp, color = scheme.onSurfaceVariant)
                    TextButton(
                        onClick = { useKeyboardInput = !useKeyboardInput },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            stringResource(
                                if (useKeyboardInput) R.string.edit_time_switch_dial else R.string.edit_time_switch_keyboard,
                            ),
                            fontSize = 13.sp,
                        )
                    }
                }
                if (useKeyboardInput) {
                    NoClipboardTimeInput(state)
                } else {
                    TimePicker(state)
                }
                if (timeModified) {
                    val picked = LocalTime.of(state.hour, state.minute)
                    val previewDraft = if (field == TimeField.START) draft.copy(windowStart = picked) else draft.copy(windowEnd = picked)
                    val now = Instant.now()
                    val nextAt = nextTriggerForPreview(previewDraft, alarmZone, now)
                    val hint = if (nextAt != null) {
                        val remaining = formatRemainingSummary(now, nextAt)
                        when {
                            remaining.isSoon && draft.enabled -> remaining.text
                            remaining.isSoon -> stringResource(R.string.edit_next_ring_after_enable_format, remaining.text)
                            else -> stringResource(
                                if (draft.enabled) R.string.edit_next_ring_enabled_format else R.string.edit_next_ring_disabled_format,
                                remaining.text,
                            )
                        }
                    } else {
                        stringResource(R.string.edit_upcoming_none)
                    }
                    Text(
                        text = hint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (nextAt != null) scheme.onSurface else scheme.error,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoClipboardTimeInput(state: TimePickerState) {
    val scheme = MaterialTheme.colorScheme
    var hourText by remember(state) { mutableStateOf("%02d".format(state.hour)) }
    var minuteText by remember(state) { mutableStateOf("%02d".format(state.minute)) }
    LaunchedEffect(state, state.hour) {
        if (hourText.toIntOrNull() != state.hour) {
            hourText = "%02d".format(state.hour)
        }
    }
    LaunchedEffect(state, state.minute) {
        if (minuteText.toIntOrNull() != state.minute) {
            minuteText = "%02d".format(state.minute)
        }
    }
    val boxShape = RoundedRectangle(14.dp)

    Row(
        modifier = Modifier.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(64.dp)
                .clip(boxShape)
                .background(scheme.surfaceContainerHigh)
                .border(0.8.dp, scheme.paneOutlineHairline, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            PaneCompactTextField(
                value = hourText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(2)
                    val parsed = digits.toIntOrNull()
                    if (digits.isEmpty() || (parsed != null && parsed in 0..23)) {
                        hourText = digits
                        if (parsed != null) state.hour = parsed
                    }
                },
                placeholder = "00",
                contentDescription = "HH",
                fontSize = 32.sp,
                keyboardType = KeyboardType.Number,
                maxLength = 2,
            )
        }
        Text(
            text = ":",
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(64.dp)
                .clip(boxShape)
                .background(scheme.surfaceContainerHigh)
                .border(0.8.dp, scheme.paneOutlineHairline, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            PaneCompactTextField(
                value = minuteText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(2)
                    val parsed = digits.toIntOrNull()
                    if (digits.isEmpty() || (parsed != null && parsed in 0..59)) {
                        minuteText = digits
                        if (parsed != null) state.minute = parsed
                    }
                },
                placeholder = "00",
                contentDescription = "MM",
                fontSize = 32.sp,
                keyboardType = KeyboardType.Number,
                maxLength = 2,
            )
        }
    }
}

internal fun probeForPreview(alarm: Alarm, appZone: ZoneId, now: Instant): Alarm =
    alarm.copy(enabled = true, snoozeAt = null, dismissedUntil = null).let {
        if (!it.isRepeating && (!it.oneShotDateExplicit || it.oneShotDate == null)) {
            it.copy(oneShotDate = NextTriggerCalculator.firstOneShotDate(it, now, appZone))
        } else {
            it
        }
    }

internal fun nextTriggerForPreview(alarm: Alarm, appZone: ZoneId, now: Instant): Instant? =
    NextTriggerCalculator.next(probeForPreview(alarm, appZone, now), now, appZone)

@Composable
internal fun RingtonePreviewButton(
    ringtoneUri: String?,
    reminderStyle: ReminderStyle,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()
    val unplayableMsg = stringResource(R.string.ringtone_unplayable)
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun stop() {
        player?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: IllegalStateException) {
            }
            try {
                mp.release()
            } catch (_: IllegalStateException) {
            }
        }
        player = null
    }

    LaunchedEffect(player, reminderStyle) {
        if (player != null && reminderStyle == ReminderStyle.GENTLE) {
            delay(2_500L)
            stop()
        }
    }

    DisposableEffect(ringtoneUri, reminderStyle, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stop()
        }
    }

    TextButton(
        onClick = {
            if (player != null) {
                stop()
                return@TextButton
            }
            val started = startRingtonePreview(context, ringtoneUri, reminderStyle) { stop() }
            if (started == null) {
                showPaneSnackbar(snackbarHost, scope, unplayableMsg)
            } else {
                player = started
            }
        },
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        Text(
            stringResource(if (player != null) R.string.edit_ringtone_stop else R.string.edit_ringtone_preview),
            fontSize = 13.sp,
        )
    }
}

private fun startRingtonePreview(
    context: Context,
    ringtoneUri: String?,
    reminderStyle: ReminderStyle,
    onDone: () -> Unit,
): MediaPlayer? {
    val isGentle = reminderStyle == ReminderStyle.GENTLE
    val defaultType = if (isGentle) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_ALARM
    val uri = ringtoneUri?.let(Uri::parse)
        ?: RingtoneManager.getDefaultUri(defaultType)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ?: return null
    val usage = if (isGentle) AudioAttributes.USAGE_NOTIFICATION else AudioAttributes.USAGE_ALARM
    val mp = MediaPlayer()
    return try {
        mp.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(usage)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        mp.setDataSource(context, uri)
        mp.setOnCompletionListener { onDone() }
        mp.setOnErrorListener { _, _, _ ->
            onDone()
            true
        }
        mp.prepare()
        mp.start()
        mp
    } catch (_: IOException) {
        mp.release()
        null
    } catch (_: IllegalArgumentException) {
        mp.release()
        null
    } catch (_: SecurityException) {
        mp.release()
        null
    } catch (_: IllegalStateException) {
        mp.release()
        null
    }
}
