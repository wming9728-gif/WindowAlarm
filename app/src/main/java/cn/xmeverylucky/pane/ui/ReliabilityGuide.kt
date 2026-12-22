package cn.xmeverylucky.pane.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.PaneCard
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneSubTopBar
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.component.fadeTopEdge
import cn.xmeverylucky.pane.core.designsystem.component.paneBackground
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.core.designsystem.theme.paneOutlineHairline
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.TestRingOutcome
import cn.xmeverylucky.pane.ring.TestRingResult
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.Locale

data class ReliabilityPermissionState(
    val notificationGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val fullScreenGranted: Boolean,
    val batteryIgnoring: Boolean,
    val ringChannelHigh: Boolean,
    val lockScreenPopupFailed: Boolean = false,
    val unusedAppRestrictionsEnabled: Boolean = false,
)

@Composable
fun ReliabilityGuideCards(
    permissions: ReliabilityPermissionState,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAntiFreeze: () -> Unit = {},
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val brandGuide = remember(context) { RegionConfig.oemSupport.brandGuide(context) }

    PaneTonalCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_system),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurfaceVariant,
        )
        SystemPermissionRow(
            title = stringResource(R.string.onboarding_perm_notif_title),
            desc = stringResource(R.string.onboarding_perm_notif_desc),
            granted = permissions.notificationGranted,
            onRequest = onRequestNotification,
        )
        PaneDivider()
        SystemPermissionRow(
            title = stringResource(R.string.onboarding_perm_exact_title),
            desc = stringResource(R.string.onboarding_perm_exact_desc),
            granted = permissions.exactAlarmGranted,
            onRequest = onRequestExactAlarm,
        )
        val showFullScreenRow = Build.VERSION.SDK_INT >= 34 &&
            (!RegionConfig.showBatteryOptimizationGuide || !permissions.fullScreenGranted)
        if (showFullScreenRow) {
            PaneDivider()
            SystemPermissionRow(
                title = stringResource(R.string.onboarding_perm_fullscreen_title),
                desc = stringResource(R.string.onboarding_perm_fullscreen_desc),
                granted = permissions.fullScreenGranted,
                onRequest = onRequestFullScreen,
            )
        }
    }

    PaneTonalCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_oem),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurfaceVariant,
        )
        OemGuideRow(
            title = stringResource(R.string.reliability_bg_title),
            desc = stringResource(R.string.reliability_bg_desc),
            statusBadge = if (RegionConfig.showBatteryOptimizationGuide && permissions.batteryIgnoring) {
                stringResource(R.string.reliability_bg_ignored_badge) to false
            } else {
                null
            },
            actionLabel = stringResource(
                if (RegionConfig.showBatteryOptimizationGuide && permissions.batteryIgnoring) {
                    R.string.reliability_action_check
                } else {
                    R.string.reliability_action_setup
                },
            ),
            onAction = onOpenBackgroundRun,
        )
        PaneDivider()
        OemGuideRow(
            title = stringResource(R.string.reliability_antifreeze_title),
            desc = stringResource(R.string.reliability_antifreeze_desc),
            statusBadge = if (permissions.unusedAppRestrictionsEnabled) {
                stringResource(R.string.reliability_antifreeze_warning) to true
            } else {
                null
            },
            actionLabel = stringResource(R.string.reliability_action_setup),
            onAction = onOpenAntiFreeze,
        )
        PaneDivider()
        OemGuideRow(
            title = stringResource(R.string.reliability_autostart_title),
            desc = stringResource(R.string.reliability_autostart_desc),
            statusBadge = null,
            actionLabel = stringResource(R.string.reliability_action_setup),
            onAction = onOpenAutostart,
        )
        PaneDivider()
        OemGuideRow(
            title = stringResource(R.string.reliability_lockscreen_notif_title),
            desc = stringResource(R.string.reliability_lockscreen_notif_desc),
            statusBadge = if (!permissions.ringChannelHigh) {
                stringResource(R.string.reliability_lockscreen_notif_warning) to true
            } else {
                null
            },
            actionLabel = stringResource(R.string.reliability_action_setup),
            onAction = onOpenLockScreenNotification,
        )
        PaneDivider()
        OemGuideRow(
            title = stringResource(R.string.reliability_bg_popup_title),
            desc = stringResource(R.string.reliability_bg_popup_desc),
            statusBadge = if (permissions.lockScreenPopupFailed) {
                stringResource(R.string.reliability_bg_popup_warning) to true
            } else {
                null
            },
            actionLabel = stringResource(R.string.reliability_action_setup),
            onAction = onOpenBackgroundPopup,
        )
    }

    PaneCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = scheme.surfaceContainer,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_brand_format, brandGuide.brandLabel),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurfaceVariant,
        )
        brandGuide.steps.forEachIndexed { idx, step ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .size(18.dp)
                        .clip(PillShape)
                        .background(scheme.secondaryContainer.copy(alpha = 0.70f))
                        .border(0.6.dp, scheme.paneOutlineHairline, PillShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                }
                Text(
                    step,
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun ReliabilityGuideScreen(
    permissions: ReliabilityPermissionState,
    testScheduledAt: Instant? = null,
    testResult: TestRingResult? = null,
    onOpenLockScreenTest: () -> Unit = {},
    onCancelLockScreenTest: () -> Unit = {},
    onBack: () -> Unit,
    onDone: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAntiFreeze: () -> Unit = {},
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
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
                    title = stringResource(R.string.reliability_title),
                    onBack = onBack,
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .fadeTopEdge(enabled = scrollState.canScrollBackward)
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.reliability_intro),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = scheme.onSurfaceVariant,
                    )

                    LockScreenTestCard(
                        permissions = permissions,
                        scheduledAt = testScheduledAt,
                        result = testResult,
                        onOpenTestGuide = onOpenLockScreenTest,
                        onCancelTest = onCancelLockScreenTest,
                    )

                    ReliabilityGuideCards(
                        permissions = permissions,
                        onRequestNotification = onRequestNotification,
                        onRequestExactAlarm = onRequestExactAlarm,
                        onRequestFullScreen = onRequestFullScreen,
                        onOpenBackgroundRun = onOpenBackgroundRun,
                        onOpenAntiFreeze = onOpenAntiFreeze,
                        onOpenAutostart = onOpenAutostart,
                        onOpenLockScreenNotification = onOpenLockScreenNotification,
                        onOpenBackgroundPopup = onOpenBackgroundPopup,
                    )

                    ReliabilityActionPill(
                        label = stringResource(R.string.reliability_done_button),
                        primary = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(48.dp),
                        onClick = onDone,
                    )

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
    }
}

@Composable
private fun LockScreenTestCard(
    permissions: ReliabilityPermissionState,
    scheduledAt: Instant?,
    result: TestRingResult?,
    onOpenTestGuide: () -> Unit,
    onCancelTest: () -> Unit,
) {
    var remainingSeconds by remember(scheduledAt) { mutableIntStateOf(0) }
    LaunchedEffect(scheduledAt) {
        if (scheduledAt == null) {
            remainingSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val diffMs = scheduledAt.toEpochMilli() - System.currentTimeMillis()
            if (diffMs <= 0L) {
                remainingSeconds = 0
                break
            }
            remainingSeconds = ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            delay(250)
        }
    }

    val outcome = result?.outcome
    val delayText = result?.let { String.format(Locale.US, "%.1f", it.delayMs / 1000.0) }
    val statusBadge: Pair<String, Boolean>? = when {
        permissions.lockScreenPopupFailed || outcome == TestRingOutcome.FAILED_LOCKED ->
            stringResource(R.string.reliability_test_badge_failed) to true
        outcome == TestRingOutcome.DELAYED && delayText != null ->
            stringResource(R.string.reliability_test_badge_delayed_format, delayText) to true
        outcome == TestRingOutcome.PASSED_LOCKED ->
            stringResource(R.string.reliability_test_badge_passed) to false
        outcome == TestRingOutcome.PASSED_UNLOCKED ->
            stringResource(R.string.reliability_test_badge_unlocked) to true
        else -> null
    }
    val missingBasePermission = !permissions.notificationGranted ||
        !permissions.exactAlarmGranted ||
        (Build.VERSION.SDK_INT >= 34 && !permissions.fullScreenGranted)

    val scheme = MaterialTheme.colorScheme
    PaneTonalCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = scheme.paneCardFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.reliability_test_title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
        )
        if (remainingSeconds > 0) {
            Text(
                stringResource(R.string.reliability_test_countdown_format, remainingSeconds),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.primary,
            )
            Text(
                stringResource(R.string.reliability_test_waiting_hint),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ReliabilityActionPill(
                    label = stringResource(R.string.reliability_test_enter),
                    primary = false,
                    modifier = Modifier.height(36.dp),
                    onClick = onOpenTestGuide,
                )
                TextButton(
                    onClick = onCancelTest,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.reliability_test_cancel), fontSize = 13.sp, color = scheme.onSurfaceVariant)
                }
            }
        } else {
            Text(
                stringResource(R.string.reliability_test_desc),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
            if (statusBadge != null) {
                StatusBadge(text = statusBadge.first, isWarning = statusBadge.second)
            }
            if (missingBasePermission) {
                Text(
                    stringResource(R.string.reliability_test_permission_hint),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = scheme.error,
                )
            }
            ReliabilityActionPill(
                label = stringResource(R.string.reliability_test_enter),
                primary = true,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                onClick = onOpenTestGuide,
            )
        }
    }
}

@Composable
private fun SystemPermissionRow(
    title: String,
    desc: String,
    granted: Boolean,
    onRequest: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
            Text(desc, fontSize = 12.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
        }
        if (granted) {
            StatusBadge(text = stringResource(R.string.onboarding_perm_granted), isWarning = false)
        } else {
            ReliabilityActionPill(
                label = stringResource(R.string.onboarding_perm_action),
                primary = false,
                modifier = Modifier.height(34.dp),
                onClick = onRequest,
            )
        }
    }
}

@Composable
private fun OemGuideRow(
    title: String,
    desc: String,
    statusBadge: Pair<String, Boolean>?,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
            Text(desc, fontSize = 12.sp, lineHeight = 18.sp, color = scheme.onSurfaceVariant)
            if (statusBadge != null) {
                StatusBadge(text = statusBadge.first, isWarning = statusBadge.second)
            }
        }
        ReliabilityActionPill(
            label = actionLabel,
            primary = false,
            modifier = Modifier.height(34.dp),
            onClick = onAction,
        )
    }
}

@Composable
private fun ReliabilityActionPill(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (primary) scheme.primaryContainer else scheme.secondaryContainer.copy(alpha = 0.70f)
    val fg = if (primary) scheme.onPrimaryContainer else scheme.onSurface
    Box(
        modifier = modifier
            .clip(PillShape)
            .background(bg)
            .then(if (primary) Modifier else Modifier.border(0.6.dp, scheme.paneOutlineHairline, PillShape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (primary) 14.sp else 13.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
internal fun StatusBadge(text: String, isWarning: Boolean) {
    val extended = PaneTheme.extendedColors
    val bg = if (isWarning) extended.warningContainer else extended.successContainer
    val fg = if (isWarning) extended.warning else extended.success
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = fg,
        modifier = Modifier
            .clip(PillShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun ReliabilityGuideScreenPreview() {
    PaneTheme {
        ReliabilityGuideScreen(
            permissions = ReliabilityPermissionState(
                notificationGranted = true,
                exactAlarmGranted = true,
                fullScreenGranted = false,
                batteryIgnoring = false,
                ringChannelHigh = true,
            ),
            onBack = {},
            onDone = {},
            onRequestNotification = {},
            onRequestExactAlarm = {},
            onRequestFullScreen = {},
            onOpenBackgroundRun = {},
            onOpenAutostart = {},
            onOpenLockScreenNotification = {},
            onOpenBackgroundPopup = {},
        )
    }
}
