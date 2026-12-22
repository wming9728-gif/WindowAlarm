package cn.xmeverylucky.pane.feature.alarm.list

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.format.formatZoneOffsetDiff
import cn.xmeverylucky.pane.format.placeName
import cn.xmeverylucky.pane.ui.permission.PermissionIssue

@Composable
internal fun SystemZoneMismatchBanner(
    mismatch: AppSettings.SystemZoneMismatch,
    horizontalPadding: Dp,
    onUseTemporarily: () -> Unit,
    onUpdateHome: () -> Unit,
    onKeepCurrent: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val systemCity = placeName(mismatch.systemZone)
    val activeCity = placeName(mismatch.activeZone)
    val diffText = formatZoneOffsetDiff(mismatch.offsetDiffSeconds)
    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = extended.warningContainer,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(extended.warning.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(PaneIcons.Globe),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = extended.warning,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.zone_mismatch_title_format, systemCity),
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = extended.warning,
                )
                Text(
                    text = stringResource(R.string.zone_mismatch_desc_format, activeCity, diffText),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurface,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.zone_mismatch_action_temp),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onPrimary,
                modifier = Modifier
                    .clip(PillShape)
                    .background(scheme.primary)
                    .clickable(role = Role.Button, onClick = onUseTemporarily)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Text(
                text = stringResource(R.string.zone_mismatch_action_home),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                modifier = Modifier
                    .clip(PillShape)
                    .background(scheme.paneCardFill)
                    .clickable(role = Role.Button, onClick = onUpdateHome)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.zone_mismatch_action_keep),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(PillShape)
                    .clickable(role = Role.Button, onClick = onKeepCurrent)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
internal fun HomeReliabilityCard(
    issues: List<PermissionIssue>,
    horizontalPadding: Dp,
    onFixNotification: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val onlyNotifMissing = issues.size == 1 && issues.first() == PermissionIssue.NOTIFICATIONS
    val statusText = when {
        onlyNotifMissing -> stringResource(R.string.list_reliability_status_notif)
        issues.isNotEmpty() -> stringResource(R.string.list_reliability_status_issues_format, issues.size)
        else -> stringResource(R.string.list_reliability_status_ok)
    }
    val onClick = if (onlyNotifMissing) onFixNotification else onOpenGuide
    val fill = if (issues.isNotEmpty()) extended.warningContainer else scheme.paneCardFill
    val statusColor = if (issues.isNotEmpty()) extended.warning else scheme.onSurfaceVariant

    PaneTonalCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        shape = cardShape(20.dp),
        fill = fill,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.list_reliability_widget_title),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = statusColor,
                )
            }
            Icon(
                painter = painterResource(PaneIcons.ChevronRight),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = statusColor,
            )
        }
    }
}

@Composable
internal fun EmptyQuickStartSection(
    onQuickCreateWakeUp: () -> Unit,
    onQuickCreateWater: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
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
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.list_empty_subtitle),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        QuickCreatePresetCard(
            iconRes = PaneIcons.Clock,
            iconTint = scheme.onSurface,
            iconBg = scheme.secondaryContainer.copy(alpha = 0.70f),
            title = stringResource(R.string.list_quick_wakeup_title),
            desc = stringResource(R.string.list_quick_wakeup_desc),
            onClick = onQuickCreateWakeUp,
        )

        QuickCreatePresetCard(
            iconRes = PaneIcons.WaterDrop,
            iconTint = extended.water,
            iconBg = extended.waterContainer,
            title = stringResource(R.string.list_quick_water_title),
            desc = stringResource(R.string.list_quick_water_desc),
            onClick = onQuickCreateWater,
        )
    }
}

@Composable
private fun QuickCreatePresetCard(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconBg: Color,
    title: String,
    desc: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    PaneTonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = scheme.paneCardFill,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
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
                    .border(0.6.dp, scheme.paneOutlineHairline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp), tint = iconTint)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                    .border(0.6.dp, scheme.paneOutlineHairline, PillShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(painterResource(PaneIcons.Plus), contentDescription = null, modifier = Modifier.size(12.dp), tint = scheme.onSurface)
                Text(
                    text = stringResource(R.string.list_quick_add_action),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                )
            }
        }
    }
}
