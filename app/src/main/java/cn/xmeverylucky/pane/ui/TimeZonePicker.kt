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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.data.AppSettings
import com.kyant.shapes.RoundedRectangle
import java.time.Instant
import java.time.ZoneId

data class PinnedZone(val id: String, val tag: String)

private data class ZoneOption(
    val id: String,
    val title: String,
    val subtitle: String,
    val offsetSeconds: Int,
)

private fun optionOf(id: String, now: Instant): ZoneOption {
    val zone = ZoneId.of(id)
    val place = placeName(zone)
    val label = zoneLabel(zone, now)
    val localHm = now.atZone(zone).toLocalTime().hm()
    return ZoneOption(
        id = id,
        title = "$place  $id",
        subtitle = "$label · 当地 $localHm",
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
    val now = remember { Instant.now() }
    val all = remember {
        ZoneId.getAvailableZoneIds()
            .asSequence()
            .filter { it.contains('/') && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
            .map { optionOf(it, now) }
            .sortedWith(compareBy({ it.offsetSeconds }, { it.id }))
            .toList()
    }
    val pinnedOptions = remember(pinned) { pinned.distinctBy { it.id }.map { optionOf(it.id, now) to it.tag } }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, all) {
        val q = query.trim()
        if (q.isEmpty()) all
        else all.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    Column(modifier) {
        val searchShape = RoundedRectangle(14.dp)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = Glass.Ink),
            cursorBrush = SolidColor(Glass.Accent),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "搜索时区" },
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
                        Text("搜索：城市英文名 / 中文地名 / +09", fontSize = 13.sp, color = Glass.InkSoft.copy(alpha = 0.7f))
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
                            "全部时区",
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
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { TimeZoneList(selected, followOption, pinned, onSelect, Modifier.height(480.dp)) },
    )
}

private enum class ZoneSettingsTab(val label: String) {
    TEMPORARY("临时切换"),
    HOME("更改常驻"),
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
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        dismissButton = if (zoneState.isAway) {
            {
                TextButton(
                    onClick = {
                        onSwitchBack()
                        onDismiss()
                    },
                ) {
                    Text("切回${placeName(homeZone)}")
                }
            }
        } else {
            null
        },
        title = { Text("时区设置", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(500.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ZoneSettingsTabBar(selected = tab, onSelect = { tab = it })
                val hint = when (tab) {
                    ZoneSettingsTab.TEMPORARY -> if (zoneState.isAway) {
                        "当前临时：${placeName(alarmZone)}（${shortUtcOffset(alarmZone, now)}）· 常驻：${placeName(homeZone)}"
                    } else {
                        "当前按常驻时区「${placeName(alarmZone)} · ${shortUtcOffset(alarmZone, now)}」响铃，出行时可在此临时切换"
                    }
                    ZoneSettingsTab.HOME ->
                        "当前常驻：${placeName(homeZone)}（${shortUtcOffset(homeZone, now)}），修改后默认闹钟将按新常驻时区计算"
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
private fun ZoneSettingsTabBar(
    selected: ZoneSettingsTab,
    onSelect: (ZoneSettingsTab) -> Unit,
) {
    val trackShape = RoundedRectangle(14.dp)
    val itemShape = RoundedRectangle(11.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(Glass.SegmentTrack)
            .border(0.6.dp, Glass.Rim, trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ZoneSettingsTab.entries.forEach { item ->
            val isSelected = item == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(itemShape)
                    .background(if (isSelected) Glass.SegmentActive else Color.Transparent)
                    .then(
                        if (isSelected) Modifier.border(0.6.dp, Glass.Rim, itemShape) else Modifier,
                    )
                    .semantics { this.selected = isSelected }
                    .clickable(role = Role.Tab) { onSelect(item) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item.label,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) Glass.Ink else Glass.InkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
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
