package cn.xmeverylucky.pane.feature.alarm.list

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneShadowColor
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.format.formatRemainingSummary
import com.kyant.shapes.RoundedRectangle
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun HomeTopHeroHeader(
    showNextAlarm: Boolean,
    upcoming: Pair<Alarm, Instant>?,
    now: Instant,
    appZone: ZoneId,
    horizontalInset: Dp,
    onOpenLayoutEditor: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val layoutA11y = stringResource(R.string.list_nav_layout)
    val settingsA11y = stringResource(R.string.settings_title)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalInset)
            .padding(top = 8.dp, bottom = if (showNextAlarm) 10.dp else 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.list_nav_alarms),
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            HomeIconAction(
                iconRes = PaneIcons.LayoutGrid,
                contentDescription = layoutA11y,
                onClick = onOpenLayoutEditor,
            )
            HomeIconAction(
                iconRes = PaneIcons.Settings,
                contentDescription = settingsA11y,
                onClick = onOpenSettings,
            )
        }

        if (showNextAlarm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .padding(top = 2.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (upcoming == null) {
                    Text(
                        text = stringResource(R.string.list_next_alarm_none_short),
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    val (alarm, at) = upcoming
                    val snoozing = alarm.snoozeAt != null && at.toEpochMilli() == alarm.snoozeAt
                    val remaining = formatRemainingSummary(now, at)
                    val heroTitle = if (remaining.isSoon) {
                        remaining.text
                    } else {
                        stringResource(R.string.list_hero_rings_in_format, remaining.text)
                    }
                    val snoozePrefix = if (snoozing) stringResource(R.string.list_snoozing_prefix) else ""
                    val compactTime = formatCompactNextAlarm(at, now, appZone)
                    val subParts = listOfNotNull(
                        (snoozePrefix + compactTime).ifBlank { null },
                        alarm.label.ifBlank { null },
                    ).joinToString(" · ")

                    Text(
                        text = heroTitle,
                        fontSize = 26.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subParts,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (snoozing) scheme.primary else scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeIconAction(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (pressed) 0.62f else 1f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            tint = iconTint,
        )
    }
}

@Composable
internal fun HomeFloatingAddButton(
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = PaneTheme.extendedColors.isDark
    val shadowColor = scheme.paneShadowColor
    val newAlarmA11y = stringResource(R.string.list_nav_new_alarm)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "fabScale",
    )
    val fabShape = RoundedRectangle(18.dp)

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
                onClickLabel = newAlarmA11y,
                onClick = onClick,
            )
            .semantics { contentDescription = newAlarmA11y },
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
