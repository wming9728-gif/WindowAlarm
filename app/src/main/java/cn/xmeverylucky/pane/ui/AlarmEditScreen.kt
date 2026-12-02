package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.RingtoneFiles
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.format.describeDays
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.formatRemaining
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.narrowWeekdayLabel
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import cn.xmeverylucky.pane.format.shortWeekday
import cn.xmeverylucky.pane.format.upcomingDateTag
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditScreen(
    initial: Alarm,
    isNew: Boolean = initial.id == 0L,
    alarmZone: ZoneId,
    pinned: List<PinnedZone>,
    globalVibrate: Boolean = true,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onCancel: () -> Unit,
) {
    val normalizedInitial = remember(initial.id, isNew) {
        if (!RegionConfig.supportsHolidaySchedule && initial.scheduleMode != ScheduleMode.WEEKDAYS) {
            initial.copy(
                scheduleMode = ScheduleMode.WEEKDAYS,
                weekdays = if (initial.scheduleMode == ScheduleMode.CN_WORKDAY) Alarm.MON_TO_FRI else Alarm.SAT_SUN,
            )
        } else {
            initial
        }
    }
    var draft by remember(initial.id, isNew) { mutableStateOf(normalizedInitial) }
    var timeDialog by remember { mutableStateOf<TimeField?>(null) }
    var dateDialog by remember { mutableStateOf<DateField?>(null) }
    var zoneDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            draft = draft.copy(ringtoneUri = uri?.toString())
        }
    }

    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val importFailedMsg = stringResource(R.string.edit_import_failed)
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { RingtoneFiles.import(context, uri) }
            importing = false
            result
                .onSuccess { draft = draft.copy(ringtoneUri = it.toString()) }
                .onFailure { Toast.makeText(context, it.message ?: importFailedMsg, Toast.LENGTH_LONG).show() }
        }
    }

    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val baseTop = Glass.BaseTop
    val noRingtonePickerMsg = stringResource(R.string.edit_no_ringtone_picker)
    val noFilePickerMsg = stringResource(R.string.edit_no_file_picker)
    val invalidGridWindowMsg = stringResource(R.string.edit_invalid_grid_window_hint)
    val hasValidWindowPoints = remember(draft.mode, draft.windowStart, draft.windowEnd, draft.intervalMinutes) {
        NextTriggerCalculator.hasValidWindowPoints(draft)
    }
    val trySave = {
        if (hasValidWindowPoints) {
            onSave(draft)
        } else {
            Toast.makeText(context, invalidGridWindowMsg, Toast.LENGTH_LONG).show()
        }
    }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(pageLayer)) {
            Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
            CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(topInsets)
                        .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                        .fadeTopEdge(enabled = scrollState.canScrollBackward)
                        .verticalScroll(scrollState)
                        .padding(start = 20.dp, top = EditTopBarHeight + 8.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    TimingCard(draft, alarmZone = alarmZone, onChange = { draft = it }, onPickTime = { timeDialog = it })
                    RepeatCard(draft, onChange = { draft = it }, onPickDate = { dateDialog = it })
                    SettingsCard(
                        draft = draft,
                        alarmZone = alarmZone,
                        importing = importing,
                        globalVibrate = globalVibrate,
                        onChange = { draft = it },
                        onPickZone = { zoneDialog = true },
                        onPickSystem = {
                            val existingUri = draft.ringtoneUri?.let(Uri::parse)?.takeIf { it.scheme == "content" }
                            runCatching {
                                ringtonePicker.launch(
                                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri),
                                )
                            }.onFailure {
                                Toast.makeText(context, noRingtonePickerMsg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPickMusic = {
                            runCatching {
                                musicPicker.launch(arrayOf("audio/*"))
                            }.onFailure {
                                Toast.makeText(context, noFilePickerMsg, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                    UpcomingCard(draft, alarmZone, hasValidWindowPoints)

                    LiquidButton(
                        onClick = trySave,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(54.dp),
                    ) { Text(stringResource(R.string.common_save), fontSize = 16.sp, fontWeight = FontWeight.Medium) }
                    if (!isNew) {
                        TextButton(onClick = { onDelete(initial) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.alarm_delete), fontSize = 14.sp, color = Glass.Danger)
                        }
                    }
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(
                                0f to baseTop.copy(alpha = 0.97f),
                                0.72f to baseTop.copy(alpha = 0.92f),
                                1f to baseTop.copy(alpha = 0f),
                            ),
                        )
                    }
                    .windowInsetsPadding(topInsets)
                    .height(EditTopBarHeight + 24.dp),
            )
        }
        EditTopBar(
            title = stringResource(if (isNew) R.string.edit_title_new else R.string.edit_title_edit),
            backdrop = pageLayer,
            onCancel = onCancel,
            onSave = trySave,
            modifier = Modifier.windowInsetsPadding(topInsets),
        )
    }

    timeDialog?.let { field ->
        val current = if (field == TimeField.START) draft.windowStart else (draft.windowEnd ?: draft.windowStart)
        TimeDialog(
            initial = current,
            draft = draft,
            field = field,
            alarmZone = alarmZone,
            onDismiss = { timeDialog = null },
            onConfirm = { time ->
                draft = if (field == TimeField.START) draft.copy(windowStart = time) else draft.copy(windowEnd = time)
                timeDialog = null
            },
        )
    }

    dateDialog?.let { field ->
        val initialDate = if (field == DateField.ONE_SHOT) {
            draft.oneShotDate?.takeIf { draft.oneShotDateExplicit } ?: LocalDate.now(alarmZone)
        } else {
            LocalDate.now(alarmZone)
        }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { dateDialog = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        draft = when (field) {
                            DateField.SKIP -> draft.copy(
                                skipDates = draft.skipDates + date,
                                includeDates = draft.includeDates - date,
                            )
                            DateField.INCLUDE -> draft.copy(
                                includeDates = draft.includeDates + date,
                                skipDates = draft.skipDates - date,
                            )
                            DateField.ONE_SHOT -> draft.copy(oneShotDate = date, oneShotDateExplicit = true)
                        }
                    }
                    dateDialog = null
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { dateDialog = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        ) { DatePicker(state) }
    }

    if (zoneDialog) {
        TimeZonePickerDialog(
            title = stringResource(R.string.edit_zone_dialog_title),
            selected = draft.zoneId,
            followOption = stringResource(R.string.edit_zone_follow_title) to
                stringResource(R.string.edit_zone_follow_desc_format, placeName(alarmZone)),
            pinned = pinned,
            onDismiss = { zoneDialog = false },
            onSelect = {
                draft = draft.copy(zoneId = it)
                zoneDialog = false
            },
        )
    }
}

private enum class TimeField { START, END }
private enum class DateField { ONE_SHOT, SKIP, INCLUDE }

private val EditTopBarHeight = 60.dp

@Composable
private fun EditTopBar(
    title: String,
    backdrop: Backdrop,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(EditTopBarHeight).padding(horizontal = 16.dp)) {
        LiquidButton(
            onClick = onCancel,
            modifier = Modifier.align(Alignment.CenterStart).height(44.dp),
            backdrop = backdrop,
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) { Text(stringResource(R.string.common_cancel), fontSize = 16.sp) }
        Text(title, Modifier.align(Alignment.Center), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        LiquidButton(
            onClick = onSave,
            modifier = Modifier.align(Alignment.CenterEnd).height(44.dp),
            backdrop = backdrop,
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) { Text(stringResource(R.string.common_save), fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun TimingCard(
    draft: Alarm,
    alarmZone: ZoneId,
    onChange: (Alarm) -> Unit,
    onPickTime: (TimeField) -> Unit,
) {
    GlassCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        NameField(draft.label) { onChange(draft.copy(label = it)) }
        HorizontalDivider(color = Glass.Divider)
        ModeSelector(draft.mode) { mode ->
            val end = draft.windowEnd ?: draft.windowStart.plusMinutes(30)
            onChange(draft.copy(mode = mode, windowEnd = if (mode == AlarmMode.FIXED) draft.windowEnd else end))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (draft.mode == AlarmMode.FIXED) {
                TimeBlock(stringResource(R.string.edit_time_label), draft.windowStart, Modifier.weight(1f)) {
                    onPickTime(TimeField.START)
                }
            } else {
                val end = draft.windowEnd ?: draft.windowStart
                TimeBlock(stringResource(R.string.edit_time_start), draft.windowStart, Modifier.weight(1f)) {
                    onPickTime(TimeField.START)
                }
                Box(
                    Modifier
                        .padding(start = 10.dp, top = 18.dp, end = 10.dp)
                        .width(22.dp)
                        .height(1.dp)
                        .background(Glass.InkSoft),
                )
                TimeBlock(
                    stringResource(
                        if (end.isBefore(draft.windowStart)) {
                            R.string.edit_time_end_next_day
                        } else {
                            R.string.edit_time_end
                        },
                    ),
                    end,
                    Modifier.weight(1f),
                ) { onPickTime(TimeField.END) }
            }
        }
        when (draft.mode) {
            AlarmMode.REPEAT_IN_WINDOW -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabelValue(
                    stringResource(R.string.edit_interval_label),
                    stringResource(R.string.edit_interval_value_format, draft.intervalMinutes),
                    labelSize = 13,
                )
                GlassSlider(
                    value = draft.intervalMinutes.toFloat().coerceIn(1f, 120f),
                    onValueChange = { onChange(draft.copy(intervalMinutes = it.roundToInt())) },
                    valueRange = 1f..120f,
                    steps = 118,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                        val selected = draft.intervalMinutes == mins
                        val chipShape = PillShape
                        Box(
                            Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(chipShape)
                                .background(if (selected) Glass.Accent.copy(alpha = 0.16f) else Glass.Ink.copy(alpha = 0.06f))
                                .clickable { onChange(draft.copy(intervalMinutes = mins)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.edit_interval_chip_format, mins),
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                                color = if (selected) Glass.Accent else Glass.InkSoft,
                            )
                        }
                    }
                }
            }
            AlarmMode.RANDOM_IN_WINDOW -> Text(
                stringResource(R.string.edit_random_hint),
                fontSize = 12.sp,
                color = Glass.InkSoft,
            )
            AlarmMode.FIXED -> Unit
        }
        val previewPair = remember(
            draft.id,
            draft.mode,
            draft.windowStart,
            draft.windowEnd,
            draft.intervalMinutes,
            draft.scheduleMode,
            draft.weekdays,
            draft.oneShotDate,
            draft.oneShotDateExplicit,
            draft.skipDates,
            draft.includeDates,
            draft.zoneId,
            alarmZone,
        ) {
            val now = Instant.now()
            now to nextTriggerForPreview(draft, alarmZone, now)
        }
        val (now, nextAt) = previewPair
        val hasValidPoints = remember(draft.mode, draft.windowStart, draft.windowEnd, draft.intervalMinutes) {
            NextTriggerCalculator.hasValidWindowPoints(draft)
        }
        if (!hasValidPoints) {
            HorizontalDivider(color = Glass.Divider)
            Text(
                stringResource(R.string.edit_invalid_grid_window_hint),
                fontSize = 13.sp,
                color = Glass.Danger,
            )
        } else if (nextAt != null) {
            HorizontalDivider(color = Glass.Divider)
            val remaining = formatRemaining(now, nextAt)
            Text(
                stringResource(
                    if (draft.enabled) R.string.edit_next_ring_enabled_format else R.string.edit_next_ring_disabled_format,
                    remaining,
                ),
                fontSize = 13.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit) {
    val nameA11y = stringResource(R.string.edit_name_a11y)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.edit_name_label), fontSize = 12.sp, color = Glass.InkSoft)
        val shape = RoundedRectangle(12.dp)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = nameA11y },
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, color = Glass.Ink),
            cursorBrush = SolidColor(Glass.Accent),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .height(44.dp)
                        .clip(shape)
                        .background(Glass.InputFill)
                        .border(1.dp, Glass.Rim, shape)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            stringResource(R.string.edit_name_placeholder),
                            fontSize = 16.sp,
                            color = Glass.InkSoft.copy(alpha = 0.6f),
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun ModeSelector(selected: AlarmMode, onSelect: (AlarmMode) -> Unit) {
    GlassSegmentedSelector(
        options = listOf(
            AlarmMode.FIXED to stringResource(R.string.alarm_mode_fixed),
            AlarmMode.REPEAT_IN_WINDOW to stringResource(R.string.alarm_mode_repeat),
            AlarmMode.RANDOM_IN_WINDOW to stringResource(R.string.alarm_mode_random),
        ),
        selected = selected,
        onSelect = onSelect,
    )
}

@Composable
private fun TimeBlock(label: String, time: LocalTime, modifier: Modifier, onClick: () -> Unit) {
    val clickLabel = stringResource(R.string.edit_pick_time_a11y_format, label)
    Column(
        modifier
            .clip(RoundedRectangle(16.dp))
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, fontSize = 12.sp, color = Glass.InkSoft)
        BasicText(
            time.hm(),
            style = clockStyle(54.sp).copy(color = Glass.Ink, textAlign = TextAlign.Center),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 32.sp, maxFontSize = 54.sp),
        )
    }
}

@Composable
private fun LabelValue(label: String, value: String, labelSize: Int = 15) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = labelSize.sp)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatCard(draft: Alarm, onChange: (Alarm) -> Unit, onPickDate: (DateField) -> Unit) {
    val supportedYears = RegionConfig.workdayCalendar.supportedYears
    val effectiveScheduleMode = if (RegionConfig.supportsHolidaySchedule) draft.scheduleMode else ScheduleMode.WEEKDAYS
    GlassCard(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.edit_repeat_label), Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(describeDays(draft), fontSize = 12.sp, color = Glass.InkSoft)
        }
        if (RegionConfig.supportsHolidaySchedule) {
            GlassSegmentedSelector(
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DayOfWeek.entries.forEach { day ->
                        DayCircle(day, draft.repeatsOn(day)) {
                            val nextWeekdays = draft.weekdays xor Alarm.dayBit(day)
                            onChange(
                                if (nextWeekdays == 0) {
                                    draft.copy(weekdays = 0, oneShotDate = null, oneShotDateExplicit = false)
                                } else {
                                    draft.copy(weekdays = nextWeekdays)
                                },
                            )
                        }
                    }
                }
            }
            ScheduleMode.CN_WORKDAY -> Text(
                stringResource(R.string.edit_cn_workday_desc_format, supportedYears.first, supportedYears.last),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
            ScheduleMode.CN_HOLIDAY -> Text(
                stringResource(R.string.edit_cn_holiday_desc_format, supportedYears.first, supportedYears.last),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
        }
        HorizontalDivider(color = Glass.Divider)
        if (draft.isRepeating) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.edit_skip_dates_label), fontSize = 12.sp, color = Glass.InkSoft)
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
                Text(stringResource(R.string.edit_include_dates_label), fontSize = 12.sp, color = Glass.InkSoft)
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
                Text(stringResource(R.string.edit_one_shot_label), fontSize = 12.sp, color = Glass.InkSoft)
                val oneShotText = draft.oneShotDate
                    ?.takeIf { draft.oneShotDateExplicit }
                    ?.let { stringResource(R.string.edit_one_shot_selected_format, it.toString()) }
                    ?: stringResource(R.string.edit_one_shot_next_available)
                Text(
                    oneShotText,
                    Modifier
                        .clip(PillShape)
                        .background(Glass.Chip)
                        .clickable(role = Role.Button) { onPickDate(DateField.ONE_SHOT) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun DayCircle(day: DayOfWeek, selected: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (selected) Glass.Accent else Glass.FillSoft)
            .then(if (selected) Modifier else Modifier.border(1.dp, Glass.Rim, CircleShape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = day.shortWeekday() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.narrowWeekdayLabel(),
            Modifier.clearAndSetSemantics {},
            fontSize = 14.sp,
            color = if (selected) Glass.OnAccent else Glass.Ink,
        )
    }
}

@Composable
private fun DateChip(date: LocalDate, onRemove: () -> Unit) {
    val removeLabel = stringResource(R.string.common_remove)
    Row(
        Modifier
            .height(32.dp)
            .clip(PillShape)
            .background(Glass.Chip)
            .clickable(onClickLabel = removeLabel, onClick = onRemove)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("$date", fontSize = 13.sp)
        Icon(GlassIcons.Close, contentDescription = null, Modifier.size(14.dp), tint = Glass.InkSoft)
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    val dash = Glass.Accent.copy(alpha = 0.5f)
    Box(
        Modifier
            .height(32.dp)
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
        Text(stringResource(R.string.edit_add_chip), fontSize = 13.sp, color = Glass.Accent)
    }
}

@Composable
private fun SettingsCard(
    draft: Alarm,
    alarmZone: ZoneId,
    importing: Boolean,
    globalVibrate: Boolean,
    onChange: (Alarm) -> Unit,
    onPickZone: () -> Unit,
    onPickSystem: () -> Unit,
    onPickMusic: () -> Unit,
) {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
        val zone = NextTriggerCalculator.zoneOf(draft, alarmZone)
        Column(Modifier.clickable(onClick = onPickZone).padding(top = 14.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.edit_zone_row_label), fontSize = 15.sp)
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
                color = Glass.InkSoft,
            )
        }
        HorizontalDivider(color = Glass.Divider)

        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_reminder_style_label), fontSize = 15.sp)
            GlassSegmentedSelector(
                options = listOf(
                    ReminderStyle.FULL_ALARM to stringResource(R.string.alarm_style_full),
                    ReminderStyle.GENTLE to stringResource(R.string.alarm_style_gentle),
                ),
                selected = draft.reminderStyle,
                onSelect = { style ->
                    onChange(draft.copy(reminderStyle = style))
                },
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
                color = Glass.InkSoft,
            )
        }
        HorizontalDivider(color = Glass.Divider)

        val waterLabel = stringResource(R.string.habit_template_water_label)
        val standLabel = stringResource(R.string.habit_template_stand_label)
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_habit_label), fontSize = 15.sp)
            GlassSegmentedSelector(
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
                    color = Glass.InkSoft,
                )
            }
        }
        HorizontalDivider(color = Glass.Divider)

        val silentLabel = stringResource(R.string.edit_ringtone_silent)
        val defaultNotifLabel = stringResource(R.string.edit_ringtone_default_notif)
        val defaultAlarmLabel = stringResource(R.string.edit_ringtone_default_alarm)
        val defaultFallbackLabel = stringResource(R.string.edit_ringtone_default)
        val ringtoneTitle = remember(draft.ringtoneUri, draft.reminderStyle, silentLabel, defaultNotifLabel, defaultAlarmLabel, defaultFallbackLabel) {
            val uri = draft.ringtoneUri
            when (uri) {
                Alarm.SILENT_URI -> silentLabel
                null -> if (draft.reminderStyle == ReminderStyle.GENTLE) defaultNotifLabel else defaultAlarmLabel
                else -> RingtoneFiles.displayName(context, uri)
                    ?: runCatching { RingtoneManager.getRingtone(context, Uri.parse(uri))?.getTitle(context) }.getOrNull()
                    ?: defaultFallbackLabel
            }
        }
        var menu by remember { mutableStateOf(false) }
        val pickRingtoneA11y = stringResource(R.string.edit_pick_ringtone_a11y)
        SettingRow(Modifier.clickable(onClickLabel = pickRingtoneA11y) { menu = true }) {
            Text(
                stringResource(if (draft.reminderStyle == ReminderStyle.GENTLE) R.string.edit_tone_label else R.string.edit_ringtone_label),
                fontSize = 15.sp,
            )
            Spacer(Modifier.width(12.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (draft.ringtoneUri != Alarm.SILENT_URI) {
                    RingtonePreviewButton(draft.ringtoneUri)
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
        HorizontalDivider(color = Glass.Divider)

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
                Text(stringResource(R.string.edit_vibrate_label), Modifier.weight(1f), fontSize = 15.sp)
                GlassSwitch(checked = draft.vibrate, onCheckedChange = null, interactionSource = vibrateInteraction)
            }
            if (!globalVibrate) {
                Text(
                    stringResource(R.string.edit_global_vibrate_off_hint),
                    Modifier.padding(bottom = 10.dp),
                    fontSize = 12.sp,
                    color = Glass.WarningInk,
                )
            }
        }
        HorizontalDivider(color = Glass.Divider)

        Column(Modifier.padding(top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            LabelValue(
                stringResource(if (draft.reminderStyle == ReminderStyle.GENTLE) R.string.edit_snooze_gentle_label else R.string.edit_snooze_label),
                stringResource(R.string.edit_snooze_minutes_format, draft.snoozeMinutes),
            )
            GlassSlider(
                value = draft.snoozeMinutes.toFloat(),
                onValueChange = { onChange(draft.copy(snoozeMinutes = it.roundToInt())) },
                valueRange = 1f..30f,
                steps = 28,
            )
        }
    }
}

@Composable
private fun SettingRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ValueWithChevron(text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            Modifier.weight(1f, fill = false),
            fontSize = 13.sp,
            color = Glass.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(GlassIcons.ChevronRight, contentDescription = null, Modifier.size(14.dp), tint = Glass.InkSoft)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(
    initial: LocalTime,
    draft: Alarm,
    field: TimeField,
    alarmZone: ZoneId,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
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
                    Text(stringResource(R.string.edit_time_dialog_title), fontSize = 14.sp, color = Glass.InkSoft)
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
                    TimeInput(state)
                } else {
                    TimePicker(state)
                }
                if (timeModified) {
                    val picked = LocalTime.of(state.hour, state.minute)
                    val previewDraft = if (field == TimeField.START) draft.copy(windowStart = picked) else draft.copy(windowEnd = picked)
                    val now = Instant.now()
                    val nextAt = nextTriggerForPreview(previewDraft, alarmZone, now)
                    val hint = if (nextAt != null) {
                        val remaining = formatRemaining(now, nextAt)
                        stringResource(
                            if (draft.enabled) R.string.edit_next_ring_enabled_format else R.string.edit_next_ring_disabled_format,
                            remaining,
                        )
                    } else {
                        stringResource(R.string.edit_upcoming_none)
                    }
                    Text(
                        text = hint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (nextAt != null) Glass.Ink else Glass.Danger,
                    )
                }
            }
        },
    )
}

private fun probeForPreview(alarm: Alarm, appZone: ZoneId, now: Instant): Alarm =
    alarm.copy(enabled = true, snoozeAt = null, dismissedUntil = null).let {
        if (!it.isRepeating && (!it.oneShotDateExplicit || it.oneShotDate == null)) {
            it.copy(oneShotDate = NextTriggerCalculator.firstOneShotDate(it, now, appZone))
        } else {
            it
        }
    }

private fun nextTriggerForPreview(alarm: Alarm, appZone: ZoneId, now: Instant): Instant? =
    NextTriggerCalculator.next(probeForPreview(alarm, appZone, now), now, appZone)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpcomingCard(draft: Alarm, appZone: ZoneId, hasValidWindowPoints: Boolean = true) {
    val labels = remember(
        draft.id,
        draft.mode,
        draft.windowStart,
        draft.windowEnd,
        draft.intervalMinutes,
        draft.scheduleMode,
        draft.weekdays,
        draft.oneShotDate,
        draft.oneShotDateExplicit,
        draft.skipDates,
        draft.includeDates,
        draft.zoneId,
        appZone,
    ) {
        val now = Instant.now()
        val probe = probeForPreview(draft, appZone, now)
        val times = NextTriggerCalculator.upcoming(probe, now, appZone, 5)
        val ownZone = NextTriggerCalculator.zoneOf(draft, appZone)
        val fixedZone = draft.zoneId?.let { ZoneId.of(it) }?.takeIf { it.rules != appZone.rules }
        val today = now.atZone(appZone).toLocalDate()
        times.mapIndexed { i, t ->
            val local = t.atZone(appZone)
            val ownDate = t.atZone(ownZone).toLocalDate()
            val sameDayAsPrevious = i > 0 && times[i - 1].atZone(appZone).toLocalDate() == local.toLocalDate()
            val tag = upcomingDateTag(draft, ownDate)
            val day = if (sameDayAsPrevious) "" else formatRelativeDay(local.toLocalDate(), today) + tag + " "
            val alt = fixedZone?.let { " (${placeName(it)} ${t.atZone(it).toLocalTime().hm()})" } ?: ""
            "$day${local.toLocalTime().hm()}$alt"
        }
    }

    GlassCard(
        Modifier.fillMaxWidth(),
        fill = Glass.FillSubtle,
        rim = 0.85f,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.edit_upcoming_title_format, placeName(appZone)),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        HorizontalDivider(color = Glass.Divider)
        if (!hasValidWindowPoints) {
            Text(stringResource(R.string.edit_invalid_grid_window_hint), fontSize = 13.sp, color = Glass.Danger)
        } else if (labels.isEmpty()) {
            Text(stringResource(R.string.edit_upcoming_none), fontSize = 13.sp, color = Glass.Danger)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEach { label ->
                Text(
                    label,
                    Modifier
                        .clip(PillShape)
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, PillShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun RingtonePreviewButton(ringtoneUri: String?) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }
    DisposableEffect(ringtoneUri, lifecycleOwner) {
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
            if (player != null) return@TextButton stop()
            player = startPreview(context, ringtoneUri) { stop() }
        },
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        Text(
            stringResource(if (player != null) R.string.edit_ringtone_stop else R.string.edit_ringtone_preview),
            fontSize = 13.sp,
        )
    }
}

private fun startPreview(context: Context, ringtoneUri: String?, onDone: () -> Unit): MediaPlayer? {
    val uri = ringtoneUri?.let(Uri::parse)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    val mp = MediaPlayer()
    return runCatching {
        mp.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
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
    }.getOrElse {
        runCatching { mp.release() }
        Toast.makeText(context, context.getString(R.string.ringtone_unplayable), Toast.LENGTH_SHORT).show()
        null
    }
}
