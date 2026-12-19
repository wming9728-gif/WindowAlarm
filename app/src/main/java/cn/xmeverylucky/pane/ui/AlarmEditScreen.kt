package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.text.InputType
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.formatRemainingSummary
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.narrowWeekdayLabel
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import cn.xmeverylucky.pane.format.shortWeekday
import cn.xmeverylucky.pane.format.upcomingDateTag
import cn.xmeverylucky.pane.region.RegionConfig
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

private val EditTopBarHeight = 56.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditScreen(
    initial: Alarm,
    isNew: Boolean = initial.id == 0L,
    alarmZone: ZoneId,
    pinned: List<PinnedZone>,
    globalVibrate: Boolean = true,
    showRandomModeGuide: Boolean = false,
    showGentleStyleGuide: Boolean = false,
    onDismissRandomModeGuide: () -> Unit = {},
    onDismissGentleStyleGuide: () -> Unit = {},
    onImportRingtone: (suspend (Uri) -> Result<Uri>)? = null,
    onProtectDraftRingtone: (String?) -> Unit = {},
    onReleaseDraftRingtones: (Collection<String>) -> Unit = {},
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
    var draft by rememberSaveable(initial.id, isNew, stateSaver = alarmDraftSaver(normalizedInitial)) {
        mutableStateOf(normalizedInitial)
    }
    var importedDraftUris by rememberSaveable(initial.id, isNew) { mutableStateOf<List<String>>(emptyList()) }
    var timeDialog by remember { mutableStateOf<TimeField?>(null) }
    var dateDialog by remember { mutableStateOf<DateField?>(null) }
    var zoneDialog by remember { mutableStateOf(false) }

    var nameExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var modeExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var intervalExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var repeatExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var upcomingExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var moreExpanded by rememberSaveable(initial.id, isNew) { mutableStateOf(false) }
    var submitted by remember(initial.id, isNew) { mutableStateOf(false) }

    val context = LocalContext.current
    DisposableEffect(initial.id, isNew) {
        importedDraftUris.forEach(onProtectDraftRingtone)
        onDispose {
            val changingConfig = (context as? Activity)?.isChangingConfigurations == true
            if (!changingConfig && importedDraftUris.isNotEmpty()) {
                onReleaseDraftRingtones(importedDraftUris)
            }
        }
    }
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
            val result = if (onImportRingtone != null) {
                onImportRingtone(uri)
            } else {
                withContext(Dispatchers.IO) { RingtoneFiles.import(context, uri) }
            }
            importing = false
            result
                .onSuccess { imported ->
                    val importedStr = imported.toString()
                    importedDraftUris = (importedDraftUris + importedStr).distinct()
                    onProtectDraftRingtone(importedStr)
                    draft = draft.copy(ringtoneUri = importedStr)
                }
                .onFailure { Toast.makeText(context, it.message ?: importFailedMsg, Toast.LENGTH_LONG).show() }
        }
    }

    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val noRingtonePickerMsg = stringResource(R.string.edit_no_ringtone_picker)
    val noFilePickerMsg = stringResource(R.string.edit_no_file_picker)
    val invalidGridWindowMsg = stringResource(R.string.edit_invalid_grid_window_hint)
    val hasValidWindowPoints = remember(draft.mode, draft.windowStart, draft.windowEnd, draft.intervalMinutes) {
        NextTriggerCalculator.hasValidWindowPoints(draft)
    }
    val trySave = {
        if (!submitted) {
            if (hasValidWindowPoints) {
                submitted = true
                if (draft.mode == AlarmMode.RANDOM_IN_WINDOW && showRandomModeGuide) {
                    onDismissRandomModeGuide()
                }
                if (draft.reminderStyle == ReminderStyle.GENTLE && showGentleStyleGuide) {
                    onDismissGentleStyleGuide()
                }
                onSave(draft)
            } else {
                Toast.makeText(context, invalidGridWindowMsg, Toast.LENGTH_LONG).show()
            }
        }
    }

    val previewData = remember(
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
        val probe = probeForPreview(draft, alarmZone, now)
        val times = NextTriggerCalculator.upcoming(probe, now, alarmZone, 5)
        val ownZone = NextTriggerCalculator.zoneOf(draft, alarmZone)
        val fixedZone = draft.zoneId?.let { ZoneId.of(it) }?.takeIf { it.rules != alarmZone.rules }
        val today = now.atZone(alarmZone).toLocalDate()
        val labels = times.mapIndexed { i, t ->
            val local = t.atZone(alarmZone)
            val ownDate = t.atZone(ownZone).toLocalDate()
            val sameDayAsPrevious = i > 0 && times[i - 1].atZone(alarmZone).toLocalDate() == local.toLocalDate()
            val tag = upcomingDateTag(draft, ownDate)
            val day = if (sameDayAsPrevious) "" else formatRelativeDay(local.toLocalDate(), today) + tag + " "
            val alt = fixedZone?.let { " (${placeName(it)} ${t.atZone(it).toLocalTime().hm()})" } ?: ""
            "$day${local.toLocalTime().hm()}$alt"
        }
        PreviewSnapshot(now = now, first = times.firstOrNull(), labels = labels)
    }

    Box(Modifier.fillMaxSize().glassBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
            EditTopBar(
                    title = stringResource(if (isNew) R.string.edit_title_new else R.string.edit_title_edit),
                    onCancel = onCancel,
                    onSave = trySave,
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.ime.only(WindowInsetsSides.Bottom))
                        .fadeTopEdge(enabled = scrollState.canScrollBackward)
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp),
                ) {
                    GlassLightCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(20.dp),
                        fill = Glass.LayoutRowFill,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        FormSummaryRow(
                            label = stringResource(R.string.edit_name_label),
                            value = draft.label.ifBlank { stringResource(R.string.edit_name_empty_value) },
                            valueMuted = draft.label.isBlank(),
                            expanded = nameExpanded,
                            onClick = { nameExpanded = !nameExpanded },
                        )
                        AnimatedVisibility(visible = nameExpanded) {
                            NameInlineEditor(
                                value = draft.label,
                                onValueChange = { draft = draft.copy(label = it) },
                            )
                        }
                        ThinFormDivider()

                        FormSummaryRow(
                            label = stringResource(R.string.edit_mode_label),
                            value = modeShortLabel(draft.mode),
                            expanded = modeExpanded,
                            onClick = { modeExpanded = !modeExpanded },
                        )
                        AnimatedVisibility(visible = modeExpanded) {
                            Column(
                                modifier = Modifier.padding(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                ModeSelector(draft.mode) { mode ->
                                    val end = draft.windowEnd ?: draft.windowStart.plusMinutes(30)
                                    draft = draft.copy(
                                        mode = mode,
                                        windowEnd = if (mode == AlarmMode.FIXED) draft.windowEnd else end,
                                    )
                                }
                                AnimatedVisibility(visible = draft.mode == AlarmMode.RANDOM_IN_WINDOW && showRandomModeGuide) {
                                    InlineFeatureGuideCard(
                                        title = stringResource(R.string.feature_guide_random_title),
                                        description = stringResource(R.string.feature_guide_random_desc),
                                        onDismiss = onDismissRandomModeGuide,
                                    )
                                }
                            }
                        }
                        ThinFormDivider()

                        EditTimeSection(
                            draft = draft,
                            hasValidWindowPoints = hasValidWindowPoints,
                            onPickTime = { timeDialog = it },
                        )

                        if (draft.mode == AlarmMode.REPEAT_IN_WINDOW) {
                            ThinFormDivider()
                            FormSummaryRow(
                                label = stringResource(R.string.edit_interval_row_label),
                                value = stringResource(R.string.edit_interval_minutes_value_format, draft.intervalMinutes),
                                expanded = intervalExpanded,
                                onClick = { intervalExpanded = !intervalExpanded },
                            )
                            AnimatedVisibility(visible = intervalExpanded) {
                                IntervalInlineEditor(
                                    intervalMinutes = draft.intervalMinutes,
                                    onChange = { draft = draft.copy(intervalMinutes = it) },
                                )
                            }
                        }

                        ThinFormDivider()

                        FormSummaryRow(
                            label = stringResource(R.string.edit_repeat_label),
                            value = describeDays(draft),
                            expanded = repeatExpanded,
                            onClick = { repeatExpanded = !repeatExpanded },
                        )
                        AnimatedVisibility(visible = repeatExpanded) {
                            RepeatInlineEditor(
                                draft = draft,
                                onChange = { draft = it },
                                onPickDate = { dateDialog = it },
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    GlassLightCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(20.dp),
                        fill = Glass.LayoutRowFill,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) {
                        val nextRingSummary = when {
                            !hasValidWindowPoints -> stringResource(R.string.edit_upcoming_none)
                            previewData.first == null -> stringResource(R.string.edit_upcoming_none)
                            else -> {
                                val compact = formatCompactNextAlarm(previewData.first, previewData.now, alarmZone)
                                val withEstimate = if (isNew && draft.mode == AlarmMode.RANDOM_IN_WINDOW) {
                                    stringResource(R.string.edit_next_ring_estimated_format, compact)
                                } else {
                                    compact
                                }
                                if (draft.enabled) {
                                    withEstimate
                                } else {
                                    stringResource(R.string.edit_next_ring_after_enable_format, withEstimate)
                                }
                            }
                        }
                        val nextRingError = !hasValidWindowPoints || previewData.first == null

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(enabled = previewData.labels.isNotEmpty()) {
                                    upcomingExpanded = !upcomingExpanded
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.edit_next_ring_row_label),
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                color = Glass.Ink,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = nextRingSummary,
                                modifier = Modifier.weight(1f),
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = if (nextRingError) Glass.Danger else Glass.InkSoft,
                                textAlign = TextAlign.End,
                            )
                        }
                        AnimatedVisibility(visible = upcomingExpanded && previewData.labels.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.edit_upcoming_title_format, placeName(alarmZone)),
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = Glass.InkSoft,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    previewData.labels.forEach { label ->
                                        Text(
                                            text = label,
                                            modifier = Modifier
                                                .clip(PillShape)
                                                .background(Glass.Chip)
                                                .border(0.5.dp, Glass.Rim, PillShape)
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            color = Glass.Ink,
                                        )
                                    }
                                }
                            }
                        }

                        ThinFormDivider()

                        val moreA11y = stringResource(
                            if (moreExpanded) R.string.edit_more_settings_collapse_a11y else R.string.edit_more_settings_expand_a11y,
                        )
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (moreExpanded) 90f else 0f,
                            animationSpec = tween(durationMillis = 160),
                            label = "moreChevron",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(onClickLabel = moreA11y) { moreExpanded = !moreExpanded }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.edit_more_settings_label),
                                modifier = Modifier.weight(1f),
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                color = Glass.Ink,
                            )
                            Icon(
                                imageVector = GlassIcons.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation),
                                tint = Glass.InkSoft,
                            )
                        }

                        AnimatedVisibility(visible = moreExpanded) {
                            MoreSettingsContent(
                                draft = draft,
                                isNew = isNew,
                                alarmZone = alarmZone,
                                importing = importing,
                                globalVibrate = globalVibrate,
                                showGentleStyleGuide = showGentleStyleGuide,
                                onDismissGentleStyleGuide = onDismissGentleStyleGuide,
                                onChange = { draft = it },
                                onPickZone = { zoneDialog = true },
                                onPickSystem = {
                                    val existingUri = draft.ringtoneUri?.let(Uri::parse)?.takeIf { it.scheme == "content" }
                                    val ringtoneType = if (draft.reminderStyle == ReminderStyle.GENTLE) {
                                        RingtoneManager.TYPE_NOTIFICATION
                                    } else {
                                        RingtoneManager.TYPE_ALARM
                                    }
                                    runCatching {
                                        ringtonePicker.launch(
                                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, ringtoneType)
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
                                onDelete = { onDelete(initial) },
                            )
                        }
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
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
        ) { DatePicker(state, showModeToggle = false) }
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

private data class PreviewSnapshot(
    val now: Instant,
    val first: Instant?,
    val labels: List<String>,
)

@Composable
private fun EditTopBar(
    title: String,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backA11y = stringResource(R.string.edit_back_a11y)
    val saveLabel = stringResource(R.string.common_save)
    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()
    val saveInteraction = remember { MutableInteractionSource() }
    val savePressed by saveInteraction.collectIsPressedAsState()

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = EditTopBarHeight)
            .padding(horizontal = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(72.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .alpha(if (backPressed) 0.6f else 1f)
                    .clickable(
                        interactionSource = backInteraction,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = backA11y,
                        onClick = onCancel,
                    )
                    .semantics { contentDescription = backA11y },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GlassIcons.ArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = Glass.HomeIconTint,
                )
            }
        }

        Text(
            text = title,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 76.dp),
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(72.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(PillShape)
                    .alpha(if (savePressed) 0.6f else 1f)
                    .clickable(
                        interactionSource = saveInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onSave,
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = saveLabel,
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                )
            }
        }
    }
}

@Composable
private fun ThinFormDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(Glass.Divider),
    )
}

@Composable
private fun FormSummaryRow(
    label: String,
    value: String,
    valueMuted: Boolean = false,
    expanded: Boolean = false,
    onClick: () -> Unit,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "rowChevron",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            color = Glass.Ink,
        )
        Spacer(Modifier.width(12.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = if (valueMuted) Glass.InkMuted else Glass.InkSoft,
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = GlassIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation),
                tint = Glass.InkSoft,
            )
        }
    }
}

@Composable
private fun NameInlineEditor(value: String, onValueChange: (String) -> Unit) {
    val nameA11y = stringResource(R.string.edit_name_a11y)
    val shape = RoundedRectangle(12.dp)
    Box(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(shape)
                .background(Glass.InputFill)
                .border(0.75.dp, Glass.Rim, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            PaneSingleLineInput(
                value = value,
                onValueChange = onValueChange,
                placeholder = stringResource(R.string.edit_name_placeholder),
                contentDescription = nameA11y,
                textColor = Glass.Ink,
                placeholderColor = Glass.InkSoft.copy(alpha = 0.65f),
                cursorColor = Glass.Accent,
                fontSize = 16.sp,
                placeholderFontSize = 15.sp,
            )
        }
    }
}

@Composable
private fun modeShortLabel(mode: AlarmMode): String = when (mode) {
    AlarmMode.FIXED -> stringResource(R.string.edit_mode_fixed_short)
    AlarmMode.REPEAT_IN_WINDOW -> stringResource(R.string.edit_mode_repeat_short)
    AlarmMode.RANDOM_IN_WINDOW -> stringResource(R.string.edit_mode_random_short)
}

@Composable
private fun ModeSelector(selected: AlarmMode, onSelect: (AlarmMode) -> Unit) {
    GlassSegmentedSelector(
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
private fun EditTimeSection(
    draft: Alarm,
    hasValidWindowPoints: Boolean,
    onPickTime: (TimeField) -> Unit,
) {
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
                color = Glass.InkSoft,
            )
        }
        if (!hasValidWindowPoints) {
            Text(
                text = stringResource(R.string.edit_invalid_grid_window_hint),
                modifier = Modifier.padding(top = 6.dp),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Glass.Danger,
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
            color = Glass.InkSoft,
        )
        BasicText(
            text = time.hm(),
            style = clockStyle(30.sp, FontWeight.SemiBold).copy(
                lineHeight = 36.sp,
                color = Glass.Ink,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = 30.sp),
        )
    }
}

@Composable
private fun IntervalInlineEditor(
    intervalMinutes: Int,
    onChange: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassSlider(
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
                        .background(if (selected) Glass.Accent.copy(alpha = 0.16f) else Glass.Ink.copy(alpha = 0.06f))
                        .clickable { onChange(mins) },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepeatInlineEditor(
    draft: Alarm,
    onChange: (Alarm) -> Unit,
    onPickDate: (DateField) -> Unit,
) {
    val supportedYears = RegionConfig.workdayCalendar.supportedYears
    val effectiveScheduleMode = if (RegionConfig.supportsHolidaySchedule) draft.scheduleMode else ScheduleMode.WEEKDAYS

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
            ScheduleMode.CN_WORKDAY -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.edit_cn_workday_desc_format, supportedYears.first, supportedYears.last),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Glass.InkSoft,
                )
                val todayYear = LocalDate.now().year
                val calendar = RegionConfig.workdayCalendar
                if (!calendar.isSupportedYear(todayYear) || !calendar.isSupportedYear(todayYear + 1)) {
                    calendar.maxSupportedYear?.let { maxYear ->
                        Text(
                            stringResource(R.string.holiday_calendar_outdated_format, maxYear),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = Glass.WarningInk,
                        )
                    }
                }
            }
            ScheduleMode.CN_HOLIDAY -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.edit_cn_holiday_desc_format, supportedYears.first, supportedYears.last),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = Glass.InkSoft,
                )
                val todayYear = LocalDate.now().year
                val calendar = RegionConfig.workdayCalendar
                if (!calendar.isSupportedYear(todayYear) || !calendar.isSupportedYear(todayYear + 1)) {
                    calendar.maxSupportedYear?.let { maxYear ->
                        Text(
                            stringResource(R.string.holiday_calendar_outdated_format, maxYear),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = Glass.WarningInk,
                        )
                    }
                }
            }
        }

        if (draft.isRepeating) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.edit_skip_dates_label), fontSize = 13.sp, lineHeight = 18.sp, color = Glass.InkSoft)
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
                Text(stringResource(R.string.edit_include_dates_label), fontSize = 13.sp, lineHeight = 18.sp, color = Glass.InkSoft)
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
                Text(stringResource(R.string.edit_one_shot_label), fontSize = 13.sp, lineHeight = 18.sp, color = Glass.InkSoft)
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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 13.sp,
                    color = Glass.Ink,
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
    val shape = RoundedRectangle(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) Glass.Accent else Glass.FillSoft)
            .then(if (selected) Modifier else Modifier.border(0.75.dp, Glass.Rim, shape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = day.shortWeekday() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.narrowWeekdayLabel(),
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Glass.OnAccent else Glass.Ink,
        )
    }
}

@Composable
private fun DateChip(date: LocalDate, onRemove: () -> Unit) {
    val removeLabel = stringResource(R.string.common_remove)
    Row(
        Modifier
            .heightIn(min = 36.dp)
            .clip(PillShape)
            .background(Glass.Chip)
            .clickable(onClickLabel = removeLabel, onClick = onRemove)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("$date", fontSize = 13.sp, color = Glass.Ink)
        Icon(GlassIcons.Close, contentDescription = null, Modifier.size(14.dp), tint = Glass.InkSoft)
    }
}

@Composable
private fun AddChip(onClick: () -> Unit) {
    val dash = Glass.Accent.copy(alpha = 0.5f)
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
        Text(stringResource(R.string.edit_add_chip), fontSize = 13.sp, color = Glass.Accent)
    }
}

@Composable
private fun MoreSettingsContent(
    draft: Alarm,
    isNew: Boolean,
    alarmZone: ZoneId,
    importing: Boolean,
    globalVibrate: Boolean,
    showGentleStyleGuide: Boolean,
    onDismissGentleStyleGuide: () -> Unit,
    onChange: (Alarm) -> Unit,
    onPickZone: () -> Unit,
    onPickSystem: () -> Unit,
    onPickMusic: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ThinFormDivider()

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
                color = Glass.Ink,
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

        ThinFormDivider()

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
                Text(stringResource(R.string.edit_vibrate_label), Modifier.weight(1f), fontSize = 15.sp, color = Glass.Ink)
                GlassSwitch(checked = draft.vibrate, onCheckedChange = null, interactionSource = vibrateInteraction)
            }
            if (!globalVibrate) {
                Text(
                    stringResource(R.string.edit_global_vibrate_off_hint),
                    Modifier.padding(bottom = 4.dp),
                    fontSize = 12.sp,
                    color = Glass.WarningInk,
                )
            }
        }

        ThinFormDivider()

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(if (draft.reminderStyle == ReminderStyle.GENTLE) R.string.edit_snooze_gentle_label else R.string.edit_snooze_label),
                    fontSize = 15.sp,
                    color = Glass.Ink,
                )
                Text(
                    stringResource(R.string.edit_snooze_minutes_format, draft.snoozeMinutes),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.InkSoft,
                )
            }
            GlassSlider(
                value = draft.snoozeMinutes.toFloat(),
                onValueChange = { onChange(draft.copy(snoozeMinutes = it.roundToInt())) },
                valueRange = 1f..30f,
                steps = 28,
            )
        }

        ThinFormDivider()

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_reminder_style_label), fontSize = 15.sp, color = Glass.Ink)
            GlassSegmentedSelector(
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
                color = Glass.InkSoft,
            )
            AnimatedVisibility(visible = draft.reminderStyle == ReminderStyle.GENTLE && showGentleStyleGuide) {
                InlineFeatureGuideCard(
                    title = stringResource(R.string.feature_guide_gentle_title),
                    description = stringResource(R.string.feature_guide_gentle_desc),
                    onDismiss = onDismissGentleStyleGuide,
                )
            }
        }

        ThinFormDivider()

        val waterLabel = stringResource(R.string.habit_template_water_label)
        val standLabel = stringResource(R.string.habit_template_stand_label)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.edit_habit_label), fontSize = 15.sp, color = Glass.Ink)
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
                    lineHeight = 18.sp,
                    color = Glass.InkSoft,
                )
            }
        }

        ThinFormDivider()

        val zone = NextTriggerCalculator.zoneOf(draft, alarmZone)
        Column(Modifier.clickable(onClick = onPickZone).padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.edit_zone_row_label), fontSize = 15.sp, color = Glass.Ink)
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
                color = Glass.InkSoft,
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
                    color = Glass.Danger,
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
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            Modifier.weight(1f, fill = false),
            fontSize = 14.sp,
            color = Glass.InkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(GlassIcons.ChevronRight, contentDescription = null, Modifier.size(18.dp), tint = Glass.InkSoft)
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
                        color = if (nextAt != null) Glass.Ink else Glass.Danger,
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoClipboardTimeInput(state: TimePickerState) {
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
                .background(Glass.InputFill)
                .border(0.8.dp, Glass.Rim, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            PaneSingleLineInput(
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
                textColor = Glass.Ink,
                placeholderColor = Glass.InkSoft.copy(alpha = 0.45f),
                cursorColor = Glass.Accent,
                fontSize = 32.sp,
                inputType = InputType.TYPE_CLASS_NUMBER,
                maxLength = 2,
                centerText = true,
            )
        }
        Text(
            text = ":",
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
        )
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(64.dp)
                .clip(boxShape)
                .background(Glass.InputFill)
                .border(0.8.dp, Glass.Rim, boxShape),
            contentAlignment = Alignment.Center,
        ) {
            PaneSingleLineInput(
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
                textColor = Glass.Ink,
                placeholderColor = Glass.InkSoft.copy(alpha = 0.45f),
                cursorColor = Glass.Accent,
                fontSize = 32.sp,
                inputType = InputType.TYPE_CLASS_NUMBER,
                maxLength = 2,
                centerText = true,
            )
        }
    }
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

@Composable
private fun RingtonePreviewButton(
    ringtoneUri: String?,
    reminderStyle: ReminderStyle,
) {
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
    LaunchedEffect(player, reminderStyle) {
        // 轻提醒试听与真实通知触发保持一致，2.5 秒后自动停止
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
            if (player != null) return@TextButton stop()
            player = startPreview(context, ringtoneUri, reminderStyle) { stop() }
        },
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        Text(
            stringResource(if (player != null) R.string.edit_ringtone_stop else R.string.edit_ringtone_preview),
            fontSize = 13.sp,
        )
    }
}

private fun startPreview(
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
    val usage = if (isGentle) AudioAttributes.USAGE_NOTIFICATION else AudioAttributes.USAGE_ALARM
    val mp = MediaPlayer()
    return runCatching {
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
    }.getOrElse {
        runCatching { mp.release() }
        Toast.makeText(context, context.getString(R.string.ringtone_unplayable), Toast.LENGTH_SHORT).show()
        null
    }
}
