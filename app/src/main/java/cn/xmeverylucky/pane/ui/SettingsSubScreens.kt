package cn.xmeverylucky.pane.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LiquidButton
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSegmentedSelector
import cn.xmeverylucky.pane.core.designsystem.component.PaneSubTopBar
import cn.xmeverylucky.pane.core.designsystem.component.PaneSwitch
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

@Composable
fun AppearanceSettingsScreen(
    themeMode: ThemeMode,
    themeSeed: ThemeSeed,
    followSystemFont: Boolean,
    onBack: () -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeThemeSeed: (ThemeSeed) -> Unit,
    onChangeFollowSystemFont: (Boolean) -> Unit,
) {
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
                title = stringResource(R.string.settings_item_appearance),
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
                SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                    Column(
                        Modifier.padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.settings_theme_label), fontSize = 15.sp, color = scheme.onSurface)
                        PaneSegmentedSelector(
                            options = listOf(
                                ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                                ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                                ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                            ),
                            selected = themeMode,
                            onSelect = onChangeThemeMode,
                        )
                    }
                    PaneDivider()
                    Column(
                        Modifier.padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.settings_color_seed_label), fontSize = 15.sp, color = scheme.onSurface)
                        ThemeSeedPickerRow(
                            selected = themeSeed,
                            onSelect = onChangeThemeSeed,
                        )
                    }
                    PaneDivider()
                    val fontInteraction = remember { MutableInteractionSource() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = followSystemFont,
                                interactionSource = fontInteraction,
                                indication = null,
                                role = Role.Switch,
                                onValueChange = onChangeFollowSystemFont,
                            )
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                stringResource(R.string.settings_font_follow_system_title),
                                fontSize = 15.sp,
                                color = scheme.onSurface,
                            )
                            Text(
                                stringResource(
                                    if (followSystemFont) {
                                        R.string.settings_font_follow_system_desc_on
                                    } else {
                                        R.string.settings_font_follow_system_desc_off
                                    },
                                ),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        PaneSwitch(
                            checked = followSystemFont,
                            onCheckedChange = null,
                            interactionSource = fontInteraction,
                        )
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

@Composable
fun RingingSettingsScreen(
    globalVibrate: Boolean,
    crescendoSeconds: Int,
    onBack: () -> Unit,
    onChangeGlobalVibrate: (Boolean) -> Unit,
    onChangeCrescendoSeconds: (Int) -> Unit,
) {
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
                title = stringResource(R.string.settings_item_ringing),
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
                SettingsSectionCard(title = stringResource(R.string.settings_section_ringing)) {
                    val vibrateInteraction = remember { MutableInteractionSource() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(
                                value = globalVibrate,
                                interactionSource = vibrateInteraction,
                                indication = null,
                                role = Role.Switch,
                                onValueChange = onChangeGlobalVibrate,
                            )
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(stringResource(R.string.settings_vibrate_title), fontSize = 15.sp, color = scheme.onSurface)
                            Text(
                                stringResource(
                                    if (globalVibrate) {
                                        R.string.settings_vibrate_desc_on
                                    } else {
                                        R.string.settings_vibrate_desc_off
                                    },
                                ),
                                fontSize = 12.sp,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        PaneSwitch(
                            checked = globalVibrate,
                            onCheckedChange = null,
                            interactionSource = vibrateInteraction,
                        )
                    }
                    PaneDivider()
                    Column(
                        Modifier.padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.settings_crescendo_title), fontSize = 15.sp, color = scheme.onSurface)
                        PaneSegmentedSelector(
                            options = listOf(
                                0 to stringResource(R.string.settings_crescendo_off),
                                10 to stringResource(R.string.settings_crescendo_sec_format, 10),
                                30 to stringResource(R.string.settings_crescendo_sec_format, 30),
                                60 to stringResource(R.string.settings_crescendo_sec_format, 60),
                            ),
                            selected = crescendoSeconds,
                            onSelect = onChangeCrescendoSeconds,
                        )
                        Text(
                            stringResource(R.string.settings_crescendo_desc),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

private enum class ZonePageTab {
    TEMPORARY,
    HOME,
}

@Composable
fun ZoneSettingsScreen(
    zoneState: AppSettings.ZoneState,
    alarmZone: ZoneId,
    pinned: List<PinnedZone>,
    hasDisabledOneShots: Boolean,
    onBack: () -> Unit,
    onSwitchTemporary: (String) -> Unit,
    onChangeHome: (String) -> Unit,
    onSwitchBack: () -> Unit,
    onDeleteDisabledOneShots: () -> Unit,
    onShowMessage: (String) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    var tab by rememberSaveable { mutableStateOf(ZonePageTab.TEMPORARY) }
    val now = remember { Instant.now() }
    val homeZone = remember(zoneState.home, alarmZone) {
        zoneState.home?.let {
            try {
                ZoneId.of(it)
            } catch (_: DateTimeException) {
                null
            }
        } ?: alarmZone
    }
    val selectedId = if (tab == ZonePageTab.TEMPORARY) zoneState.activeId else zoneState.home
    val zoneUpdatedFormat = stringResource(R.string.settings_zone_updated_toast_format)
    val clearedMessage = stringResource(R.string.settings_clear_oneshots_done)

    Box(Modifier.fillMaxSize().paneBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets),
        ) {
            PaneSubTopBar(
                title = stringResource(R.string.settings_item_zone_cleanup),
                onBack = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (zoneState.isAway) {
                    PaneTonalCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = cardShape(20.dp),
                        fill = scheme.paneCardFill,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.zone_hint_temp_away_format,
                                placeName(alarmZone),
                                shortUtcOffset(alarmZone, now),
                                placeName(homeZone),
                            ),
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = scheme.onSurface,
                        )
                        LiquidButton(
                            onClick = onSwitchBack,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            tint = scheme.primary,
                        ) {
                            Text(
                                text = stringResource(R.string.zone_switch_back_format, placeName(homeZone)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                PaneTonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = cardShape(20.dp),
                    fill = scheme.paneCardFill,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PaneSegmentedSelector(
                        options = listOf(
                            ZonePageTab.TEMPORARY to stringResource(R.string.zone_tab_temporary),
                            ZonePageTab.HOME to stringResource(R.string.zone_tab_home),
                        ),
                        selected = tab,
                        onSelect = { tab = it },
                    )
                    val hint = when (tab) {
                        ZonePageTab.TEMPORARY -> if (zoneState.isAway) {
                            stringResource(
                                R.string.zone_hint_temp_away_format,
                                placeName(alarmZone),
                                shortUtcOffset(alarmZone, now),
                                placeName(homeZone),
                            )
                        } else {
                            stringResource(
                                R.string.zone_hint_temp_home_format,
                                placeName(alarmZone),
                                shortUtcOffset(alarmZone, now),
                            )
                        }
                        ZonePageTab.HOME -> stringResource(
                            R.string.zone_hint_change_home_format,
                            placeName(homeZone),
                            shortUtcOffset(homeZone, now),
                        )
                    }
                    Text(
                        hint,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = scheme.onSurfaceVariant,
                    )
                    TimeZoneList(
                        selected = selectedId,
                        followOption = null,
                        pinned = pinned,
                        onSelect = { id ->
                            if (id != null) {
                                if (tab == ZonePageTab.TEMPORARY) {
                                    onSwitchTemporary(id)
                                } else {
                                    onChangeHome(id)
                                }
                                onShowMessage(String.format(zoneUpdatedFormat, placeName(ZoneId.of(id))))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }

                if (hasDisabledOneShots) {
                    SettingsSectionCard(title = stringResource(R.string.settings_section_cleanup)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.settings_clear_oneshots),
                            onClick = {
                                onDeleteDisabledOneShots()
                                onShowMessage(clearedMessage)
                            },
                        )
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}
