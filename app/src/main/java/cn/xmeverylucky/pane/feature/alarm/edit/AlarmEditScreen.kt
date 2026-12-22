package cn.xmeverylucky.pane.feature.alarm.edit

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSubTopBar
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.describeDays
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.upcomingDateTag
import cn.xmeverylucky.pane.ui.TimeZonePickerDialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditRoute(
    onSaved: (Alarm) -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
    viewModel: AlarmEditViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val globalVibrate by viewModel.globalVibrate.collectAsStateWithLifecycle()
    val zoneState by viewModel.zoneState.collectAsStateWithLifecycle()

    if (uiState.missingTarget) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val draft = uiState.draft
    val isNew = uiState.isNew
    val alarmZone = viewModel.alarmZone
    val pinned = remember(zoneState) { viewModel.pinnedZones(zoneState) }
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()

    var timeDialog by remember { mutableStateOf<TimeField?>(null) }
    var dateDialog by remember { mutableStateOf<DateField?>(null) }
    var zoneDialog by remember { mutableStateOf(false) }

    var nameExpanded by rememberSaveable { mutableStateOf(false) }
    var modeExpanded by rememberSaveable { mutableStateOf(false) }
    var intervalExpanded by rememberSaveable { mutableStateOf(false) }
    var repeatExpanded by rememberSaveable { mutableStateOf(false) }
    var upcomingExpanded by rememberSaveable { mutableStateOf(false) }
    var moreExpanded by rememberSaveable { mutableStateOf(false) }

    val importFailedMsg = stringResource(R.string.edit_import_failed)
    val noRingtonePickerMsg = stringResource(R.string.edit_no_ringtone_picker)
    val noFilePickerMsg = stringResource(R.string.edit_no_file_picker)
    val invalidGridWindowMsg = stringResource(R.string.edit_invalid_grid_window_hint)

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            viewModel.updateDraft { it.copy(ringtoneUri = uri?.toString()) }
        }
    }

    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.importRingtone(uri) { errMsg ->
            showPaneSnackbar(snackbarHost, scope, errMsg ?: importFailedMsg)
        }
    }

    val hasValidWindowPoints = remember(draft.mode, draft.windowStart, draft.windowEnd, draft.intervalMinutes) {
        NextTriggerCalculator.hasValidWindowPoints(draft)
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

    val scheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
            PaneSubTopBar(
                title = stringResource(if (isNew) R.string.edit_title_new else R.string.edit_title_edit),
                onBack = onBack,
                trailing = {
                    TextButton(
                        onClick = {
                            val saved = viewModel.saveIfValid()
                            if (saved != null) {
                                onSaved(saved)
                            } else if (!hasValidWindowPoints) {
                                showPaneSnackbar(snackbarHost, scope, invalidGridWindowMsg)
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.common_save),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                        )
                    }
                },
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
                PaneTonalCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = scheme.paneCardFill,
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
                            onValueChange = { label -> viewModel.updateDraft { it.copy(label = label) } },
                        )
                    }
                    PaneDivider()

                    FormSummaryRow(
                        label = stringResource(R.string.edit_mode_label),
                        value = modeShortLabel(draft.mode),
                        expanded = modeExpanded,
                        onClick = { modeExpanded = !modeExpanded },
                    )
                    AnimatedVisibility(visible = modeExpanded) {
                        Box(Modifier.padding(bottom = 12.dp)) {
                            ModeSelector(draft.mode) { mode ->
                                viewModel.updateDraft { cur ->
                                    val end = cur.windowEnd ?: cur.windowStart.plusMinutes(30)
                                    cur.copy(
                                        mode = mode,
                                        windowEnd = if (mode == AlarmMode.FIXED) cur.windowEnd else end,
                                    )
                                }
                            }
                        }
                    }
                    PaneDivider()

                    EditTimeSection(
                        draft = draft,
                        hasValidWindowPoints = hasValidWindowPoints,
                        onPickTime = { timeDialog = it },
                    )

                    if (draft.mode == AlarmMode.REPEAT_IN_WINDOW) {
                        PaneDivider()
                        FormSummaryRow(
                            label = stringResource(R.string.edit_interval_row_label),
                            value = stringResource(R.string.edit_interval_minutes_value_format, draft.intervalMinutes),
                            expanded = intervalExpanded,
                            onClick = { intervalExpanded = !intervalExpanded },
                        )
                        AnimatedVisibility(visible = intervalExpanded) {
                            IntervalInlineEditor(
                                intervalMinutes = draft.intervalMinutes,
                                onChange = { mins -> viewModel.updateDraft { it.copy(intervalMinutes = mins) } },
                            )
                        }
                    }

                    PaneDivider()

                    FormSummaryRow(
                        label = stringResource(R.string.edit_repeat_label),
                        value = describeDays(draft),
                        expanded = repeatExpanded,
                        onClick = { repeatExpanded = !repeatExpanded },
                    )
                    AnimatedVisibility(visible = repeatExpanded) {
                        RepeatInlineEditor(
                            draft = draft,
                            onChange = { next -> viewModel.updateDraft { next } },
                            onPickDate = { dateDialog = it },
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                PaneTonalCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = scheme.paneCardFill,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                ) {
                    val nextRingSummary = when {
                        !hasValidWindowPoints || previewData.first == null -> stringResource(R.string.edit_upcoming_none)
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
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = nextRingSummary,
                            modifier = Modifier.weight(1f),
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = if (nextRingError) scheme.error else scheme.onSurfaceVariant,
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
                                color = scheme.onSurfaceVariant,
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
                                            .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                                            .border(0.5.dp, scheme.paneOutlineHairline, PillShape)
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        color = scheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    PaneDivider()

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
                            color = scheme.onSurface,
                        )
                        Icon(
                            painter = painterResource(PaneIcons.ChevronRight),
                            contentDescription = null,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(chevronRotation),
                            tint = scheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(visible = moreExpanded) {
                        AlarmMoreSettingsSection(
                            draft = draft,
                            isNew = isNew,
                            alarmZone = alarmZone,
                            importing = uiState.importingRingtone,
                            globalVibrate = globalVibrate,
                            onChange = { next -> viewModel.updateDraft { next } },
                            onPickZone = { zoneDialog = true },
                            onPickSystem = {
                                val existingUri = draft.ringtoneUri?.let(Uri::parse)?.takeIf { it.scheme == "content" }
                                val ringtoneType = if (draft.reminderStyle == ReminderStyle.GENTLE) {
                                    RingtoneManager.TYPE_NOTIFICATION
                                } else {
                                    RingtoneManager.TYPE_ALARM
                                }
                                try {
                                    ringtonePicker.launch(
                                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, ringtoneType)
                                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    showPaneSnackbar(snackbarHost, scope, noRingtonePickerMsg)
                                }
                            },
                            onPickMusic = {
                                try {
                                    musicPicker.launch(arrayOf("audio/*"))
                                } catch (_: ActivityNotFoundException) {
                                    showPaneSnackbar(snackbarHost, scope, noFilePickerMsg)
                                }
                            },
                            onDelete = {
                                viewModel.deleteAlarm()
                                onDeleted()
                            },
                        )
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }

    timeDialog?.let { field ->
        val current = if (field == TimeField.START) draft.windowStart else (draft.windowEnd ?: draft.windowStart)
        AlarmTimeDialog(
            initial = current,
            draft = draft,
            field = field,
            alarmZone = alarmZone,
            onDismiss = { timeDialog = null },
            onConfirm = { time ->
                viewModel.updateDraft { cur ->
                    if (field == TimeField.START) cur.copy(windowStart = time) else cur.copy(windowEnd = time)
                }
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
                        viewModel.updateDraft { cur ->
                            when (field) {
                                DateField.SKIP -> cur.copy(
                                    skipDates = cur.skipDates + date,
                                    includeDates = cur.includeDates - date,
                                )
                                DateField.INCLUDE -> cur.copy(
                                    includeDates = cur.includeDates + date,
                                    skipDates = cur.skipDates - date,
                                )
                                DateField.ONE_SHOT -> cur.copy(oneShotDate = date, oneShotDateExplicit = true)
                            }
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
            onSelect = { zoneId ->
                viewModel.updateDraft { it.copy(zoneId = zoneId) }
                zoneDialog = false
            },
        )
    }
}

private data class PreviewSnapshot(
    val now: Instant,
    val first: Instant?,
    val labels: List<String>,
)

@Composable
private fun FormSummaryRow(
    label: String,
    value: String,
    valueMuted: Boolean = false,
    expanded: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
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
            color = scheme.onSurface,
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
                color = if (valueMuted) scheme.onSurfaceVariant.copy(alpha = 0.68f) else scheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                painter = painterResource(PaneIcons.ChevronRight),
                contentDescription = null,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(chevronRotation),
                tint = scheme.onSurfaceVariant,
            )
        }
    }
}
