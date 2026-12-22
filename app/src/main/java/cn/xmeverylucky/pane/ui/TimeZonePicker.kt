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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSingleLineTextField
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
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

    val scheme = MaterialTheme.colorScheme
    Column(modifier) {
        PaneSingleLineTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.timezone_search_placeholder),
            contentDescription = searchA11y,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedRectangle(14.dp),
            fontSize = 14.sp,
            placeholderFontSize = 13.sp,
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
                            color = scheme.onSurfaceVariant,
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
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = cardShape(24.dp),
        containerColor = scheme.paneCardFill,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurface,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        title = { Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = { TimeZoneList(selected, followOption, pinned, onSelect, Modifier.height(480.dp)) },
    )
}

@Composable
private fun ZoneRow(title: String, subtitle: String, tag: String?, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                (if (selected) "✓ " else "") + title,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) scheme.primary else scheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (tag != null) {
                Text(
                    tag,
                    fontSize = 11.sp,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(PillShape)
                        .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                        .border(0.6.dp, scheme.paneOutlineHairline, PillShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(subtitle, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = scheme.onSurfaceVariant)
    }
    PaneDivider()
}
