package cn.xmeverylucky.pane.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.describeDays
import cn.xmeverylucky.pane.format.describeWindow
import cn.xmeverylucky.pane.format.describeWindowTail
import cn.xmeverylucky.pane.format.formatRemaining
import cn.xmeverylucky.pane.format.formatShortMonthDay
import cn.xmeverylucky.pane.format.formatShortSkipDate
import cn.xmeverylucky.pane.format.formatSkipButtonLabel
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun AlarmListScreen(
    alarms: List<Alarm>,
    zoneState: AppSettings.ZoneState,
    alarmZone: ZoneId,
    issues: List<PermissionIssue>,
    showReliabilityBanner: Boolean,
    habitHintDismissed: Boolean,
    onFixIssue: (PermissionIssue) -> Unit,
    onOpenReliabilityGuide: () -> Unit,
    onDismissReliabilityBanner: () -> Unit,
    onDismissHabitHint: () -> Unit,
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenHabits: () -> Unit,
    onEdit: (Alarm) -> Unit,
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

    val home = remember(zoneState.home) { zoneState.home?.let { ZoneId.of(it) } }
    val sortedAlarms = remember(alarms) { alarms.sortedBy { it.windowStart } }
    val upcoming = remember(alarms, now, alarmZone) {
        alarms.filter { it.enabled }
            .mapNotNull { alarm -> NextTriggerCalculator.nextIncludingSnooze(alarm, now, alarmZone)?.let { alarm to it } }
            .minByOrNull { it.second }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()
    val listState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(pageLayer)) {
            Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(ListGlows))
            CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .fadeTopEdge(enabled = listState.canScrollBackward),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        top = 12.dp,
                        end = 20.dp,
                        bottom = navBottom + if (deletedUndo != null) 168.dp else 104.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "header") {
                        ListHeader(onOpenSettings = onOpenSettings)
                    }
                    if (zoneState.isAway && home != null) {
                        item(key = "away") { AwayCard(alarmZone, home, now, onSwitchBack) }
                    }
                    if (alarms.isNotEmpty()) {
                        item(key = "next") {
                            NextAlarmCard(
                                next = upcoming,
                                now = now,
                                appZone = alarmZone,
                                onEdit = onEdit,
                                onToggle = onToggle,
                                onSkipNext = onSkipNext,
                                onCancelSnooze = onCancelSnooze,
                            )
                        }
                    }
                    if (issues.isNotEmpty() || showReliabilityBanner) {
                        item(key = "compact-reliability") {
                            CompactReliabilityStrip(
                                issues = issues,
                                onFixNotification = { onFixIssue(PermissionIssue.NOTIFICATIONS) },
                                onOpenGuide = onOpenReliabilityGuide,
                                onDismissGuideOnly = if (issues.isEmpty()) onDismissReliabilityBanner else null,
                            )
                        }
                    }
                    if (alarms.isEmpty()) {
                        item(key = "empty-quick-start") {
                            EmptyQuickStartSection(
                                onQuickCreateWakeUp = onQuickCreateWakeUp,
                                onQuickCreateWater = onQuickCreateWater,
                            )
                        }
                    }
                    items(sortedAlarms, key = { it.id }) { alarm ->
                        AlarmCard(
                            alarm = alarm,
                            now = now,
                            appZone = alarmZone,
                            onClick = { onEdit(alarm) },
                            onToggle = { onToggle(alarm, it) },
                            onSkipNext = { date -> onSkipNext(alarm, date) },
                            onClearSkips = { onClearSkips(alarm) },
                            onCancelSnooze = { onCancelSnooze(alarm) },
                            onDelete = {
                                undoSeq += 1
                                deletedUndo = undoSeq to alarm
                                onDelete(alarm)
                            },
                        )
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
            val showHabitHint = alarms.isNotEmpty() &&
                alarms.none { it.habitType != HabitType.NONE } &&
                !habitHintDismissed &&
                deletedUndo == null
            AnimatedVisibility(
                visible = showHabitHint,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    HabitHintBubble(
                        onClick = {
                            onDismissHabitHint()
                            onOpenHabits()
                        },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidButton(
                    onClick = {
                        onDismissHabitHint()
                        onOpenHabits()
                    },
                    modifier = Modifier.weight(0.45f).height(54.dp),
                    backdrop = pageLayer,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(
                        GlassIcons.WaterDrop,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Glass.WaterBlue,
                    )
                    Text(stringResource(R.string.habit_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                LiquidButton(
                    onClick = onAdd,
                    modifier = Modifier.weight(0.55f).height(54.dp),
                    backdrop = pageLayer,
                    tint = Glass.Accent,
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) {
                    Icon(GlassIcons.Plus, contentDescription = null, Modifier.size(16.dp))
                    Text(stringResource(R.string.list_new_alarm), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ListHeader(
    onOpenSettings: () -> Unit,
) {
    val settingsLabel = stringResource(R.string.settings_title)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(
            text = stringResource(R.string.app_name),
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = Glass.Ink,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 30.sp),
        )
        LiquidButton(
            onClick = onOpenSettings,
            modifier = Modifier.size(40.dp),
            contentPadding = PaddingValues(0.dp),
            onClickLabel = settingsLabel,
        ) {
            Icon(GlassIcons.Settings, contentDescription = settingsLabel, Modifier.size(19.dp), tint = Glass.Ink)
        }
    }
}

@Composable
private fun AwayCard(alarmZone: ZoneId, home: ZoneId, now: Instant, onSwitchBack: () -> Unit) {
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(
            stringResource(
                R.string.list_away_title_format,
                placeName(alarmZone),
                now.atZone(alarmZone).toLocalTime().hm(),
            ),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            stringResource(
                R.string.list_away_home_format,
                placeName(home),
                now.atZone(home).toLocalTime().hm(),
            ),
            Modifier.padding(top = 2.dp),
            fontSize = 12.sp,
            color = Glass.InkSoft,
        )
        GlassDivider(Modifier.padding(vertical = 10.dp))
        LiquidButton(
            onClick = onSwitchBack,
            modifier = Modifier.height(36.dp),
            contentPadding = PaddingValues(horizontal = 18.dp),
        ) { Text(stringResource(R.string.zone_switch_back_format, placeName(home)), fontSize = 13.sp) }
    }
}

@Composable
private fun NextAlarmCard(
    next: Pair<Alarm, Instant>?,
    now: Instant,
    appZone: ZoneId,
    onEdit: (Alarm) -> Unit,
    onToggle: (Alarm, Boolean) -> Unit,
    onSkipNext: (Alarm, LocalDate) -> Unit,
    onCancelSnooze: (Alarm) -> Unit,
) {
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 13.dp),
        onClick = next?.let { (alarm, _) -> { onEdit(alarm) } },
    ) {
        if (next == null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.list_next_alarm_label), fontSize = 12.sp, lineHeight = 16.sp, color = Glass.InkSoft)
                Text(
                    stringResource(R.string.list_next_alarm_none),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.InkSoft,
                )
            }
        } else {
            val (alarm, at) = next
            val snoozing = alarm.snoozeAt != null && at.toEpochMilli() == alarm.snoozeAt
            val ownZone = NextTriggerCalculator.zoneOf(alarm, appZone)
            val todayInOwnZone = now.atZone(ownZone).toLocalDate()
            val skipDate = if (!snoozing && alarm.isRepeating) {
                NextTriggerCalculator.nextOccurrenceDate(alarm, now, appZone)
            } else {
                null
            }
            val fixedZone = alarm.zoneId?.let { ZoneId.of(it) }?.takeIf { it.rules != appZone.rules }
            val zoneTag = fixedZone?.let { stringResource(R.string.list_alarm_zone_paren_format, placeName(it)) }.orEmpty()
            val window = describeWindow(alarm) + zoneTag
            val summary = listOfNotNull(alarm.label.ifBlank { null }, window).joinToString(" · ")
            val snoozePrefix = if (snoozing) stringResource(R.string.list_snoozing_prefix) else ""

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.list_next_alarm_label), fontSize = 12.sp, lineHeight = 16.sp, color = Glass.InkSoft)
                Text(
                    snoozePrefix + formatRemaining(now, at),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (snoozing) FontWeight.Medium else FontWeight.Normal,
                    color = if (snoozing) Glass.Accent else Glass.InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    at.atZone(appZone).toLocalTime().hm(),
                    modifier = Modifier.weight(1f),
                    style = clockStyle(42.sp, FontWeight.Light),
                )
                if (snoozing || skipDate != null || !alarm.isRepeating) {
                    Spacer(Modifier.width(8.dp))
                    when {
                        snoozing -> {
                            LiquidButton(
                                onClick = { onCancelSnooze(alarm) },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 13.dp),
                            ) { Text(stringResource(R.string.list_cancel_snooze), fontSize = 12.sp, maxLines = 1) }
                        }
                        skipDate != null -> {
                            LiquidButton(
                                onClick = { onSkipNext(alarm, skipDate) },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 13.dp),
                            ) { Text(formatSkipButtonLabel(skipDate, todayInOwnZone), fontSize = 12.sp, maxLines = 1) }
                        }
                        else -> {
                            LiquidButton(
                                onClick = { onToggle(alarm, false) },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 13.dp),
                            ) { Text(stringResource(R.string.list_disable_once), fontSize = 12.sp, maxLines = 1) }
                        }
                    }
                }
            }
            Text(
                summary,
                Modifier.padding(top = 4.dp),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = Glass.InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactReliabilityStrip(
    issues: List<PermissionIssue>,
    onFixNotification: () -> Unit,
    onOpenGuide: () -> Unit,
    onDismissGuideOnly: (() -> Unit)?,
) {
    val onlyNotifMissing = issues.size == 1 && issues.first() == PermissionIssue.NOTIFICATIONS
    val text = when {
        onlyNotifMissing -> stringResource(R.string.list_reliability_compact_notif)
        issues.isNotEmpty() -> stringResource(R.string.list_reliability_compact_issues_format, issues.size)
        else -> stringResource(R.string.list_reliability_compact_guide)
    }
    val onClick = if (onlyNotifMissing) onFixNotification else onOpenGuide
    val ink = Glass.WarningInk
    val dismissA11y = stringResource(R.string.list_reliability_dismiss_a11y)

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(16.dp),
        fill = Glass.WarningFill,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (onlyNotifMissing) GlassIcons.Bell else GlassIcons.Shield,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = ink,
            )
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                color = ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (onDismissGuideOnly != null) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onDismissGuideOnly)
                        .semantics { contentDescription = dismissA11y },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(GlassIcons.Close, contentDescription = null, modifier = Modifier.size(13.dp), tint = Glass.WarningAction)
                }
            } else {
                Icon(
                    GlassIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = Glass.WarningAction,
                )
            }
        }
    }
}

@Composable
private fun EmptyQuickStartSection(
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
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
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = Glass.Fill,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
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
                    maxLines = 1,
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

@Composable
private fun HabitHintBubble(
    onClick: () -> Unit,
) {
    val floatTransition = rememberInfiniteTransition(label = "habitHintFloat")
    val offsetY by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "habitBubbleY",
    )
    val bubbleFill = Glass.Fill
    val borderColor = Glass.CardBorder

    Column(
        modifier = Modifier
            .offset(y = offsetY.dp)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            modifier = Modifier
                .clip(PillShape)
                .background(bubbleFill)
                .border(0.8.dp, borderColor, PillShape)
                .padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                GlassIcons.WaterDrop,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = Glass.WaterBlue,
            )
            Text(
                text = stringResource(R.string.list_habit_hint_bubble),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = Glass.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // 指向下方左侧「习惯」按钮的小三角
        Canvas(modifier = Modifier.padding(start = 28.dp).size(width = 12.dp, height = 6.dp)) {
            val triangle = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(triangle, color = bubbleFill)
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    now: Instant,
    appZone: ZoneId,
    onClick: () -> Unit,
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

    val main = if (alarm.enabled) Glass.Ink else Glass.InkMuted
    val soft = if (alarm.enabled) Glass.InkSoft else Glass.InkMuted
    val alarmTitle = alarm.label.ifBlank { alarm.windowStart.hm() }
    val moreA11y = stringResource(R.string.list_more_actions_a11y_format, alarmTitle)
    val switchA11y = stringResource(R.string.list_switch_a11y_format, alarmTitle)

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(22.dp),
        fill = if (alarm.enabled) Glass.Fill else Glass.FillSoft,
        rim = if (alarm.enabled) 1f else 0.65f,
        onClick = onClick,
        onLongClick = { menu = true },
    ) {
        Row(
            Modifier.padding(start = 18.dp, top = 10.dp, end = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                Row {
                    Text(
                        alarm.windowStart.hm(),
                        Modifier.alignByBaseline(),
                        style = clockStyle(30.sp, FontWeight.Light),
                        color = main,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        describeWindowTail(alarm),
                        Modifier.alignByBaseline(),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = soft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val styleTag = if (alarm.reminderStyle == ReminderStyle.GENTLE) {
                    stringResource(R.string.alarm_style_gentle)
                } else {
                    null
                }
                val statusOrDays = if (alarm.enabled) describeDays(alarm) else stringResource(R.string.list_alarm_off)
                Text(
                    listOfNotNull(alarm.label.ifBlank { null }, styleTag, statusOrDays)
                        .joinToString(" · "),
                    Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = soft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (fixedZone != null) {
                    val converted = alarm.windowStart.atDate(now.atZone(fixedZone).toLocalDate())
                        .atZone(fixedZone).withZoneSameInstant(appZone).toLocalTime()
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(GlassIcons.Globe, contentDescription = null, Modifier.size(12.dp), tint = soft)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            stringResource(
                                R.string.list_fixed_zone_equiv_format,
                                placeName(fixedZone),
                                placeName(appZone),
                                converted.hm(),
                            ),
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = soft,
                            maxLines = 1,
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
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = soft,
                        maxLines = 1,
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
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = soft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (snoozing) {
                    Text(
                        stringResource(R.string.list_card_snoozing_format, next!!.atZone(appZone).toLocalTime().hm()),
                        Modifier.padding(top = 2.dp),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = Glass.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(PillShape)
                        .clickable(onClick = { menu = true })
                        .semantics { contentDescription = moreA11y },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(GlassIcons.More, contentDescription = null, modifier = Modifier.size(16.dp), tint = soft)
                }
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = RoundedRectangle(16.dp),
                ) {
                    if (snoozing) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.list_cancel_snooze)) },
                            onClick = { menu = false; onCancelSnooze() },
                        )
                    }
                    if (skipDate != null) {
                        DropdownMenuItem(
                            text = {
                                Text("${formatSkipButtonLabel(skipDate, todayInOwnZone)} (${formatShortMonthDay(skipDate)})")
                            },
                            onClick = { menu = false; onSkipNext(skipDate) },
                        )
                    }
                    if (activeSkips.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.list_restore_skips)) },
                            onClick = { menu = false; onClearSkips() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.list_menu_edit)) },
                        onClick = { menu = false; onClick() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.alarm_delete), color = Glass.Danger) },
                        onClick = { menu = false; onDelete() },
                    )
                }
            }
            Spacer(Modifier.width(2.dp))
            GlassSwitch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.semantics { contentDescription = switchA11y },
            )
        }
    }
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
            label = "Wake up",
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(7, 30),
            windowEnd = LocalTime.of(8, 0),
            intervalMinutes = 10,
            weekdays = Alarm.MON_TO_FRI,
        ),
        Alarm(
            id = 2,
            label = "Drink water",
            enabled = true,
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(10, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            weekdays = Alarm.EVERYDAY,
            reminderStyle = ReminderStyle.GENTLE,
        ),
        Alarm(
            id = 3,
            label = "Nap",
            enabled = true,
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.of(13, 20),
            weekdays = Alarm.MON_TO_FRI,
        ),
        Alarm(
            id = 4,
            label = "Evening review",
            enabled = false,
            mode = AlarmMode.RANDOM_IN_WINDOW,
            windowStart = LocalTime.of(21, 0),
            windowEnd = LocalTime.of(22, 0),
            weekdays = Alarm.EVERYDAY,
        ),
    )
    GlassTheme {
        AlarmListScreen(
            alarms = sampleAlarms,
            zoneState = AppSettings.ZoneState(home = zone.id, current = zone.id, recents = listOf(zone.id)),
            alarmZone = zone,
            issues = emptyList(),
            showReliabilityBanner = false,
            habitHintDismissed = true,
            onFixIssue = {},
            onOpenReliabilityGuide = {},
            onDismissReliabilityBanner = {},
            onDismissHabitHint = {},
            onQuickCreateWakeUp = {},
            onQuickCreateWater = {},
            onOpenSettings = {},
            onSwitchBack = {},
            onAdd = {},
            onOpenHabits = {},
            onEdit = {},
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
