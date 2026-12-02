package cn.xmeverylucky.pane.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.describeHabitReminderMeta
import cn.xmeverylucky.pane.format.formatHistoryAxisDay
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.mdE
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private val HabitTopBarHeight = 60.dp
private val PlusOneGreen = Color(0xFF28B446)

@Composable
fun HabitScreen(
    today: LocalDate,
    todayCounts: HabitStore.DailyCounts,
    habitRecords: Map<LocalDate, HabitStore.DailyCounts>,
    alarms: List<Alarm>,
    onBack: () -> Unit,
    onHabitDelta: (HabitType, Int) -> Unit,
    onQuickAddHabit: (HabitType) -> Unit,
    onEditAlarm: (Alarm) -> Unit,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
) {
    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val baseTop = Glass.BaseTop
    val habitAlarms = remember(alarms) {
        alarms.filter { it.habitType != HabitType.NONE }.sortedBy { it.windowStart }
    }
    val hasWaterReminder = habitAlarms.any { it.habitType == HabitType.WATER }
    val hasStandReminder = habitAlarms.any { it.habitType == HabitType.STAND }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(pageLayer)) {
            Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
            CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(topInsets)
                        .fadeTopEdge(enabled = scrollState.canScrollBackward)
                        .verticalScroll(scrollState)
                        .padding(start = 20.dp, top = HabitTopBarHeight + 8.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    HabitTodayCard(
                        today = today,
                        counts = todayCounts,
                        onDelta = onHabitDelta,
                    )
                    HabitHistoryCard(
                        today = today,
                        records = habitRecords,
                    )
                    HabitReminderCard(
                        habitAlarms = habitAlarms,
                        hasWaterReminder = hasWaterReminder,
                        hasStandReminder = hasStandReminder,
                        onQuickAdd = onQuickAddHabit,
                        onEditAlarm = onEditAlarm,
                        onToggleAlarm = onToggleAlarm,
                    )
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
                                1f to baseTop.copy(alpha = 0.0f),
                            ),
                        )
                    }
                    .windowInsetsPadding(topInsets)
                    .height(HabitTopBarHeight + 24.dp),
            )
        }
        HabitTopBar(
            backdrop = pageLayer,
            onBack = onBack,
            modifier = Modifier.windowInsetsPadding(topInsets),
        )
    }
}

@Composable
private fun HabitTopBar(
    backdrop: Backdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(HabitTopBarHeight).padding(horizontal = 16.dp)) {
        LiquidButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).height(44.dp),
            backdrop = backdrop,
            contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
        ) {
            Icon(GlassIcons.ChevronLeft, contentDescription = null, Modifier.size(16.dp))
            Text(stringResource(R.string.about_back), fontSize = 16.sp)
        }
        Text(
            stringResource(R.string.habit_title),
            Modifier.align(Alignment.Center),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun HabitTodayCard(
    today: LocalDate,
    counts: HabitStore.DailyCounts,
    onDelta: (HabitType, Int) -> Unit,
) {
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.habit_today_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Glass.Ink)
            Text(today.mdE(), fontSize = 12.sp, color = Glass.InkSoft)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HabitCounterTile(
                title = stringResource(R.string.habit_water_title),
                icon = GlassIcons.WaterDrop,
                iconTint = Glass.WaterBlue,
                count = counts.water,
                unit = stringResource(R.string.habit_count_unit),
                modifier = Modifier.weight(1f),
                onMinus = { onDelta(HabitType.WATER, -1) },
                onPlus = { onDelta(HabitType.WATER, 1) },
            )
            HabitCounterTile(
                title = stringResource(R.string.habit_stand_title),
                icon = GlassIcons.Stand,
                iconTint = Glass.StandOrange,
                count = counts.stand,
                unit = stringResource(R.string.habit_count_unit),
                modifier = Modifier.weight(1f),
                onMinus = { onDelta(HabitType.STAND, -1) },
                onPlus = { onDelta(HabitType.STAND, 1) },
            )
        }
    }
}

@Composable
private fun HabitCounterTile(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    count: Int,
    unit: String,
    modifier: Modifier = Modifier,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    var prevCount by remember { mutableIntStateOf(count) }
    var burstSeq by remember { mutableIntStateOf(0) }
    val badgeAlpha = remember { Animatable(0f) }
    val badgeOffsetY = remember { Animatable(0f) }

    LaunchedEffect(count) {
        if (count > prevCount) {
            burstSeq += 1
        }
        prevCount = count
    }

    LaunchedEffect(burstSeq) {
        if (burstSeq == 0) return@LaunchedEffect
        badgeAlpha.snapTo(1f)
        badgeOffsetY.snapTo(10f)
        launch {
            badgeOffsetY.animateTo(
                targetValue = -10f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            )
        }
        badgeAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 550, delayMillis = 320),
        )
    }

    val tileShape = cardShape(20.dp)
    Column(
        modifier
            .clip(tileShape)
            .background(Glass.FillSoft)
            .border(0.75.dp, Glass.CardBorder, tileShape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = iconTint)
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = Glass.InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInVertically { it / 2 } + fadeIn(tween(180)))
                            .togetherWith(slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                    } else {
                        (slideInVertically { -it / 2 } + fadeIn(tween(180)))
                            .togetherWith(slideOutVertically { it / 2 } + fadeOut(tween(140)))
                    }
                },
                label = "habitCount",
                modifier = Modifier.alignByBaseline(),
            ) { value ->
                Text(
                    "$value",
                    style = clockStyle(42.sp, FontWeight.SemiBold),
                    color = Glass.Ink,
                )
            }
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    unit,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.InkSoft,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            if (badgeAlpha.value > 0.01f) {
                Spacer(Modifier.width(6.dp))
                Text(
                    "+1",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PlusOneGreen,
                    modifier = Modifier
                        .alignByBaseline()
                        .offset { IntOffset(0, badgeOffsetY.value.dp.roundToPx()) }
                        .alpha(badgeAlpha.value),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (count > 0) {
                LiquidButton(
                    onClick = onMinus,
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                ) { Text("-1", fontSize = 12.sp, color = Glass.InkSoft) }
            }
            LiquidButton(
                onClick = onPlus,
                modifier = Modifier.height(32.dp),
                tint = Glass.Accent,
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(
                    stringResource(R.string.habit_checkin_plus_one),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun HabitHistoryCard(
    today: LocalDate,
    records: Map<LocalDate, HabitStore.DailyCounts>,
) {
    val days = remember(today) { (6L downTo 0L).map { today.minusDays(it) } }
    val totalWater = remember(days, records) { days.sumOf { records[it]?.water ?: 0 } }
    val totalStand = remember(days, records) { days.sumOf { records[it]?.stand ?: 0 } }
    val maxDayTotal = remember(days, records) {
        days.maxOfOrNull { d ->
            val c = records[d] ?: HabitStore.DailyCounts()
            c.water + c.stand
        }?.coerceAtLeast(6) ?: 6
    }

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.habit_history_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Glass.Ink)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    GlassIcons.WaterDrop,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = Glass.WaterBlue,
                )
                Text(
                    stringResource(R.string.habit_total_count_format, totalWater),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.WaterBlue,
                )
                Text("·", fontSize = 12.sp, color = Glass.InkSoft)
                Icon(
                    GlassIcons.Stand,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = Glass.StandOrange,
                )
                Text(
                    stringResource(R.string.habit_total_count_format, totalStand),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.Ink,
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { date ->
                val counts = records[date] ?: HabitStore.DailyCounts()
                val dayTotal = counts.water + counts.stand
                val isToday = date == today
                val fraction = (dayTotal.toFloat() / maxDayTotal.toFloat()).coerceIn(0f, 1f)
                val targetHeight = (16f + fraction * 72f).dp
                val barHeight by animateDpAsState(
                    targetValue = targetHeight,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    label = "barHeight",
                )
                val barColor = when {
                    isToday -> Glass.Accent
                    dayTotal > 0 -> Glass.ChartIdle
                    else -> Glass.ChartEmpty
                }
                val axisLabel = formatHistoryAxisDay(date, today)
                val dayA11yLabel = formatRelativeDay(date, today)
                val dayA11y = stringResource(
                    R.string.habit_history_day_a11y_format,
                    dayA11yLabel,
                    counts.water,
                    counts.stand,
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            contentDescription = dayA11y
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier.height(88.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(barHeight)
                                .clip(PillShape)
                                .background(barColor),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = axisLabel,
                            modifier = Modifier.fillMaxWidth(),
                            style = TextStyle(
                                fontSize = 11.sp,
                                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isToday) Glass.Ink else Glass.InkSoft,
                                textAlign = TextAlign.Center,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitReminderCard(
    habitAlarms: List<Alarm>,
    hasWaterReminder: Boolean,
    hasStandReminder: Boolean,
    onQuickAdd: (HabitType) -> Unit,
    onEditAlarm: (Alarm) -> Unit,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
) {
    val waterLegacyLabel = stringResource(R.string.habit_template_water_label)
    val standLegacyLabel = stringResource(R.string.habit_template_stand_label)
    val waterGentleLabel = stringResource(R.string.habit_gentle_water_title)
    val standGentleLabel = stringResource(R.string.habit_gentle_stand_title)

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.Fill,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        if (habitAlarms.isEmpty()) {
            Text(stringResource(R.string.habit_reminder_empty_title), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Glass.Ink)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.habit_reminder_empty_desc),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
        } else {
            habitAlarms.forEachIndexed { index, alarm ->
                if (index > 0) GlassDivider(Modifier.padding(vertical = 10.dp))
                val isWater = alarm.habitType == HabitType.WATER
                val main = if (alarm.enabled) Glass.Ink else Glass.InkMuted
                val soft = if (alarm.enabled) Glass.InkSoft else Glass.InkMuted
                val defaultTitle = if (isWater) waterGentleLabel else standGentleLabel
                val title = when {
                    alarm.label.isBlank() -> defaultTitle
                    alarm.label == waterLegacyLabel && alarm.reminderStyle == ReminderStyle.GENTLE -> waterGentleLabel
                    alarm.label == standLegacyLabel && alarm.reminderStyle == ReminderStyle.GENTLE -> standGentleLabel
                    else -> alarm.label
                }
                val switchA11y = stringResource(R.string.habit_switch_a11y_format, title)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onEditAlarm(alarm) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isWater) Glass.WaterTint else Glass.StandTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isWater) GlassIcons.WaterDrop else GlassIcons.Stand,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = if (isWater) Glass.WaterBlue else Glass.StandOrange,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = main,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            describeHabitReminderMeta(alarm),
                            Modifier.padding(top = 3.dp),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = soft,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    GlassSwitch(
                        checked = alarm.enabled,
                        onCheckedChange = { onToggleAlarm(alarm, it) },
                        modifier = Modifier.semantics { contentDescription = switchA11y },
                    )
                }
            }
        }
        if (!hasWaterReminder || !hasStandReminder) {
            GlassDivider(Modifier.padding(top = 12.dp, bottom = 10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!hasWaterReminder) {
                    LiquidButton(
                        onClick = { onQuickAdd(HabitType.WATER) },
                        modifier = Modifier.height(34.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            GlassIcons.WaterDrop,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = Glass.WaterBlue,
                        )
                        Text(
                            stringResource(R.string.habit_quick_add_water),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Glass.Ink,
                        )
                    }
                }
                if (!hasStandReminder) {
                    LiquidButton(
                        onClick = { onQuickAdd(HabitType.STAND) },
                        modifier = Modifier.height(34.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(
                            GlassIcons.Stand,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = Glass.StandOrange,
                        )
                        Text(
                            stringResource(R.string.habit_quick_add_stand),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Glass.Ink,
                        )
                    }
                }
            }
        }
    }
}
