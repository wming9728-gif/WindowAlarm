package cn.xmeverylucky.pane.ui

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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.clockStyle
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.core.designsystem.theme.paneShadowColor
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.format.formatRelativeDay
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.mdE
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val HMS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

private val POPULAR_WORLD_ZONES = listOf(
    "Asia/Shanghai",
    "Asia/Tokyo",
    "Europe/London",
    "America/New_York",
    "America/Los_Angeles",
    "Australia/Sydney",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorldClockScreen(
    savedZoneIds: List<String>,
    pinnedZones: List<PinnedZone>,
    onAddZone: (String) -> Unit,
    onRemoveZone: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    var showAddDialog by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            val waitMs = (1_000L - System.currentTimeMillis() % 1_000L + 20L).coerceIn(100L, 1_050L)
            delay(waitMs)
        }
    }

    val localZone = remember { ZoneId.systemDefault() }
    val localZdt = now.atZone(localZone)
    val localDate = localZdt.toLocalDate()
    val localOffsetSec = localZone.rules.getOffset(now).totalSeconds

    val resolvedZones = remember(savedZoneIds) {
        savedZoneIds.mapNotNull { id -> runCatching { ZoneId.of(id) }.getOrNull() }
    }
    val suggestedZones = remember(savedZoneIds, localZone) {
        POPULAR_WORLD_ZONES
            .filter { it != localZone.id && it !in savedZoneIds }
            .mapNotNull { id -> runCatching { ZoneId.of(id) }.getOrNull() }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactWidth = screenWidthDp < 360
    val horizontalPadding = if (isCompactWidth) 12.dp else 16.dp
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val settingsA11y = stringResource(R.string.settings_title)

    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = horizontalPadding)
                            .padding(top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.world_clock_title),
                            modifier = Modifier.weight(1f).padding(start = 4.dp),
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClickLabel = settingsA11y, onClick = onOpenSettings)
                                .semantics { contentDescription = settingsA11y },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(PaneIcons.Settings),
                                contentDescription = null,
                                modifier = Modifier.size(23.dp),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding)
                            .padding(top = 6.dp, bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = localZdt.toLocalTime().format(HMS),
                            style = clockStyle(48.sp, FontWeight.SemiBold).copy(lineHeight = 54.sp),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "${placeName(localZone)} · ${localDate.mdE()} · ${shortUtcOffset(localZone, now)}",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            top = 4.dp,
                            end = horizontalPadding,
                            bottom = 160.dp + navBottom,
                        ),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        if (resolvedZones.isEmpty()) {
                            item(key = "world-empty") {
                                PaneTonalCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = cardShape(22.dp),
                                    fill = scheme.paneCardFill,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.world_clock_empty_title),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = scheme.onSurface,
                                            textAlign = TextAlign.Center,
                                        )
                                        Text(
                                            text = stringResource(R.string.world_clock_empty_subtitle),
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                            color = scheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (suggestedZones.isNotEmpty()) {
                                        Text(
                                            text = stringResource(R.string.world_clock_quick_add_label),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurfaceVariant,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            suggestedZones.forEach { zone ->
                                                Row(
                                                    modifier = Modifier
                                                        .clip(PillShape)
                                                        .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                                                        .border(0.6.dp, scheme.paneOutlineHairline, PillShape)
                                                        .clickable(role = Role.Button) { onAddZone(zone.id) }
                                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        painter = painterResource(PaneIcons.Plus),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(12.dp),
                                                        tint = scheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = placeName(zone),
                                                        fontSize = 13.sp,
                                                        color = scheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            items(resolvedZones, key = { it.id }) { zone ->
                                val targetZdt = now.atZone(zone)
                                val targetDate = targetZdt.toLocalDate()
                                val diffSec = zone.rules.getOffset(now).totalSeconds - localOffsetSec
                                val diffLabel = formatOffsetDiff(diffSec)
                                val dayLabel = formatRelativeDay(targetDate, localDate)
                                val cityName = placeName(zone)
                                val removeA11y = stringResource(R.string.world_clock_remove_a11y_format, cityName)

                                PaneTonalCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = cardShape(22.dp),
                                    fill = scheme.paneCardFill,
                                    contentPadding = PaddingValues(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = cityName,
                                                fontSize = 16.sp,
                                                lineHeight = 22.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "$dayLabel · $diffLabel",
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp,
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = targetZdt.toLocalTime().hm(),
                                            style = clockStyle(32.sp, FontWeight.SemiBold).copy(lineHeight = 38.sp),
                                            color = scheme.onSurface,
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .clickable(
                                                    role = Role.Button,
                                                    onClickLabel = removeA11y,
                                                    onClick = { onRemoveZone(zone.id) },
                                                )
                                                .semantics { contentDescription = removeA11y },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                painter = painterResource(PaneIcons.Close),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = scheme.onSurfaceVariant.copy(alpha = 0.70f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
        }

        // 底部：悬浮添加城市按钮（底部导航栏由 PaneAppRoot 统一托管，预留对应高度）
        val dockReserveBottom = (if (isCompactWidth) 60.dp else 64.dp) + 24.dp
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = horizontalPadding)
                .padding(bottom = dockReserveBottom),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WorldClockAddFab(
                onClick = { showAddDialog = true },
            )
        }
    }

    if (showAddDialog) {
        TimeZonePickerDialog(
            title = stringResource(R.string.world_clock_add_dialog_title),
            selected = null,
            followOption = null,
            pinned = pinnedZones,
            onDismiss = { showAddDialog = false },
            onSelect = { zoneId ->
                if (!zoneId.isNullOrBlank()) {
                    onAddZone(zoneId)
                }
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun WorldClockAddFab(
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    val shadowColor = scheme.paneShadowColor
    val addA11y = stringResource(R.string.world_clock_add_a11y)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "worldClockFabScale",
    )
    val fabShape = cardShape(18.dp)

    Box(
        modifier = Modifier
            .size(58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 6.dp else 8.dp,
                shape = fabShape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(fabShape)
            .background(scheme.primaryContainer, fabShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = addA11y,
                onClick = onClick,
            )
            .semantics { contentDescription = addA11y },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(PaneIcons.Plus),
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = scheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun formatOffsetDiff(diffSeconds: Int): String {
    if (diffSeconds == 0) return stringResource(R.string.world_clock_same_offset)
    val totalMinutes = abs(diffSeconds) / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (diffSeconds > 0) {
        if (minutes == 0) {
            stringResource(R.string.world_clock_ahead_hours_format, hours)
        } else {
            stringResource(R.string.world_clock_ahead_hm_format, hours, minutes)
        }
    } else {
        if (minutes == 0) {
            stringResource(R.string.world_clock_behind_hours_format, hours)
        } else {
            stringResource(R.string.world_clock_behind_hm_format, hours, minutes)
        }
    }
}
