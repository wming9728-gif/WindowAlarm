package cn.xmeverylucky.pane.feature.alarm.list

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LiquidButton
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneCard
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HomeContentWidget
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ui.QuickNapWidgetCard
import cn.xmeverylucky.pane.ui.SleepDurationWidgetCard
import cn.xmeverylucky.pane.ui.TomorrowHolidayWidgetCard
import cn.xmeverylucky.pane.ui.TravelTimezoneWidgetCard
import cn.xmeverylucky.pane.ui.findActiveQuickNap
import cn.xmeverylucky.pane.ui.findNextFullScreenAlarm
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val HomeBottomBarHeight = 76.dp

@Composable
fun AlarmListScreen(
    alarms: List<Alarm>,
    alarmZone: ZoneId,
    zoneState: AppSettings.ZoneState,
    issues: List<PermissionIssue>,
    layoutConfig: HomeLayoutConfig,
    listState: LazyListState = rememberLazyListState(),
    onFixIssue: (PermissionIssue) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenReliabilityGuide: () -> Unit,
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
    onScheduleQuickNap: (Int) -> Unit,
    onCancelQuickNap: (Alarm) -> Unit,
    onSwitchBackHome: () -> Unit,
    systemZoneMismatch: AppSettings.SystemZoneMismatch?,
    onUseSystemZoneTemporarily: (String) -> Unit,
    onUpdateHomeToSystemZone: (String) -> Unit,
    onDismissSystemZoneMismatch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onQuickUpdate: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onSkipNext: (Alarm, LocalDate) -> Unit,
    onClearSkips: (Alarm) -> Unit,
    onCancelSnooze: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onRestore: (Alarm) -> Unit,
    onUndoExpired: () -> Unit,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHost = LocalPaneSnackbarHost.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(alarms) {
        now = Instant.now()
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = Instant.now()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                now = Instant.now()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, timeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                context.unregisterReceiver(timeReceiver)
            } catch (_: IllegalArgumentException) {
            }
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val waitMs = (60_000L - System.currentTimeMillis() % 60_000L + 50L).coerceIn(500L, 60_050L)
            delay(waitMs)
            now = Instant.now()
        }
    }

    var expandedAlarmId by rememberSaveable { mutableStateOf<Long?>(null) }
    var quickTimeAlarm by remember { mutableStateOf<Alarm?>(null) }
    var deletedUndo by remember { mutableStateOf<Pair<Int, Alarm>?>(null) }
    var undoSeq by remember { mutableIntStateOf(0) }
    LaunchedEffect(deletedUndo?.first) {
        val current = deletedUndo ?: return@LaunchedEffect
        delay(5_000)
        if (deletedUndo?.first == current.first) {
            deletedUndo = null
            onUndoExpired()
        }
    }

    val sortedAlarms = remember(alarms) {
        alarms
            .filterNot { it.autoDeleteAfterDismiss && !it.enabled }
            .sortedBy { it.windowStart }
    }
    val upcoming = remember(alarms, now, alarmZone) {
        alarms.filter { it.enabled }
            .mapNotNull { alarm -> NextTriggerCalculator.nextIncludingSnooze(alarm, now, alarmZone)?.let { alarm to it } }
            .minByOrNull { it.second }
    }
    val activeQuickNap = remember(alarms, now, alarmZone) {
        findActiveQuickNap(alarms, now, alarmZone)
    }
    val nextFullScreenAlarm = remember(alarms, now, alarmZone) {
        findNextFullScreenAlarm(alarms, now, alarmZone)
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactWidth = screenWidthDp < 360
    val topBarInset = if (isCompactWidth) 12.dp else 16.dp
    val listHorizontalPadding = if (isCompactWidth) 12.dp else 16.dp
    val cardInnerPadding = if (isCompactWidth) 16.dp else 18.dp
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeTopHorizontal = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val invalidGridHint = stringResource(R.string.edit_invalid_grid_window_hint)
    val quickNapToastFormat = stringResource(R.string.widget_quick_nap_scheduled_toast_format)
    val scheme = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(safeTopHorizontal),
        ) {
            HomeTopHeroHeader(
                showNextAlarm = layoutConfig.showNextAlarm,
                upcoming = upcoming,
                now = now,
                appZone = alarmZone,
                horizontalInset = topBarInset,
                onOpenLayoutEditor = onOpenLayoutEditor,
                onOpenSettings = onOpenSettings,
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .fadeTopEdge(enabled = listState.canScrollBackward),
                contentPadding = PaddingValues(
                    start = listHorizontalPadding,
                    top = 6.dp,
                    end = listHorizontalPadding,
                    bottom = HomeBottomBarHeight + navBottom + if (deletedUndo != null) 148.dp else 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (systemZoneMismatch != null) {
                    item(key = "system-zone-mismatch-banner") {
                        SystemZoneMismatchBanner(
                            mismatch = systemZoneMismatch,
                            horizontalPadding = cardInnerPadding,
                            onUseTemporarily = { onUseSystemZoneTemporarily(systemZoneMismatch.systemZone.id) },
                            onUpdateHome = { onUpdateHomeToSystemZone(systemZoneMismatch.systemZone.id) },
                            onKeepCurrent = { onDismissSystemZoneMismatch(systemZoneMismatch.systemZone.id) },
                        )
                    }
                }
                layoutConfig.visibleContentWidgets().forEach { widget ->
                    when (widget) {
                        HomeContentWidget.RELIABILITY -> {
                            item(key = "widget-reliability") {
                                HomeReliabilityCard(
                                    issues = issues,
                                    horizontalPadding = cardInnerPadding,
                                    onFixNotification = { onFixIssue(PermissionIssue.NOTIFICATIONS) },
                                    onOpenGuide = onOpenReliabilityGuide,
                                )
                            }
                        }
                        HomeContentWidget.QUICK_NAP -> {
                            item(key = "widget-quick-nap") {
                                QuickNapWidgetCard(
                                    activeNap = activeQuickNap,
                                    now = now,
                                    appZone = alarmZone,
                                    horizontalPadding = cardInnerPadding,
                                    onScheduleNap = { minutes ->
                                        onScheduleQuickNap(minutes)
                                        showPaneSnackbar(
                                            snackbarHost,
                                            scope,
                                            String.format(quickNapToastFormat, minutes),
                                        )
                                    },
                                    onCancelNap = onCancelQuickNap,
                                )
                            }
                        }
                        HomeContentWidget.SLEEP_DURATION -> {
                            item(key = "widget-sleep-duration") {
                                SleepDurationWidgetCard(
                                    nextFullAlarm = nextFullScreenAlarm,
                                    now = now,
                                    appZone = alarmZone,
                                    horizontalPadding = cardInnerPadding,
                                )
                            }
                        }
                        HomeContentWidget.TOMORROW_HOLIDAY -> {
                            if (RegionConfig.supportsHolidaySchedule) {
                                item(key = "widget-tomorrow-holiday") {
                                    TomorrowHolidayWidgetCard(
                                        alarms = alarms,
                                        now = now,
                                        appZone = alarmZone,
                                        horizontalPadding = cardInnerPadding,
                                    )
                                }
                            }
                        }
                        HomeContentWidget.TRAVEL_TIMEZONE -> {
                            if (zoneState.isAway) {
                                item(key = "widget-travel-timezone") {
                                    TravelTimezoneWidgetCard(
                                        zoneState = zoneState,
                                        alarmZone = alarmZone,
                                        now = now,
                                        horizontalPadding = cardInnerPadding,
                                        onSwitchBackHome = onSwitchBackHome,
                                    )
                                }
                            }
                        }
                        HomeContentWidget.ALARM_LIST -> {
                            if (sortedAlarms.isEmpty()) {
                                item(key = "empty-quick-start") {
                                    EmptyQuickStartSection(
                                        onQuickCreateWakeUp = onQuickCreateWakeUp,
                                        onQuickCreateWater = onQuickCreateWater,
                                    )
                                }
                            } else {
                                items(sortedAlarms, key = { it.id }) { alarm ->
                                    val isExpanded = expandedAlarmId == alarm.id
                                    AlarmCard(
                                        alarm = alarm,
                                        now = now,
                                        appZone = alarmZone,
                                        expanded = isExpanded,
                                        horizontalPadding = cardInnerPadding,
                                        onToggleExpand = {
                                            expandedAlarmId = if (isExpanded) null else alarm.id
                                        },
                                        onPickQuickTime = { quickTimeAlarm = alarm },
                                        onEdit = { onEdit(alarm) },
                                        onQuickUpdate = onQuickUpdate,
                                        onToggle = { onToggle(alarm, it) },
                                        onSkipNext = { date -> onSkipNext(alarm, date) },
                                        onClearSkips = { onClearSkips(alarm) },
                                        onCancelSnooze = { onCancelSnooze(alarm) },
                                        onDelete = {
                                            if (expandedAlarmId == alarm.id) expandedAlarmId = null
                                            undoSeq += 1
                                            deletedUndo = undoSeq to alarm
                                            onDelete(alarm)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val dockReserveBottom = (if (isCompactWidth) 60.dp else 64.dp) + 24.dp
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = listHorizontalPadding)
                .padding(bottom = dockReserveBottom),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeFloatingAddButton(onClick = onAdd)

            deletedUndo?.let { (_, deleted) ->
                PaneCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = scheme.paneCardFill,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val title = deleted.label.ifBlank { deleted.windowStart.hm() }
                        Text(
                            stringResource(R.string.list_deleted_undo_format, title),
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LiquidButton(
                            onClick = {
                                deletedUndo = null
                                onRestore(deleted)
                            },
                            modifier = Modifier.height(34.dp),
                            tint = scheme.primary,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Text(stringResource(R.string.list_undo), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }

    quickTimeAlarm?.let { target ->
        QuickTimeEditDialog(
            alarm = target,
            onDismiss = { quickTimeAlarm = null },
            onConfirm = { updated ->
                if (NextTriggerCalculator.hasValidWindowPoints(updated)) {
                    onQuickUpdate(updated)
                    quickTimeAlarm = null
                } else {
                    showPaneSnackbar(snackbarHost, scope, invalidGridHint)
                }
            },
        )
    }
}
