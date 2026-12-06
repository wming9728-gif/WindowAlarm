package cn.xmeverylucky.pane.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.FeatureGuide
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.time.Instant
import java.time.ZoneId

/**
 * 三级设置页：外观与显示（主题模式、主题配色、跟随系统字体）。
 */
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
    val backgroundLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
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
                            Text(stringResource(R.string.settings_theme_label), fontSize = 15.sp, color = Glass.Ink)
                            GlassSegmentedSelector(
                                options = listOf(
                                    ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                                    ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                                    ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                                ),
                                selected = themeMode,
                                onSelect = onChangeThemeMode,
                            )
                        }
                        GlassDivider()
                        Column(
                            Modifier.padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(stringResource(R.string.settings_color_seed_label), fontSize = 15.sp, color = Glass.Ink)
                            ThemeSeedPickerRow(
                                selected = themeSeed,
                                onSelect = onChangeThemeSeed,
                            )
                        }
                        GlassDivider()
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
                                Text(stringResource(R.string.settings_font_follow_system_title), fontSize = 15.sp, color = Glass.Ink)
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
                                    color = Glass.InkSoft,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            GlassSwitch(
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
}

/**
 * 三级设置页：响铃与震动（全局震动、铃声渐强）。
 */
@Composable
fun RingingSettingsScreen(
    globalVibrate: Boolean,
    crescendoSeconds: Int,
    onBack: () -> Unit,
    onChangeGlobalVibrate: (Boolean) -> Unit,
    onChangeCrescendoSeconds: (Int) -> Unit,
) {
    val backgroundLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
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
                                Text(stringResource(R.string.settings_vibrate_title), fontSize = 15.sp, color = Glass.Ink)
                                Text(
                                    stringResource(
                                        if (globalVibrate) {
                                            R.string.settings_vibrate_desc_on
                                        } else {
                                            R.string.settings_vibrate_desc_off
                                        },
                                    ),
                                    fontSize = 12.sp,
                                    color = Glass.InkSoft,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            GlassSwitch(
                                checked = globalVibrate,
                                onCheckedChange = null,
                                interactionSource = vibrateInteraction,
                            )
                        }
                        GlassDivider()
                        Column(
                            Modifier.padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(stringResource(R.string.settings_crescendo_title), fontSize = 15.sp, color = Glass.Ink)
                            GlassSegmentedSelector(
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
                                color = Glass.InkSoft,
                            )
                        }
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

private enum class ZonePageTab {
    TEMPORARY,
    HOME,
}

/**
 * 三级设置页：时区与清理（常驻/临时出行时区切换 + 清理已关闭的一次性闹钟）。
 */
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
) {
    val context = LocalContext.current
    val backgroundLayer = rememberLayerBackdrop()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    var tab by rememberSaveable { mutableStateOf(ZonePageTab.TEMPORARY) }
    val now = remember { Instant.now() }
    val homeZone = remember(zoneState.home, alarmZone) { zoneState.home?.let { ZoneId.of(it) } ?: alarmZone }
    val selectedId = if (tab == ZonePageTab.TEMPORARY) zoneState.activeId else zoneState.home

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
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
                    // 出行中一键切回常驻提示卡
                    if (zoneState.isAway) {
                        GlassLightCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = cardShape(20.dp),
                            fill = Glass.LayoutRowFill,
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
                                color = Glass.Ink,
                            )
                            LiquidButton(
                                onClick = onSwitchBack,
                                modifier = Modifier.fillMaxWidth().height(42.dp),
                                tint = Glass.Accent,
                            ) {
                                Text(
                                    text = stringResource(R.string.zone_switch_back_format, placeName(homeZone)),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    // 主时区选择卡片（可滚动搜索全部时区）
                    GlassLightCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        shape = cardShape(20.dp),
                        fill = Glass.LayoutRowFill,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassSegmentedSelector(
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
                            color = Glass.InkSoft,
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
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.settings_zone_updated_toast_format, placeName(ZoneId.of(id))),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }

                    // 清理已关闭的一次性闹钟
                    if (hasDisabledOneShots) {
                        val clearedToast = stringResource(R.string.settings_clear_oneshots_done)
                        SettingsSectionCard(title = stringResource(R.string.settings_section_cleanup)) {
                            SettingsLinkRow(
                                label = stringResource(R.string.settings_clear_oneshots),
                                onClick = {
                                    onDeleteDisabledOneShots()
                                    Toast.makeText(context, clearedToast, Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

/**
 * 三级设置页：使用引导（重看核心新手引导 + 按需功能引导随时预览 + 重置全部按需引导）。
 */
@Composable
fun GuidesSettingsScreen(
    seenGuides: Set<FeatureGuide>,
    onBack: () -> Unit,
    onReplayCoreOnboarding: () -> Unit,
    onPreviewFeatureGuide: (FeatureGuide) -> Unit,
    onResetAllFeatureGuides: () -> Unit,
) {
    val context = LocalContext.current
    val backgroundLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val seenTag = stringResource(R.string.guides_status_seen)
    val pendingTag = stringResource(R.string.guides_status_pending)
    val resetDoneToast = stringResource(R.string.guides_reset_done_toast)

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(topInsets),
            ) {
                PaneSubTopBar(
                    title = stringResource(R.string.settings_item_guides),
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
                    // 核心新手引导
                    SettingsSectionCard(title = stringResource(R.string.guides_section_core)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.guides_item_core_onboarding),
                            subtitle = stringResource(R.string.guides_item_core_onboarding_desc),
                            onClick = onReplayCoreOnboarding,
                        )
                    }

                    // 4 类按需功能引导随时预览
                    SettingsSectionCard(title = stringResource(R.string.guides_section_features)) {
                        SettingsLinkRow(
                            label = stringResource(R.string.guides_item_lock_test),
                            subtitle = stringResource(R.string.guides_item_lock_test_desc),
                            value = if (FeatureGuide.LOCK_SCREEN_TEST in seenGuides) seenTag else pendingTag,
                            onClick = { onPreviewFeatureGuide(FeatureGuide.LOCK_SCREEN_TEST) },
                        )
                        GlassDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.guides_item_habit),
                            subtitle = stringResource(R.string.guides_item_habit_desc),
                            value = if (FeatureGuide.HABIT_GENTLE in seenGuides) seenTag else pendingTag,
                            onClick = { onPreviewFeatureGuide(FeatureGuide.HABIT_GENTLE) },
                        )
                        GlassDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.guides_item_layout),
                            subtitle = stringResource(R.string.guides_item_layout_desc),
                            value = if (FeatureGuide.HOME_LAYOUT in seenGuides) seenTag else pendingTag,
                            onClick = { onPreviewFeatureGuide(FeatureGuide.HOME_LAYOUT) },
                        )
                        GlassDivider()
                        val advancedSeen = FeatureGuide.EDIT_RANDOM_MODE in seenGuides && FeatureGuide.EDIT_GENTLE_STYLE in seenGuides
                        SettingsLinkRow(
                            label = stringResource(R.string.guides_item_edit_advanced),
                            subtitle = stringResource(R.string.guides_item_edit_advanced_desc),
                            value = if (advancedSeen) seenTag else pendingTag,
                            onClick = { onPreviewFeatureGuide(FeatureGuide.EDIT_RANDOM_MODE) },
                        )
                    }

                    // 重置全部按需引导
                    SettingsSectionCard(title = stringResource(R.string.guides_section_reset)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onResetAllFeatureGuides()
                                    Toast.makeText(context, resetDoneToast, Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.guides_reset_all_title),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = Glass.Accent,
                            )
                            Text(
                                text = stringResource(R.string.guides_reset_all_desc),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = Glass.InkSoft,
                            )
                        }
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}
