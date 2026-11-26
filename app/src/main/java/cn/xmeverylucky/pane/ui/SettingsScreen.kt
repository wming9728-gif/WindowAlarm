package cn.xmeverylucky.pane.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.ThemeMode
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.time.ZoneId

private val SettingsTopBarHeight = 60.dp

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    globalVibrate: Boolean,
    crescendoSeconds: Int,
    alarmZone: ZoneId,
    hasDisabledOneShots: Boolean,
    onBack: () -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeGlobalVibrate: (Boolean) -> Unit,
    onChangeCrescendoSeconds: (Int) -> Unit,
    onOpenZoneSettings: () -> Unit,
    onDeleteDisabledOneShots: () -> Unit,
    onOpenReliabilityGuide: () -> Unit,
    onShowDiagnostics: (() -> Unit)?,
    onOpenAbout: () -> Unit,
) {
    val context = LocalContext.current
    val backgroundLayer = rememberLayerBackdrop()
    val pageLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val baseTop = Glass.BaseTop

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
                        .padding(start = 20.dp, top = SettingsTopBarHeight + 8.dp, end = 20.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SettingsSectionCard(title = "外观") {
                        Column(
                            Modifier.padding(vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("夜间模式", fontSize = 15.sp, color = Glass.Ink)
                            GlassSegmentedSelector(
                                options = listOf(
                                    ThemeMode.SYSTEM to "跟随系统",
                                    ThemeMode.LIGHT to "浅色",
                                    ThemeMode.DARK to "深色",
                                ),
                                selected = themeMode,
                                onSelect = onChangeThemeMode,
                            )
                        }
                    }

                    SettingsSectionCard(title = "响铃") {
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
                                Text("响铃时震动", fontSize = 15.sp, color = Glass.Ink)
                                Text(
                                    if (globalVibrate) "已开启，由各闹钟自身振动开关控制" else "已关闭，将屏蔽所有闹钟与轻提醒震动",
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
                            Text("铃声渐强", fontSize = 15.sp, color = Glass.Ink)
                            GlassSegmentedSelector(
                                options = listOf(
                                    0 to "关闭",
                                    10 to "10秒",
                                    30 to "30秒",
                                    60 to "60秒",
                                ),
                                selected = crescendoSeconds,
                                onSelect = onChangeCrescendoSeconds,
                            )
                            Text(
                                "仅对全屏闹铃生效：响铃起播时由小到大平滑递增音量，避免突然惊醒",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = Glass.InkSoft,
                            )
                        }
                    }

                    SettingsSectionCard(title = "闹钟与时区") {
                        SettingsLinkRow(
                            label = "时区设置",
                            value = placeName(alarmZone),
                            onClick = onOpenZoneSettings,
                        )
                        if (hasDisabledOneShots) {
                            GlassDivider()
                            SettingsLinkRow(
                                label = "清理已关闭的单次闹钟",
                                onClick = {
                                    onDeleteDisabledOneShots()
                                    Toast.makeText(context, "已清理关闭的单次闹钟", Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    }

                    SettingsSectionCard(title = "帮助与关于") {
                        SettingsLinkRow(
                            label = stringResource(R.string.reliability_menu_item),
                            onClick = onOpenReliabilityGuide,
                        )
                        if (onShowDiagnostics != null) {
                            GlassDivider()
                            SettingsLinkRow(
                                label = "诊断",
                                onClick = onShowDiagnostics,
                            )
                        }
                        GlassDivider()
                        SettingsLinkRow(
                            label = stringResource(R.string.about_menu_item),
                            onClick = onOpenAbout,
                        )
                    }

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
                                1f to baseTop.copy(alpha = 0f),
                            ),
                        )
                    }
                    .windowInsetsPadding(topInsets)
                    .height(SettingsTopBarHeight + 24.dp),
            )
        }
        SettingsTopBar(
            backdrop = pageLayer,
            onBack = onBack,
            modifier = Modifier.windowInsetsPadding(topInsets),
        )
    }
}

@Composable
private fun SettingsTopBar(
    backdrop: Backdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(SettingsTopBarHeight).padding(horizontal = 16.dp)) {
        LiquidButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).height(44.dp),
            backdrop = backdrop,
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            Icon(GlassIcons.ChevronLeft, contentDescription = null, Modifier.size(16.dp))
            Text(stringResource(R.string.about_back), fontSize = 15.sp)
        }
        Text(
            "设置",
            Modifier.align(Alignment.Center),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.InkSoft,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        content()
    }
}

@Composable
private fun SettingsLinkRow(
    label: String,
    value: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp, color = Glass.Ink)
        if (value != null) {
            Text(
                value,
                fontSize = 13.sp,
                color = Glass.InkSoft,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Icon(GlassIcons.ChevronRight, contentDescription = null, Modifier.size(15.dp), tint = Glass.InkSoft)
    }
}
