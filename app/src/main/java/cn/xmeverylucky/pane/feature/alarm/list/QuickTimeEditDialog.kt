package cn.xmeverylucky.pane.feature.alarm.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneSegmentedSelector
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.feature.alarm.edit.NoClipboardTimeInput
import cn.xmeverylucky.pane.format.hm
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickTimeEditDialog(
    alarm: Alarm,
    onDismiss: () -> Unit,
    onConfirm: (Alarm) -> Unit,
) {
    val isWindow = alarm.mode != AlarmMode.FIXED && alarm.windowEnd != null
    var editingEnd by remember(alarm.id) { mutableStateOf(false) }
    var draftStart by remember(alarm.id) { mutableStateOf(alarm.windowStart) }
    var draftEnd by remember(alarm.id) { mutableStateOf(alarm.windowEnd ?: alarm.windowStart.plusMinutes(30)) }
    var useKeyboardInput by remember { mutableStateOf(false) }

    val activeTime = if (editingEnd) draftEnd else draftStart
    val pickerState = rememberTimePickerState(
        initialHour = activeTime.hour,
        initialMinute = activeTime.minute,
        is24Hour = true,
    )

    LaunchedEffect(editingEnd) {
        val target = if (editingEnd) draftEnd else draftStart
        pickerState.hour = target.hour
        pickerState.minute = target.minute
    }

    fun captureCurrentPicker() {
        val picked = LocalTime.of(pickerState.hour, pickerState.minute)
        if (editingEnd) {
            draftEnd = picked
        } else {
            draftStart = picked
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    captureCurrentPicker()
                    val updated = if (isWindow) {
                        alarm.copy(windowStart = draftStart, windowEnd = draftEnd)
                    } else {
                        alarm.copy(windowStart = draftStart)
                    }
                    onConfirm(updated)
                },
            ) {
                Text(stringResource(R.string.common_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.edit_time_dialog_title),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                if (isWindow) {
                    PaneSegmentedSelector(
                        options = listOf(
                            false to "${stringResource(R.string.edit_time_start)} ${draftStart.hm()}",
                            true to "${stringResource(R.string.edit_time_end)} ${draftEnd.hm()}",
                        ),
                        selected = editingEnd,
                        onSelect = { nextEnd ->
                            if (nextEnd != editingEnd) {
                                captureCurrentPicker()
                                editingEnd = nextEnd
                            }
                        },
                    )
                }
                if (useKeyboardInput) {
                    NoClipboardTimeInput(pickerState)
                } else {
                    TimePicker(pickerState)
                }
            }
        },
    )
}
