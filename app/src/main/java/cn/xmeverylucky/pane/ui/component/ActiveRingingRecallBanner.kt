package cn.xmeverylucky.pane.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.ring.RingService

@Composable
internal fun ActiveRingingRecallBanner(
    ringing: RingService.Ringing?,
    alarms: List<Alarm>,
    onOpenRingScreen: (Long) -> Unit,
    onStopRinging: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val defaultAlarmLabel = stringResource(R.string.alarm_default_label)
    val testTitle = stringResource(R.string.lock_test_screen_title)
    var lastRinging by remember { mutableStateOf(ringing) }
    if (ringing != null) {
        lastRinging = ringing
    }
    AnimatedVisibility(
        visible = ringing != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier,
    ) {
        val current = ringing ?: lastRinging ?: return@AnimatedVisibility
        val isTest = current.alarmId == RingService.TEST_ALARM_ID
        val isSafeguard = current.behavior.isFinalWindowSafeguard
        val alarmLabel = if (isTest) {
            testTitle
        } else {
            alarms.firstOrNull { it.id == current.alarmId }?.label?.ifBlank { defaultAlarmLabel } ?: defaultAlarmLabel
        }
        val bannerShape = cardShape(20.dp)
        val containerColor = if (PaneTheme.extendedColors.isDark) Color(0xFF991B1B) else Color(0xFFB3261E)
        val contentColor = Color.White
        val subContentColor = Color.White.copy(alpha = 0.86f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, bannerShape, spotColor = Color.Black.copy(alpha = 0.28f))
                .clip(bannerShape)
                .background(containerColor)
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), bannerShape)
                .clickable(role = Role.Button) { onOpenRingScreen(current.alarmId) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(PaneIcons.Bell),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = contentColor,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.ring_recall_banner_title_format, alarmLabel),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        if (isSafeguard) {
                            R.string.ring_recall_banner_safeguard_subtitle
                        } else {
                            R.string.ring_recall_banner_subtitle
                        },
                    ),
                    fontSize = 12.sp,
                    color = subContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .clip(PillShape)
                    .background(Color.White)
                    .clickable(role = Role.Button) {
                        if (isSafeguard) onOpenRingScreen(current.alarmId) else onStopRinging(current.alarmId)
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (isSafeguard) R.string.ring_recall_banner_open else R.string.ring_recall_banner_stop,
                    ),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = containerColor,
                    maxLines = 1,
                )
            }
        }
    }
}
