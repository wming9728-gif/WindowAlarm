package cn.xmeverylucky.pane.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HomeContentWidget
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.format.describeDays
import cn.xmeverylucky.pane.format.describeMainTime
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.format.formatRemaining
import cn.xmeverylucky.pane.format.formatShortMonthDay
import cn.xmeverylucky.pane.format.formatShortSkipDate
import cn.xmeverylucky.pane.format.formatSkipButtonLabel
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.narrowWeekdayLabel
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortWeekday
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.roundToInt

private val HomeBottomBarHeight = 76.dp

@Composable
fun AlarmListScreen(
    alarms: List<Alarm>,
    alarmZone: ZoneId,
    zoneState: AppSettings.ZoneState = AppSettings.ZoneState(home = alarmZone.id, current = alarmZone.id, recents = emptyList()),
    issues: List<PermissionIssue>,
    layoutConfig: HomeLayoutConfig,
    listState: LazyListState = rememberLazyListState(),
    onFixIssue: (PermissionIssue) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenReliabilityGuide: () -> Unit,
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
    onScheduleQuickNap: (Int) -> Unit = {},
    onCancelQuickNap: (Alarm) -> Unit = {},
    onSwitchBackHome: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenWorldClock: () -> Unit,
    showLockScreenTestBanner: Boolean = false,
    onDismissLockScreenTestBanner: () -> Unit = {},
    onOpenLockScreenTest: () -> Unit,
    onAdd: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenTimer: () -> Unit,
    onEdit: (Alarm) -> Unit,
    onQuickUpdate: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onSkipNext: (Alarm, LocalDate) -> Unit,
    onClearSkips: (Alarm) -> Unit,
    onCancelSnooze: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onRestore: (Alarm) -> Unit,
    onUndoExpired: () -> Unit,
    showBottomNav: Boolean = true,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
        runCatching {
            ContextCompat.registerReceiver(context, timeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(timeReceiver) }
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

    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(pageLayer)) {
            Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(ListGlows))
            CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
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
                        if (showLockScreenTestBanner) {
                            item(key = "lock-test-tip-banner") {
                                HomeLockScreenTestBanner(
                                    horizontalPadding = cardInnerPadding,
                                    onStartTest = onOpenLockScreenTest,
                                    onDismiss = onDismissLockScreenTestBanner,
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
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.widget_quick_nap_scheduled_toast_format, minutes),
                                                    Toast.LENGTH_SHORT,
                                                ).show()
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
            }
        }

        // 底部层级：上层为独立悬浮新建闹钟按钮与撤销条，底层为平行铺开的 4 项透明液态玻璃导航栏
        val dockReserveBottom = if (showBottomNav) 12.dp else (if (isCompactWidth) 58.dp else 62.dp) + 24.dp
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
            HomeFloatingAddButton(
                backdrop = pageLayer,
                onClick = onAdd,
            )

            deletedUndo?.let { (_, deleted) ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = Glass.Fill,
                    backdrop = pageLayer,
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
                            color = Glass.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        LiquidButton(
                            onClick = {
                                deletedUndo = null
                                onRestore(deleted)
                            },
                            modifier = Modifier.height(34.dp),
                            backdrop = pageLayer,
                            tint = Glass.Accent,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                        ) {
                            Text(stringResource(R.string.list_undo), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (showBottomNav) {
                PaneLiquidGlassNavBar(
                    selectedIndex = 0,
                    pageBackdrop = pageLayer,
                    isCompact = isCompactWidth,
                    onSelectTab = { index ->
                        when (index) {
                            1 -> onOpenWorldClock()
                            2 -> onOpenHabits()
                            3 -> onOpenTimer()
                        }
                    },
                )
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
                    Toast.makeText(
                        context,
                        context.getString(R.string.edit_invalid_grid_window_hint),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )
    }
}

@Composable
private fun HomeTopHeroHeader(
    showNextAlarm: Boolean,
    upcoming: Pair<Alarm, Instant>?,
    now: Instant,
    appZone: ZoneId,
    horizontalInset: Dp,
    onOpenLayoutEditor: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val layoutA11y = stringResource(R.string.list_nav_layout)
    val settingsA11y = stringResource(R.string.settings_title)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
            .padding(top = 8.dp, bottom = if (showNextAlarm) 10.dp else 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.list_nav_alarms),
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Glass.Ink,
            )
            HomeIconAction(
                icon = GlassIcons.LayoutGrid,
                contentDescription = layoutA11y,
                onClick = onOpenLayoutEditor,
            )
            HomeIconAction(
                icon = GlassIcons.Settings,
                contentDescription = settingsA11y,
                onClick = onOpenSettings,
            )
        }

        if (showNextAlarm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(top = 2.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (upcoming == null) {
                    Text(
                        text = stringResource(R.string.list_next_alarm_none_short),
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Glass.InkSoft,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    val (alarm, at) = upcoming
                    val snoozing = alarm.snoozeAt != null && at.toEpochMilli() == alarm.snoozeAt
                    val remaining = formatRemaining(now, at)
                    val heroTitle = if (remaining.contains("响铃") || remaining.contains("Ringing", ignoreCase = true)) {
                        remaining
                    } else {
                        stringResource(R.string.list_hero_rings_in_format, remaining)
                    }
                    val snoozePrefix = if (snoozing) stringResource(R.string.list_snoozing_prefix) else ""
                    val compactTime = formatCompactNextAlarm(at, now, appZone)
                    val subParts = listOfNotNull(
                        (snoozePrefix + compactTime).ifBlank { null },
                        alarm.label.ifBlank { null },
                    ).joinToString(" · ")

                    Text(
                        text = heroTitle,
                        fontSize = 26.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Glass.Ink,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subParts,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (snoozing) Glass.Accent else Glass.InkSoft,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = Glass.HomeIconTint,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (pressed) 0.62f else 1f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            tint = iconTint,
        )
    }
}

/**
 * Material 3 Expressive 标志性大圆角方圆 FAB（primaryContainer 主题容器 + onPrimaryContainer 图标）。
 */
@Composable
private fun HomeFloatingAddButton(
    backdrop: Backdrop,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = LocalGlassPalette.current
    val newAlarmA11y = stringResource(R.string.list_nav_new_alarm)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "fabScale",
    )
    val fabShape = RoundedRectangle(18.dp)

    Box(
        modifier = Modifier
            .size(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (palette.isDark) 6.dp else 8.dp,
                shape = fabShape,
                ambientColor = palette.shadow,
                spotColor = palette.shadow,
            )
            .clip(fabShape)
            .background(scheme.primaryContainer, fabShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = newAlarmA11y,
                onClick = onClick,
            )
            .semantics { contentDescription = newAlarmA11y },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GlassIcons.Plus,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = scheme.onPrimaryContainer,
        )
    }
}

/**
 * 平行铺开的 4 项透明液态玻璃导航栏，带可左右拖动且实时折射图标文字的悬浮水珠玻璃。
 */
@Composable
private fun HomeLiquidGlassNavBar(
    pageBackdrop: Backdrop,
    isCompact: Boolean,
    onOpenWorldClock: () -> Unit,
    onOpenHabits: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dockHeight = if (isCompact) 58.dp else 62.dp
    val dockPadding = 4.dp
    val dockPaddingPx = with(density) { dockPadding.toPx() }
    val tabCount = 4

    val tabs = listOf(
        Triple(GlassIcons.Clock, stringResource(R.string.list_nav_alarms), 0),
        Triple(GlassIcons.WorldClock, stringResource(R.string.list_nav_world_clock_short), 1),
        Triple(GlassIcons.Droplet, stringResource(R.string.list_nav_habits_short), 2),
        Triple(GlassIcons.Hourglass, stringResource(R.string.list_nav_timer_short), 3),
    )

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var isAnimatingTab by remember { mutableStateOf(false) }
    val indicatorPos = remember { Animatable(0f) }
    val activeSlot = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
    val lensActive = isDragging || isAnimatingTab

    // 静止时贴合胶囊；拖动/滑动时膨胀溢出底栏并开启强光学色散水珠透镜
    val dropletProgress by animateFloatAsState(
        targetValue = if (lensActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "dropletProgress",
    )
    val dropletScaleX = 1f + 0.16f * dropletProgress
    val dropletScaleY = 1f + 0.24f * dropletProgress

    fun activateTab(index: Int) {
        scope.launch {
            isAnimatingTab = true
            indicatorPos.animateTo(
                targetValue = index.toFloat(),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            when (index) {
                0 -> Unit
                1 -> {
                    onOpenWorldClock()
                    indicatorPos.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 360f))
                }
                2 -> {
                    onOpenHabits()
                    indicatorPos.snapTo(0f)
                }
                3 -> {
                    onOpenTimer()
                    indicatorPos.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 360f))
                }
            }
            isAnimatingTab = false
        }
    }

    // 极高透中性纯白玻璃底栏（背后滚动卡片清晰可见，绝不偏蓝）
    val dockFill = if (palette.isDark) {
        Color(0xFF181D26).copy(alpha = 0.36f)
    } else {
        Color.White.copy(alpha = 0.36f)
    }
    val dockBorder = if (palette.isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }
    // 静止时柔和微亮胶囊，滑动时褪成几乎全透明的清澈光学水珠
    val restingPillFill = if (palette.isDark) {
        Color.White.copy(alpha = 0.12f * (1f - dropletProgress))
    } else {
        Color(0xFF18181B).copy(alpha = 0.065f * (1f - dropletProgress))
    }
    val dropletHighlightBorder = if (palette.isDark) {
        Color.White.copy(alpha = 0.22f + 0.26f * dropletProgress)
    } else {
        Color.White.copy(alpha = 0.45f + 0.50f * dropletProgress)
    }

    // 内层 backdrop 采样「透明玻璃底座 + 4 个导航图标与文字」，供上方水珠实时折射放大
    val dockLayer = rememberLayerBackdrop()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(dockHeight)
            .onSizeChanged { size ->
                val inner = (size.width - dockPaddingPx * 2f).coerceAtLeast(1f)
                trackWidthPx = inner
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        if (trackWidthPx > 0f) {
                            val slotWidth = trackWidthPx / tabCount
                            val target = ((offset.x - dockPaddingPx) / slotWidth - 0.5f)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { indicatorPos.snapTo(target) }
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (trackWidthPx > 0f) {
                            val slotWidth = trackWidthPx / tabCount
                            val next = (indicatorPos.value + dragAmount / slotWidth)
                                .coerceIn(0f, (tabCount - 1).toFloat())
                            scope.launch { indicatorPos.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        isDragging = false
                        val snapped = indicatorPos.value.roundToInt().coerceIn(0, tabCount - 1)
                        activateTab(snapped)
                    },
                    onDragCancel = {
                        isDragging = false
                        scope.launch {
                            indicatorPos.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 360f))
                        }
                    },
                )
            },
    ) {
        // 第 1 层：极通透纯白玻璃底座 + 4 个平行铺开的导航项（进入 dockLayer 供水珠实时折射）
        Row(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(dockLayer)
                .drawBackdrop(
                    backdrop = pageBackdrop,
                    shape = { PillShape },
                    effects = {
                        blur(2.dp.toPx())
                        lens(10.dp.toPx(), 20.dp.toPx(), depthEffect = false, chromaticAberration = false)
                    },
                    highlight = { Highlight(width = 1.dp, alpha = if (palette.isDark) 0.26f else 0.95f) },
                    shadow = { Shadow(radius = 12.dp, color = palette.shadow) },
                    onDrawSurface = {
                        drawRect(dockFill)
                    },
                )
                .border(0.75.dp, dockBorder, PillShape)
                .padding(dockPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { (icon, label, index) ->
                val isSelected = activeSlot == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(PillShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClickLabel = label,
                            onClick = { activateTab(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp),
                            tint = if (isSelected) Glass.Ink else Glass.InkSoft,
                        )
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) Glass.Ink else Glass.InkSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 第 2 层：清澈液态水珠悬浮玻璃（拖动时膨胀溢出、无白雾、强凸镜色散折射下方图标文字）
        if (trackWidthPx > 0f) {
            val slotWidthPx = trackWidthPx / tabCount
            val slotWidthDp = with(density) { slotWidthPx.toDp() }
            val dropletHeight = dockHeight - dockPadding * 2
            Box(
                modifier = Modifier
                    .padding(dockPadding)
                    .offset {
                        IntOffset(x = (indicatorPos.value * slotWidthPx).roundToInt(), y = 0)
                    }
                    .size(width = slotWidthDp, height = dropletHeight)
                    .graphicsLayer {
                        scaleX = dropletScaleX
                        scaleY = dropletScaleY
                    }
                    .then(
                        if (dropletProgress > 0.02f) {
                            Modifier.drawBackdrop(
                                backdrop = dockLayer,
                                shape = { PillShape },
                                effects = {
                                    lens(
                                        refractionHeight = (20f * dropletProgress).dp.toPx(),
                                        refractionAmount = (42f * dropletProgress).dp.toPx(),
                                        depthEffect = true,
                                        chromaticAberration = true,
                                    )
                                },
                                highlight = { Highlight(width = 1.4.dp, alpha = if (palette.isDark) 0.50f else 1f) },
                                shadow = { Shadow(radius = (12f * dropletProgress).dp, color = palette.shadow) },
                                onDrawSurface = {
                                    if (restingPillFill.alpha > 0.001f) {
                                        drawRect(restingPillFill)
                                    }
                                    drawRect(Color.White.copy(alpha = 0.04f * dropletProgress))
                                },
                            )
                        } else {
                            Modifier.background(restingPillFill, PillShape)
                        },
                    )
                    .border(0.75.dp, dropletHighlightBorder, PillShape),
            )
        }
    }
}

@Composable
private fun HomeLockScreenTestBanner(
    horizontalPadding: Dp,
    onStartTest: () -> Unit,
    onDismiss: () -> Unit,
) {
    GlassLightCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = cardShape(20.dp),
        fill = Glass.LayoutRowFill,
        onClick = onStartTest,
        contentPadding = PaddingValues(start = horizontalPadding, top = 11.dp, end = 10.dp, bottom = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Glass.Accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GlassIcons.BellCheck,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Glass.Accent,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.list_lock_test_banner_title),
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.list_lock_test_banner_desc),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = Glass.InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(R.string.list_lock_test_banner_action),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = Glass.Accent,
                modifier = Modifier
                    .clip(PillShape)
                    .background(Glass.Accent.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.list_reliability_dismiss_a11y),
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = GlassIcons.Close,
                    contentDescription = stringResource(R.string.list_reliability_dismiss_a11y),
                    modifier = Modifier.size(16.dp),
                    tint = Glass.InkSoft,
                )
            }
        }
    }
}

@Composable
private fun HomeReliabilityCard(
    issues: List<PermissionIssue>,
    horizontalPadding: Dp,
    onFixNotification: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val onlyNotifMissing = issues.size == 1 && issues.first() == PermissionIssue.NOTIFICATIONS
    val statusText = when {
        onlyNotifMissing -> stringResource(R.string.list_reliability_status_notif)
        issues.isNotEmpty() -> stringResource(R.string.list_reliability_status_issues_format, issues.size)
        else -> stringResource(R.string.list_reliability_status_ok)
    }
    val onClick = if (onlyNotifMissing) onFixNotification else onOpenGuide
    val fill = if (issues.isNotEmpty()) Glass.WarningFill else Glass.LayoutRowFill
    val statusColor = if (issues.isNotEmpty()) Glass.WarningInk else Glass.InkSoft

    GlassLightCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = cardShape(20.dp),
        fill = fill,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.list_reliability_widget_title),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                )
                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = statusColor,
                )
            }
            Icon(
                imageVector = GlassIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = statusColor,
            )
        }
    }
}

@Composable
private fun EmptyQuickStartSection(
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.list_empty_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.list_empty_subtitle),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Glass.InkSoft,
                textAlign = TextAlign.Center,
            )
        }

        QuickCreatePresetCard(
            icon = GlassIcons.Clock,
            iconTint = Glass.Ink,
            iconBg = Glass.Chip,
            title = stringResource(R.string.list_quick_wakeup_title),
            desc = stringResource(R.string.list_quick_wakeup_desc),
            onClick = onQuickCreateWakeUp,
        )

        QuickCreatePresetCard(
            icon = GlassIcons.WaterDrop,
            iconTint = Glass.WaterBlue,
            iconBg = Glass.WaterTint,
            title = stringResource(R.string.list_quick_water_title),
            desc = stringResource(R.string.list_quick_water_desc),
            onClick = onQuickCreateWater,
        )
    }
}

@Composable
private fun QuickCreatePresetCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    desc: String,
    onClick: () -> Unit,
) {
    GlassLightCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.HomeCardOnFill,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBg)
                    .border(0.6.dp, Glass.Rim, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = iconTint)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = Glass.InkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(Glass.Chip)
                    .border(0.6.dp, Glass.Rim, PillShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(GlassIcons.Plus, contentDescription = null, modifier = Modifier.size(12.dp), tint = Glass.Ink)
                Text(
                    text = stringResource(R.string.list_quick_add_action),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlarmCard(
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
        alarm.zoneId?.let { ZoneId.of(it) }?.takeIf { it.rules != appZone.rules }
    }
    val activeSkips = remember(alarm.skipDates, alarm.windowStart, alarm.windowEnd, now, ownZone) {
        activeSkippedDates(alarm, now, ownZone)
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
        if (alarm.isRepeating) activeIncludedDates(alarm, now, ownZone) else emptyList()
    }
    val skipDate = remember(alarm, now, appZone) {
        if (alarm.enabled && alarm.isRepeating) {
            NextTriggerCalculator.nextOccurrenceDate(alarm, now, appZone)
        } else {
            null
        }
    }
    var menu by remember { mutableStateOf(false) }

    val primaryColor = if (alarm.enabled) Glass.Ink else Glass.InkSoft
    val secondaryColor = Glass.InkSoft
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
        if (snoozing) {
            add(CustomAccessibilityAction(cancelSnoozeLabel) { onCancelSnooze(); true })
        }
        if (skipDate != null && skipActionLabel != null) {
            add(CustomAccessibilityAction(skipActionLabel) { onSkipNext(skipDate); true })
        }
        if (activeSkips.isNotEmpty()) {
            add(CustomAccessibilityAction(restoreSkipsLabel) { onClearSkips(); true })
        }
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
        GlassLightCard(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { customActions = a11yActions },
            shape = cardShape(22.dp),
            fill = if (alarm.enabled) Glass.HomeCardOnFill else Glass.HomeCardOffFill,
            rim = if (alarm.enabled) 0.95f else 0.58f,
            onClick = onToggleExpand,
            onLongClick = { menu = true },
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
        ) {
            // 顶行：标签与规则 + Google Clock 风格圆形展开/收起按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = topMeta,
                    modifier = Modifier.weight(1f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (alarm.enabled) Glass.Ink else Glass.InkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Glass.Ink.copy(alpha = if (Glass.IsDark) 0.10f else 0.06f))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = expandA11y,
                            onClick = onToggleExpand,
                        )
                        .semantics { contentDescription = expandA11y },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GlassIcons.ChevronDown,
                        contentDescription = null,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(chevronRotation),
                        tint = secondaryColor,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // 主行：醒目大号时间（可直接点按快改） + 石墨色开关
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
                HomeAlarmSwitch(
                    checked = alarm.enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.semantics { contentDescription = switchA11y },
                )
            }

            // 状态补充行（时区、跳过、额外日期、贪睡）
            if (fixedZone != null) {
                val converted = alarm.windowStart.atDate(now.atZone(fixedZone).toLocalDate())
                    .atZone(fixedZone).withZoneSameInstant(appZone).toLocalTime()
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(GlassIcons.Globe, contentDescription = null, Modifier.size(12.dp), tint = secondaryColor)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(
                            R.string.list_fixed_zone_equiv_format,
                            placeName(fixedZone),
                            placeName(appZone),
                            converted.hm(),
                        ),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = secondaryColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                    stringResource(R.string.list_card_snoozing_format, next!!.atZone(appZone).toLocalTime().hm()),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Google Clock 混合态：原地展开高频快捷区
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
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(Glass.Divider),
                    )

                    // 星期快选（按星期模式直接原地切换）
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

                    // 快捷操作胶囊：跳过 / 取消贪睡 / 恢复跳过 / 振动开关
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (snoozing) {
                            InlineActionChip(
                                label = cancelSnoozeLabel,
                                active = true,
                                onClick = onCancelSnooze,
                            )
                        }
                        if (skipDate != null && skipActionLabel != null) {
                            InlineActionChip(
                                label = formatSkipButtonLabel(skipDate, todayInOwnZone),
                                active = false,
                                onClick = { onSkipNext(skipDate) },
                            )
                        }
                        if (activeSkips.isNotEmpty()) {
                            InlineActionChip(
                                label = restoreSkipsLabel,
                                active = false,
                                onClick = onClearSkips,
                            )
                        }
                        InlineActionChip(
                            label = stringResource(
                                if (alarm.vibrate) R.string.list_card_vibrate_on else R.string.list_card_vibrate_off,
                            ),
                            active = alarm.vibrate,
                            onClick = { onQuickUpdate(alarm.copy(vibrate = !alarm.vibrate)) },
                        )
                    }

                    // 底部两翼：左删除，右进入完整编辑页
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
                                color = Glass.Danger,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(PillShape)
                                .background(Glass.Ink.copy(alpha = if (Glass.IsDark) 0.12f else 0.06f))
                                .clickable(role = Role.Button, onClick = onEdit)
                                .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.list_card_more_edit),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Glass.Ink,
                            )
                            Icon(
                                imageVector = GlassIcons.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Glass.InkSoft,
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
                    text = { Text(deleteLabel, color = Glass.Danger) },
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
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) Glass.Accent else Glass.FillSoft)
            .then(if (selected) Modifier else Modifier.border(0.75.dp, Glass.Rim, CircleShape))
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = day.shortWeekday() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.narrowWeekdayLabel(),
            modifier = Modifier.clearAndSetSemantics {},
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Glass.OnAccent else Glass.Ink,
        )
    }
}

@Composable
private fun InlineActionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(PillShape)
            .background(if (active) Glass.Accent.copy(alpha = 0.14f) else Glass.Ink.copy(alpha = if (Glass.IsDark) 0.10f else 0.05f))
            .border(
                width = 0.5.dp,
                color = if (active) Glass.Accent.copy(alpha = 0.35f) else Glass.Rim,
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
            color = if (active) Glass.Accent else Glass.InkSoft,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickTimeEditDialog(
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
                if (isWindow) {
                    GlassSegmentedSelector(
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

private fun activeSkippedDates(alarm: Alarm, now: Instant, alarmZone: ZoneId): List<LocalDate> =
    activeUpcomingDates(alarm.skipDates, alarm, now, alarmZone)

private fun activeIncludedDates(alarm: Alarm, now: Instant, alarmZone: ZoneId): List<LocalDate> =
    activeUpcomingDates(alarm.includeDates, alarm, now, alarmZone).filterNot { it in alarm.skipDates }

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

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun AlarmListScreenPreview() {
    val zone = ZoneId.of("Asia/Shanghai")
    val sampleAlarms = listOf(
        Alarm(
            id = 1,
            label = "起床",
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 0),
            windowEnd = LocalTime.of(7, 30),
            intervalMinutes = 5,
            weekdays = Alarm.MON_TO_FRI,
        ),
        Alarm(
            id = 2,
            label = "周末补觉",
            enabled = false,
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(8, 30),
            weekdays = Alarm.SAT_SUN,
        ),
        Alarm(
            id = 3,
            label = "喝水轻提醒",
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(9, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.GENTLE,
        ),
    )
    GlassTheme {
        AlarmListScreen(
            alarms = sampleAlarms,
            alarmZone = zone,
            issues = emptyList(),
            layoutConfig = HomeLayoutConfig.DEFAULT,
            onFixIssue = {},
            onOpenLayoutEditor = {},
            onOpenReliabilityGuide = {},
            onQuickCreateWakeUp = {},
            onQuickCreateWater = {},
            onOpenSettings = {},
            onOpenWorldClock = {},
            onOpenLockScreenTest = {},
            onAdd = {},
            onOpenHabits = {},
            onOpenTimer = {},
            onEdit = {},
            onQuickUpdate = {},
            onToggle = { _, _ -> },
            onSkipNext = { _, _ -> },
            onClearSkips = {},
            onCancelSnooze = {},
            onDelete = {},
            onRestore = {},
            onUndoExpired = {},
        )
    }
}
