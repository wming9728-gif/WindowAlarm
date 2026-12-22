package cn.xmeverylucky.pane.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSubTopBar
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import cn.xmeverylucky.pane.format.placeName
import java.time.ZoneId

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    themeSeed: ThemeSeed = ThemeSeed.DYNAMIC,
    globalVibrate: Boolean,
    crescendoSeconds: Int,
    alarmZone: ZoneId,
    zoneState: AppSettings.ZoneState,
    homeLayout: HomeLayoutConfig,
    pendingPermissionIssuesCount: Int,
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenHomeLayout: () -> Unit,
    onOpenRinging: () -> Unit,
    onOpenZoneSettings: () -> Unit,
    onOpenReliabilityGuide: () -> Unit,
    onOpenLockScreenTest: () -> Unit,
    onShowDiagnostics: (() -> Unit)?,
    hasStoreUpdate: Boolean = false,
    onOpenAbout: () -> Unit,
) {
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    val themeModeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
    }
    val effectiveSeed = if (themeSeed == ThemeSeed.DYNAMIC && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        ThemeSeed.INDIGO
    } else {
        themeSeed
    }
    val themeSeedLabel = when (effectiveSeed) {
        ThemeSeed.DYNAMIC -> stringResource(R.string.settings_color_dynamic)
        ThemeSeed.INDIGO -> stringResource(R.string.settings_color_indigo)
        ThemeSeed.TERRACOTTA -> stringResource(R.string.settings_color_terracotta)
        ThemeSeed.SAGE -> stringResource(R.string.settings_color_sage)
        ThemeSeed.GRAPHITE -> stringResource(R.string.settings_color_graphite)
    }
    val appearanceSummary = "$themeModeLabel · $themeSeedLabel"

    val enabledWidgetsCount = (if (homeLayout.showNextAlarm) 1 else 0) + homeLayout.contentWidgets.size
    val layoutSummary = stringResource(R.string.settings_summary_layout_count_format, enabledWidgetsCount)

    val vibrateLabel = stringResource(
        if (globalVibrate) R.string.settings_summary_vibrate_on else R.string.settings_summary_vibrate_off,
    )
    val crescendoLabel = if (crescendoSeconds > 0) {
        stringResource(R.string.settings_summary_crescendo_on_format, crescendoSeconds)
    } else {
        stringResource(R.string.settings_summary_crescendo_off)
    }
    val ringingSummary = "$vibrateLabel · $crescendoLabel"

    val zoneSummary = if (zoneState.isAway) {
        stringResource(R.string.settings_summary_zone_away_format, placeName(alarmZone))
    } else {
        placeName(alarmZone)
    }

    val reliabilitySummary = if (pendingPermissionIssuesCount > 0) {
        stringResource(R.string.settings_summary_reliability_pending_format, pendingPermissionIssuesCount)
    } else {
        null
    }

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
                PaneSubTopBar(
                    title = stringResource(R.string.settings_title),
                    onBack = onBack,
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .fadeTopEdge(enabled = scrollState.canScrollBackward)
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SettingsSectionCard(title = stringResource(R.string.settings_section_personalization)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_item_appearance),
                            value = appearanceSummary,
                            onClick = onOpenAppearance,
                        )
                        PaneDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_item_home_layout),
                            value = layoutSummary,
                            onClick = onOpenHomeLayout,
                        )
                    }

                    SettingsSectionCard(title = stringResource(R.string.settings_section_alarms_ringing)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_item_ringing),
                            value = ringingSummary,
                            onClick = onOpenRinging,
                        )
                        PaneDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_item_zone_cleanup),
                            value = zoneSummary,
                            highlightValue = zoneState.isAway,
                            showDot = zoneState.isAway,
                            onClick = onOpenZoneSettings,
                        )
                    }

                    SettingsSectionCard(title = stringResource(R.string.settings_section_reliability_guides)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.reliability_menu_item),
                            value = reliabilitySummary,
                            highlightValue = pendingPermissionIssuesCount > 0,
                            showDot = pendingPermissionIssuesCount > 0,
                            onClick = onOpenReliabilityGuide,
                        )
                        PaneDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_item_lock_test),
                            onClick = onOpenLockScreenTest,
                        )
                    }

                    SettingsSectionCard(title = stringResource(R.string.settings_section_other)) {
                        if (onShowDiagnostics != null) {
                            SettingsLinkRow(
                                label = stringResource(R.string.settings_diagnostics),
                                onClick = onShowDiagnostics,
                            )
                            PaneDivider()
                        }
                        SettingsLinkRow(
                            label = stringResource(R.string.about_menu_item),
                            value = if (hasStoreUpdate) stringResource(R.string.about_update_badge_new) else null,
                            highlightValue = hasStoreUpdate,
                            showDot = hasStoreUpdate,
                            onClick = onOpenAbout,
                        )
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    PaneTonalCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        content()
    }
}

@Composable
internal fun SettingsLinkRow(
    label: String,
    value: String? = null,
    subtitle: String? = null,
    highlightValue: Boolean = false,
    showDot: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, fontSize = 15.sp, color = scheme.onSurface)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (showDot) {
            Box(
                Modifier
                    .padding(start = 8.dp, end = 6.dp)
                    .size(7.dp)
                    .background(scheme.primary, CircleShape),
            )
        }
        if (value != null) {
            Text(
                value,
                fontSize = 13.sp,
                fontWeight = if (highlightValue) FontWeight.Medium else FontWeight.Normal,
                color = if (highlightValue) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = if (showDot) 0.dp else 8.dp, end = 6.dp),
            )
        }
        Icon(
            painter = painterResource(PaneIcons.ChevronRight),
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ThemeSeedPickerRow(
    selected: ThemeSeed,
    onSelect: (ThemeSeed) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val options = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Triple(ThemeSeed.DYNAMIC, stringResource(R.string.settings_color_dynamic), scheme.primary))
        }
        add(Triple(ThemeSeed.INDIGO, stringResource(R.string.settings_color_indigo), Color(0xFF3959A8)))
        add(Triple(ThemeSeed.TERRACOTTA, stringResource(R.string.settings_color_terracotta), Color(0xFF9A452A)))
        add(Triple(ThemeSeed.SAGE, stringResource(R.string.settings_color_sage), Color(0xFF2F6947)))
        add(Triple(ThemeSeed.GRAPHITE, stringResource(R.string.settings_color_graphite), Color(0xFF3E4450)))
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (seed, label, swatch) ->
            val isSelected = selected == seed || (selected == ThemeSeed.DYNAMIC && Build.VERSION.SDK_INT < Build.VERSION_CODES.S && seed == ThemeSeed.INDIGO)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(cardShape(14.dp))
                    .background(if (isSelected) scheme.surfaceContainerHigh else Color.Transparent)
                    .clickable(role = Role.RadioButton, onClickLabel = label) { onSelect(seed) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .then(
                            if (seed == ThemeSeed.DYNAMIC) {
                                Modifier.background(
                                    Brush.sweepGradient(
                                        listOf(
                                            Color(0xFF3959A8),
                                            Color(0xFF2F6947),
                                            Color(0xFFD97706),
                                            Color(0xFF9A452A),
                                            Color(0xFF3959A8),
                                        ),
                                    ),
                                )
                            } else {
                                Modifier.background(swatch)
                            },
                        )
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, scheme.onSurface, CircleShape)
                            } else {
                                Modifier.border(0.75.dp, scheme.paneOutlineHairline, CircleShape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            painter = painterResource(PaneIcons.Check),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White,
                        )
                    }
                }
                Text(
                    text = label,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
