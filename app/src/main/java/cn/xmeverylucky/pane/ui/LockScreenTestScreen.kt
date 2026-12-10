package cn.xmeverylucky.pane.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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

private val TestTopBarHeight = 60.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LockScreenTestScreen(
    permissions: ReliabilityPermissionState,
    scheduledAt: Instant?,
    testResult: TestRingResult?,
    onBack: () -> Unit,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val backgroundLayer = rememberLayerBackdrop()
    val scrollState = rememberScrollState()
    val topInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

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

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backgroundLayer).glassBackground(EditGlows))
        CompositionLocalProvider(LocalGlassBackdrop provides backgroundLayer) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(topInsets),
            ) {
                PaneSubTopBar(
                    title = stringResource(R.string.lock_test_screen_title),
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
                        stringResource(R.string.lock_test_screen_intro),
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = Glass.InkSoft,
                    )

                    if (remainingSeconds > 0) {
                        CountdownCard(
                            remainingSeconds = remainingSeconds,
                            onCancel = onCancelTest,
                        )
                    } else if (testResult != null || permissions.lockScreenPopupFailed) {
                        TestResultCard(
                            permissions = permissions,
                            testResult = testResult,
                            onRequestNotification = onRequestNotification,
                            onRequestExactAlarm = onRequestExactAlarm,
                            onRequestFullScreen = onRequestFullScreen,
                            onOpenBackgroundRun = onOpenBackgroundRun,
                            onOpenAutostart = onOpenAutostart,
                            onOpenBackgroundPopup = onOpenBackgroundPopup,
                        )
                    }

                    PreTestChecklistCard(
                        permissions = permissions,
                        testResult = testResult,
                        onRequestNotification = onRequestNotification,
                        onRequestExactAlarm = onRequestExactAlarm,
                        onRequestFullScreen = onRequestFullScreen,
                        onOpenBackgroundPopup = onOpenBackgroundPopup,
                    )

                    TestStepsCard()

                    HardwareKeyGuideCard(showTestFootnote = true)

                    if (remainingSeconds == 0) {
                        LiquidButton(
                            onClick = onStartTest,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp),
                            tint = Glass.Accent,
                        ) {
                            Text(
                                stringResource(
                                    if (testResult != null) R.string.lock_test_restart else R.string.reliability_test_start,
                                ),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

@Composable
private fun CountdownCard(remainingSeconds: Int, onCancel: () -> Unit) {
    GlassLightCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = Glass.HomeCardOnFill,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "$remainingSeconds",
                style = clockStyle(64.sp, FontWeight.ExtraLight),
                color = Glass.Ink,
            )
            Text(
                stringResource(R.string.lock_test_countdown_seconds_label),
                Modifier.padding(bottom = 10.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Glass.InkSoft,
            )
        }
        Text(
            stringResource(R.string.reliability_test_waiting_hint),
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            color = Glass.InkSoft,
        )
        TextButton(
            onClick = onCancel,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
        ) {
            Text(stringResource(R.string.reliability_test_cancel), fontSize = 14.sp, color = Glass.Danger)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestResultCard(
    permissions: ReliabilityPermissionState,
    testResult: TestRingResult?,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenAutostart: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val effectiveOutcome = when {
        permissions.lockScreenPopupFailed -> TestRingOutcome.FAILED_LOCKED
        else -> testResult?.outcome ?: TestRingOutcome.FAILED_LOCKED
    }
    val delayText = String.format(Locale.US, "%.1f", (testResult?.delayMs ?: 0L) / 1000.0)
    val (badgeText, isWarning, desc) = when (effectiveOutcome) {
        TestRingOutcome.PASSED_LOCKED -> Triple(
            stringResource(R.string.reliability_test_badge_passed),
            false,
            stringResource(R.string.lock_test_result_passed_desc_format, delayText),
        )
        TestRingOutcome.DELAYED -> Triple(
            stringResource(R.string.reliability_test_badge_delayed_format, delayText),
            true,
            stringResource(R.string.lock_test_result_delayed_desc_format, delayText),
        )
        TestRingOutcome.PASSED_UNLOCKED -> Triple(
            stringResource(R.string.reliability_test_badge_unlocked),
            true,
            stringResource(R.string.lock_test_result_unlocked_desc),
        )
        TestRingOutcome.FAILED_LOCKED -> Triple(
            stringResource(R.string.reliability_test_badge_failed),
            true,
            stringResource(R.string.lock_test_result_failed_desc),
        )
    }

    val isCnOem = RegionConfig.showBatteryOptimizationGuide
    val missingItems = buildList<Pair<String, (() -> Unit)?>> {
        if (!permissions.notificationGranted) {
            add(stringResource(R.string.lock_test_missing_notif) to onRequestNotification)
        }
        if (!permissions.exactAlarmGranted) {
            add(stringResource(R.string.lock_test_missing_exact) to onRequestExactAlarm)
        }
        if (Build.VERSION.SDK_INT >= 34 && !permissions.fullScreenGranted) {
            add(stringResource(R.string.lock_test_missing_fullscreen) to onRequestFullScreen)
        }
        if (!permissions.ringChannelHigh) {
            add(stringResource(R.string.lock_test_missing_channel) to onRequestNotification)
        }
        if (isCnOem && !permissions.batteryIgnoring) {
            add(stringResource(R.string.lock_test_missing_battery) to onOpenBackgroundRun)
        }
        if (isCnOem && effectiveOutcome == TestRingOutcome.FAILED_LOCKED) {
            add(stringResource(R.string.lock_test_missing_oem_popup) to onOpenBackgroundPopup)
        }
        if (isCnOem && effectiveOutcome == TestRingOutcome.DELAYED) {
            add(stringResource(R.string.lock_test_missing_autostart) to onOpenAutostart)
        }
    }

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.lock_test_result_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        StatusBadge(text = badgeText, isWarning = isWarning)
        Text(desc, fontSize = 12.5.sp, lineHeight = 19.sp, color = Glass.Ink)

        if (missingItems.isNotEmpty()) {
            GlassDivider()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.lock_test_missing_section_title),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.Danger,
                )
                missingItems.forEach { (label, action) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "• $label",
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = Glass.Ink,
                        )
                        if (action != null) {
                            QuickFixButton(stringResource(R.string.onboarding_perm_action), action)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFixButton(label: String, onClick: () -> Unit) {
    LiquidButton(
        onClick = onClick,
        modifier = Modifier.height(34.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PreTestChecklistCard(
    permissions: ReliabilityPermissionState,
    testResult: TestRingResult?,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
) {
    val isCnOem = RegionConfig.showBatteryOptimizationGuide
    val oemPopupVerified = testResult?.outcome == TestRingOutcome.PASSED_LOCKED && !permissions.lockScreenPopupFailed
    val oemPopupFailed = permissions.lockScreenPopupFailed || testResult?.outcome == TestRingOutcome.FAILED_LOCKED

    GlassCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(26.dp),
        fill = Glass.FillSoft,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.lock_test_checklist_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        ChecklistRow(
            title = stringResource(R.string.onboarding_perm_notif_title),
            granted = permissions.notificationGranted,
            onRequest = onRequestNotification,
        )
        GlassDivider()
        ChecklistRow(
            title = stringResource(R.string.onboarding_perm_exact_title),
            granted = permissions.exactAlarmGranted,
            onRequest = onRequestExactAlarm,
        )
        // 国产 ROM 下原生 canUseFullScreenIntent 默认返回 true，容易造成假绿灯误导；仅未授予时提示
        if (Build.VERSION.SDK_INT >= 34 && (!isCnOem || !permissions.fullScreenGranted)) {
            GlassDivider()
            ChecklistRow(
                title = stringResource(R.string.onboarding_perm_fullscreen_title),
                granted = permissions.fullScreenGranted,
                onRequest = onRequestFullScreen,
            )
            if (!permissions.fullScreenGranted) {
                Text(
                    stringResource(R.string.lock_test_fullscreen_warning),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = Glass.Danger,
                )
            }
        }
        if (isCnOem) {
            GlassDivider()
            ChecklistRow(
                title = stringResource(R.string.lock_test_oem_popup_title),
                granted = oemPopupVerified,
                grantedLabel = stringResource(R.string.lock_test_oem_popup_verified),
                onRequest = onOpenBackgroundPopup,
            )
            if (oemPopupFailed) {
                Text(
                    stringResource(R.string.lock_test_oem_popup_failed_hint),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = Glass.Danger,
                )
            } else if (!oemPopupVerified) {
                Text(
                    stringResource(R.string.lock_test_oem_popup_unverified_hint),
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = Glass.InkSoft,
                )
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    granted: Boolean,
    grantedLabel: String = stringResource(R.string.onboarding_perm_granted),
    onRequest: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.Ink,
        )
        if (granted) {
            StatusBadge(text = grantedLabel, isWarning = false)
        } else {
            LiquidButton(
                onClick = onRequest,
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
            ) {
                Text(stringResource(R.string.onboarding_perm_action), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun TestStepsCard() {
    val steps = listOf(
        stringResource(R.string.lock_test_step_1),
        stringResource(R.string.lock_test_step_2),
        stringResource(R.string.lock_test_step_3),
    )
    GlassLightCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = Glass.LayoutRowFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.lock_test_steps_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        steps.forEachIndexed { idx, step ->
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
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = Glass.Ink,
                )
            }
        }
    }
}

@Composable
internal fun HardwareKeyGuideCard(
    showTestFootnote: Boolean = false,
) {
    val items = listOf(
        stringResource(R.string.hardware_key_power_label) to stringResource(R.string.hardware_key_power_action),
        stringResource(R.string.hardware_key_vol_up_label) to stringResource(R.string.hardware_key_vol_up_action),
        stringResource(R.string.hardware_key_vol_down_label) to stringResource(R.string.hardware_key_vol_down_action),
    )
    GlassLightCard(
        Modifier.fillMaxWidth(),
        shape = cardShape(20.dp),
        fill = Glass.LayoutRowFill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.hardware_key_guide_title),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Glass.InkSoft,
        )
        items.forEachIndexed { idx, (keyLabel, actionLabel) ->
            if (idx > 0) GlassDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    keyLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                    modifier = Modifier
                        .clip(PillShape)
                        .background(Glass.Chip)
                        .border(0.6.dp, Glass.Rim, PillShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
                Text(
                    actionLabel,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Glass.Ink,
                )
            }
        }
        if (showTestFootnote) {
            Text(
                stringResource(R.string.hardware_key_guide_footnote),
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = Glass.InkSoft,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun LockScreenTestScreenPreview() {
    GlassTheme {
        LockScreenTestScreen(
            permissions = ReliabilityPermissionState(
                notificationGranted = true,
                exactAlarmGranted = true,
                fullScreenGranted = false,
                batteryIgnoring = true,
                ringChannelHigh = true,
                lockScreenPopupFailed = false,
            ),
            scheduledAt = null,
            testResult = TestRingResult(TestRingOutcome.DELAYED, 4300L),
            onBack = {},
            onStartTest = {},
            onCancelTest = {},
            onRequestNotification = {},
            onRequestExactAlarm = {},
            onRequestFullScreen = {},
            onOpenBackgroundRun = {},
            onOpenAutostart = {},
            onOpenBackgroundPopup = {},
        )
    }
}
