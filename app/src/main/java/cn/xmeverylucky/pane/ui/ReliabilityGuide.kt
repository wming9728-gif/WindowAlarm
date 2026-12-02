package cn.xmeverylucky.pane.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.TestRingOutcome
import cn.xmeverylucky.pane.ring.TestRingResult
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.Locale

private val GuideTopBarHeight = 60.dp

data class ReliabilityPermissionState(
    val notificationGranted: Boolean,
    val exactAlarmGranted: Boolean,
    val fullScreenGranted: Boolean,
    val batteryIgnoring: Boolean,
    val ringChannelHigh: Boolean,
    val lockScreenPopupFailed: Boolean = false,
)

@Composable
fun ReliabilityGuideCards(
    permissions: ReliabilityPermissionState,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val context = LocalContext.current
    val brandGuide = remember(context) { RegionConfig.oemSupport.brandGuide(context) }

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_system),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        SystemPermissionRow(
            title = stringResource(R.string.onboarding_perm_notif_title),
            desc = stringResource(R.string.onboarding_perm_notif_desc),
            granted = permissions.notificationGranted,
            onRequest = onRequestNotification,
        )
        GlassDivider()
        SystemPermissionRow(
            title = stringResource(R.string.onboarding_perm_exact_title),
            desc = stringResource(R.string.onboarding_perm_exact_desc),
            granted = permissions.exactAlarmGranted,
            onRequest = onRequestExactAlarm,
        )
        if (Build.VERSION.SDK_INT >= 34) {
            GlassDivider()
            SystemPermissionRow(
                title = stringResource(R.string.onboarding_perm_fullscreen_title),
                desc = stringResource(R.string.onboarding_perm_fullscreen_desc),
                granted = permissions.fullScreenGranted,
                onRequest = onRequestFullScreen,
            )
        }
    }

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_oem),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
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
        GlassDivider()
        OemGuideRow(
            title = stringResource(R.string.reliability_autostart_title),
            desc = stringResource(R.string.reliability_autostart_desc),
            statusBadge = null,
            actionLabel = stringResource(R.string.reliability_action_setup),
            onAction = onOpenAutostart,
        )
        GlassDivider()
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
        GlassDivider()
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

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(24.dp),
        fill = Glass.FillSubtle,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.reliability_section_brand_format, brandGuide.brandLabel),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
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
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, PillShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Glass.Ink)
                }
                Text(
                    step,
                    modifier = Modifier.weight(1f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Glass.Ink,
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
    onOpenAutostart: () -> Unit,
    onOpenLockScreenNotification: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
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
                        .padding(start = 20.dp, top = GuideTopBarHeight + 8.dp, end = 20.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        stringResource(R.string.reliability_intro),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Glass.InkSoft,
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
                        onOpenAutostart = onOpenAutostart,
                        onOpenLockScreenNotification = onOpenLockScreenNotification,
                        onOpenBackgroundPopup = onOpenBackgroundPopup,
                    )

                    LiquidButton(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp),
                        tint = Glass.Accent,
                    ) {
                        Text(
                            stringResource(R.string.reliability_done_button),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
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
                    .height(GuideTopBarHeight + 24.dp),
            )
        }
        ReliabilityTopBar(
            backdrop = pageLayer,
            onBack = onBack,
            modifier = Modifier.windowInsetsPadding(topInsets),
        )
    }
}

@Composable
private fun ReliabilityTopBar(
    backdrop: Backdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(GuideTopBarHeight).padding(horizontal = 16.dp)) {
        LiquidButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.CenterStart).height(44.dp),
            backdrop = backdrop,
            contentPadding = PaddingValues(start = 14.dp, end = 18.dp),
        ) {
            Icon(GlassIcons.ChevronLeft, contentDescription = null, Modifier.size(16.dp))
            Text(stringResource(R.string.about_back), fontSize = 16.sp)
        }
        Text(
            stringResource(R.string.reliability_title),
            Modifier.align(Alignment.Center),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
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

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.reliability_test_title),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = Glass.Ink,
        )
        if (remainingSeconds > 0) {
            Text(
                stringResource(R.string.reliability_test_countdown_format, remainingSeconds),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Glass.Accent,
            )
            Text(
                stringResource(R.string.reliability_test_waiting_hint),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiquidButton(
                    onClick = onOpenTestGuide,
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) {
                    Text(stringResource(R.string.reliability_test_enter), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
                TextButton(
                    onClick = onCancelTest,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.reliability_test_cancel), fontSize = 13.sp, color = Glass.InkSoft)
                }
            }
        } else {
            Text(
                stringResource(R.string.reliability_test_desc),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = Glass.InkSoft,
            )
            if (statusBadge != null) {
                StatusBadge(text = statusBadge.first, isWarning = statusBadge.second)
            }
            if (missingBasePermission) {
                Text(
                    stringResource(R.string.reliability_test_permission_hint),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = Glass.Danger,
                )
            }
            LiquidButton(
                onClick = onOpenTestGuide,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                tint = Glass.Accent,
            ) {
                Text(
                    stringResource(R.string.reliability_test_enter),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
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
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Glass.Ink)
            Text(desc, fontSize = 12.sp, lineHeight = 18.sp, color = Glass.InkSoft)
        }
        if (granted) {
            StatusBadge(text = stringResource(R.string.onboarding_perm_granted), isWarning = false)
        } else {
            LiquidButton(
                onClick = onRequest,
                modifier = Modifier.height(34.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(stringResource(R.string.onboarding_perm_action), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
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
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Glass.Ink)
            Text(desc, fontSize = 12.sp, lineHeight = 18.sp, color = Glass.InkSoft)
            if (statusBadge != null) {
                StatusBadge(text = statusBadge.first, isWarning = statusBadge.second)
            }
        }
        LiquidButton(
            onClick = onAction,
            modifier = Modifier.height(34.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
        ) {
            Text(actionLabel, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
internal fun StatusBadge(text: String, isWarning: Boolean) {
    val bg = if (isWarning) Glass.WarningFill else Glass.SuccessFill
    val fg = if (isWarning) Glass.WarningInk else Glass.SuccessInk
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
    GlassTheme {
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
