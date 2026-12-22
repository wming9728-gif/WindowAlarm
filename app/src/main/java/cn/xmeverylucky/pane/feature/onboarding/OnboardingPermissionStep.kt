package cn.xmeverylucky.pane.feature.onboarding

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LiquidButton
import cn.xmeverylucky.pane.core.designsystem.component.PaneCard
import cn.xmeverylucky.pane.core.designsystem.component.PaneDivider
import cn.xmeverylucky.pane.core.designsystem.component.PaneTonalCard
import cn.xmeverylucky.pane.core.designsystem.component.PillShape
import cn.xmeverylucky.pane.core.designsystem.component.cardShape
import cn.xmeverylucky.pane.core.designsystem.icon.PaneIcons
import cn.xmeverylucky.pane.core.designsystem.theme.PaneTheme
import cn.xmeverylucky.pane.core.designsystem.theme.paneCardFill
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ui.ReliabilityPermissionState

@Composable
internal fun OnboardingPermissionStep(
    permissions: ReliabilityPermissionState,
    onRequestNotification: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestFullScreen: () -> Unit,
    onOpenBackgroundRun: () -> Unit,
    onOpenBackgroundPopup: () -> Unit,
    onOpenAdvancedReliability: () -> Unit,
    onFinish: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    val showBatteryItem = RegionConfig.showBatteryOptimizationGuide
    val showExactItem = !permissions.exactAlarmGranted
    val showFullScreenItem = Build.VERSION.SDK_INT >= 34 && !permissions.fullScreenGranted
    var bgPopupVisited by rememberSaveable { mutableStateOf(false) }

    val allCoreReady = permissions.notificationGranted &&
        (!showBatteryItem || (permissions.batteryIgnoring && bgPopupVisited)) &&
        !showExactItem &&
        !showFullScreenItem

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_step2_title),
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (allCoreReady) {
                        Row(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(extended.successContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                painter = painterResource(PaneIcons.CheckCircle),
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = extended.success,
                            )
                            Text(
                                stringResource(R.string.onboarding_perm_ready),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = extended.success,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.onboarding_step2_subtitle),
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    color = scheme.onSurfaceVariant,
                )
            }

            PaneCard(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape(26.dp),
                fill = scheme.paneCardFill,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OnboardingPermissionRow(
                    iconRes = PaneIcons.Bell,
                    title = stringResource(R.string.onboarding_perm_notif_title),
                    desc = stringResource(R.string.onboarding_perm_simple_notif_desc),
                    granted = permissions.notificationGranted,
                    onRequest = onRequestNotification,
                )

                if (showBatteryItem) {
                    PaneDivider()
                    OnboardingPermissionRow(
                        iconRes = PaneIcons.Shield,
                        title = stringResource(R.string.reliability_bg_title),
                        desc = stringResource(R.string.onboarding_perm_simple_bg_desc),
                        granted = permissions.batteryIgnoring,
                        onRequest = onOpenBackgroundRun,
                    )
                    PaneDivider()
                    OnboardingPermissionRow(
                        iconRes = PaneIcons.BellCheck,
                        title = stringResource(R.string.lock_test_oem_popup_title),
                        desc = stringResource(R.string.onboarding_perm_simple_popup_desc),
                        granted = bgPopupVisited && !permissions.lockScreenPopupFailed,
                        grantedLabel = stringResource(R.string.onboarding_perm_visited),
                        allowClickWhenGranted = true,
                        onRequest = {
                            bgPopupVisited = true
                            onOpenBackgroundPopup()
                        },
                    )
                }

                if (showExactItem) {
                    PaneDivider()
                    OnboardingPermissionRow(
                        iconRes = PaneIcons.Clock,
                        title = stringResource(R.string.onboarding_perm_exact_title),
                        desc = stringResource(R.string.onboarding_perm_exact_desc),
                        granted = false,
                        onRequest = onRequestExactAlarm,
                    )
                }

                if (showFullScreenItem) {
                    PaneDivider()
                    OnboardingPermissionRow(
                        iconRes = PaneIcons.BellCheck,
                        title = stringResource(R.string.onboarding_perm_fullscreen_title),
                        desc = stringResource(R.string.onboarding_perm_fullscreen_desc),
                        granted = false,
                        onRequest = onRequestFullScreen,
                    )
                }
            }

            if (showBatteryItem) {
                PaneTonalCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = cardShape(20.dp),
                    fill = scheme.surfaceContainer,
                    onClick = onOpenAdvancedReliability,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_perm_advanced_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_perm_advanced_desc),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            painter = painterResource(PaneIcons.ChevronRight),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LiquidButton(
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            tint = scheme.primary,
        ) {
            Text(
                text = stringResource(R.string.onboarding_step3_enter_pane),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (!allCoreReady) {
            TextButton(
                onClick = onFinish,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_step2_skip),
                    fontSize = 13.5.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    @DrawableRes iconRes: Int,
    title: String,
    desc: String,
    granted: Boolean,
    grantedLabel: String = stringResource(R.string.onboarding_perm_granted),
    allowClickWhenGranted: Boolean = false,
    onRequest: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = PaneTheme.extendedColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (granted) extended.successContainer else scheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (granted) PaneIcons.CheckCircle else iconRes),
                contentDescription = null,
                modifier = Modifier.size(19.dp),
                tint = if (granted) extended.success else scheme.primary,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Text(
                text = desc,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceVariant,
            )
        }
        if (granted) {
            Text(
                text = grantedLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = extended.success,
                modifier = Modifier
                    .clip(PillShape)
                    .background(extended.successContainer)
                    .then(
                        if (allowClickWhenGranted) {
                            Modifier.clickable(role = Role.Button, onClick = onRequest)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        } else {
            LiquidButton(
                onClick = onRequest,
                modifier = Modifier.height(36.dp),
                tint = scheme.primary,
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_perm_action),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
