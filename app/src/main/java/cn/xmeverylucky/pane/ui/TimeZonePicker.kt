package cn.xmeverylucky.pane.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.format.hm
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.format.shortUtcOffset
import cn.xmeverylucky.pane.format.zoneLabel
import com.kyant.shapes.RoundedRectangle
import java.time.Instant
import java.time.ZoneId

private data class ZoneOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val offsetSeconds: Int,
)

private fun optionOf(id: String, now: Instant, localTimePrefix: String): ZoneOption {
    val zone = ZoneId.of(id)
    val place = placeName(zone)
    val label = zoneLabel(zone, now)
    val localHm = now.atZone(zone).toLocalTime().hm()
    return ZoneOption(
        id = id,
        title = "$place  $id",
        subtitle = "$label · $localTimePrefix $localHm",
        offsetSeconds = zone.rules.getOffset(now).totalSeconds,
    )
}

@Composable
fun TimeZoneList(
    selected: String?,
    followOption: Pair<String, String>?,
    pinned: List<PinnedZone>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val localTimePrefix = stringResource(R.string.timezone_local_prefix)
    val now = remember { Instant.now() }
    val all = remember(localTimePrefix) {
        ZoneId.getAvailableZoneIds()
            .asSequence()
            .filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .map { optionOf(it, now, localTimePrefix) }
            .sortedWith(compareBy({ it.offsetSeconds }, { it.id }))
            .toList()
    }
    val pinnedOptions = remember(pinned, localTimePrefix) {
        pinned.distinctBy { it.id }.map { optionOf(it.id, now, localTimePrefix) to it.tag }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, all) {
        val q = query.trim()
        if (q.isEmpty()) all
        else all.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }
    val searchA11y = stringResource(R.string.timezone_search_a11y)

    Column(modifier) {
        val searchShape = RoundedRectangle(14.dp)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = Glass.Ink),
            cursorBrush = SolidColor(Glass.Accent),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = searchA11y },
            decorationBox = { inner ->
                Box(
                    Modifier
                        .height(44.dp)
                        .clip(searchShape)
                        .background(Glass.InputFill)
                        .border(0.8.dp, Glass.Rim, searchShape)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.timezone_search_placeholder),
                            fontSize = 13.sp,
                            color = Glass.InkSoft.copy(alpha = 0.7f),
                        )
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxWidth()) {
            if (query.isBlank()) {
                followOption?.let { (title, subtitle) ->
                    item { ZoneRow(title, subtitle, null, selected == null) { onSelect(null) } }
                }
                items(pinnedOptions, key = { "pin-${it.first.id}" }) { (option, tag) ->
                    ZoneRow(option.title, option.subtitle, tag, selected == option.id) {
                        onSelect(option.id)
                    }
                }
                if (pinnedOptions.isNotEmpty() || followOption != null) {
                    item {
                        Text(
                            stringResource(R.string.timezone_all_header),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Glass.InkSoft,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                }
            }
            items(filtered, key = { it.id }) { option ->
                ZoneRow(option.title, option.subtitle, null, selected == option.id) {
                    onSelect(option.id)
                }
            }
        }
    }
}

@Composable
fun TimeZonePickerDialog(
    title: String,
    selected: String?,
    followOption: Pair<String, String>?,
    pinned: List<PinnedZone>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = cardShape(24.dp),
        containerColor = Glass.SurfaceBase,
        titleContentColor = Glass.Ink,
        textContentColor = Glass.Ink,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { TimeZoneList(selected, followOption, pinned, onSelect, Modifier.height(480.dp)) },
    )
}

private enum class ZoneSettingsTab {
    TEMPORARY,
    HOME,
}

@Composable
fun ZoneSettingsDialog(
    zoneState: AppSettings.ZoneState,
    alarmZone: ZoneId,
    pinned: List<PinnedZone>,
    onDismiss: () -> Unit,
    onSwitchTemporary: (String) -> Unit,
    onChangeHome: (String) -> Unit,
    onSwitchBack: () -> Unit,
) {
    var tab by remember { mutableStateOf(ZoneSettingsTab.TEMPORARY) }
    val now = remember { Instant.now() }
    val homeZone = remember(zoneState.home) { zoneState.home?.let { ZoneId.of(it) } ?: alarmZone }
    val selectedId = if (tab == ZoneSettingsTab.TEMPORARY) zoneState.activeId else zoneState.home

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = cardShape(24.dp),
        containerColor = Glass.SurfaceBase,
        titleContentColor = Glass.Ink,
        textContentColor = Glass.Ink,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        dismissButton = if (zoneState.isAway) {
            {
                TextButton(
                    onClick = {
                        onSwitchBack()
                        onDismiss()
                    },
                ) {
                    Text(stringResource(R.string.zone_switch_back_format, placeName(homeZone)))
                }
            }
        } else {
            null
        },
        title = { Text(stringResource(R.string.settings_zone_title), fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(500.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassSegmentedSelector(
                    options = listOf(
                        ZoneSettingsTab.TEMPORARY to stringResource(R.string.zone_tab_temporary),
                        ZoneSettingsTab.HOME to stringResource(R.string.zone_tab_home),
                    ),
                    selected = tab,
                    onSelect = { tab = it },
                )
                val hint = when (tab) {
                    ZoneSettingsTab.TEMPORARY -> if (zoneState.isAway) {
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
                    ZoneSettingsTab.HOME -> stringResource(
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
                            if (tab == ZoneSettingsTab.TEMPORARY) {
                                onSwitchTemporary(id)
                            } else {
                                onChangeHome(id)
                            }
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        },
    )
}

@Composable
private fun ZoneRow(title: String, subtitle: String, tag: String?, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                (if (selected) "✓ " else "") + title,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) Glass.Accent else Glass.Ink,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (tag != null) {
                Text(
                    tag,
                    fontSize = 11.sp,
                    color = Glass.InkSoft,
                    modifier = Modifier
                        .clip(PillShape)
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, PillShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(subtitle, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = Glass.InkSoft)
    }
    GlassDivider()
}
