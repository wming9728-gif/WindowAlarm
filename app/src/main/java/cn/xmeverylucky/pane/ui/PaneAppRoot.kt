package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.BuildConfig
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.designsystem.component.LocalPaneSnackbarHost
import cn.xmeverylucky.pane.core.designsystem.component.PaneLiquidGlassNavBar
import cn.xmeverylucky.pane.core.designsystem.component.showPaneSnackbar
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.feature.onboarding.OnboardingScreen
import cn.xmeverylucky.pane.ring.RingActivity
import cn.xmeverylucky.pane.ring.RingService
import cn.xmeverylucky.pane.ui.component.ActiveRingingRecallBanner
import cn.xmeverylucky.pane.ui.navigation.PaneDestination
import cn.xmeverylucky.pane.ui.navigation.PaneNavGraph
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun PaneAppRoot(
    activity: Activity,
    permissionSnapshot: PermissionSnapshot,
    testRingScheduledAt: Instant?,
    pendingRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {},
    onUpdateTestRingScheduledAt: (Instant?) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onExitApp: () -> Unit,
    viewModel: PaneAppViewModel = hiltViewModel(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()

    val privacyAccepted by viewModel.privacyAccepted.collectAsStateWithLifecycle()
    val revokedAlarmsNotice by viewModel.revokedAlarmsNotice.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val habitRecords by viewModel.habitRecords.collectAsStateWithLifecycle()
    val zoneState by viewModel.zoneState.collectAsStateWithLifecycle()
    val dismissedZoneMismatchId by viewModel.dismissedSystemZoneMismatchId.collectAsStateWithLifecycle()
    val globalVibrate by viewModel.globalVibrate.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val themeSeed by viewModel.themeSeed.collectAsStateWithLifecycle()
    val followSystemFont by viewModel.followSystemFont.collectAsStateWithLifecycle()
    val crescendoSeconds by viewModel.crescendoSeconds.collectAsStateWithLifecycle()
    val homeLayout by viewModel.homeLayout.collectAsStateWithLifecycle()
    val worldClockZones by viewModel.worldClockZones.collectAsStateWithLifecycle()
    val timerSnapshot by viewModel.timerSnapshot.collectAsStateWithLifecycle()
    val testResult by viewModel.testRingResult.collectAsStateWithLifecycle()
    val activeRinging by viewModel.activeRinging.collectAsStateWithLifecycle()
    val availableUpdateVersion by viewModel.availableUpdateVersion.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val pendingUpdatePrompt by viewModel.pendingUpdatePrompt.collectAsStateWithLifecycle()

    val homeListState = rememberLazyListState()
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }
    var showGentleNotificationPrompt by rememberSaveable { mutableStateOf(false) }
    var showRevokedNoticeDialog by rememberSaveable { mutableStateOf(false) }
    var openReliabilityAfterOnboarding by rememberSaveable { mutableStateOf(false) }
    var hasBottomMainNav by remember { mutableStateOf(false) }
    var systemZoneId by remember { mutableStateOf(ZoneId.systemDefault().id) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemZoneId = ZoneId.systemDefault().id
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val tzReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                systemZoneId = ZoneId.systemDefault().id
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                activity,
                tzReceiver,
                IntentFilter(Intent.ACTION_TIMEZONE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { activity.unregisterReceiver(tzReceiver) }
        }
    }

    val reliabilityPermissions = remember(permissionSnapshot) {
        permissionSnapshot.toReliabilityState()
    }
    val alarmZone = remember(zoneState) { viewModel.alarmZone() }
    val systemZoneMismatch = remember(zoneState, alarmZone, dismissedZoneMismatchId, systemZoneId) {
        val currentSystemZone = runCatching { ZoneId.of(systemZoneId) }.getOrElse { ZoneId.systemDefault() }
        AppSettings.detectSystemZoneMismatch(
            zoneState = zoneState,
            activeZone = alarmZone,
            dismissedSystemZoneId = dismissedZoneMismatchId,
            now = Instant.now(),
            systemZone = currentSystemZone,
        )
    }
    val maybePromptGentleNotificationPermission: (Alarm) -> Unit = { target ->
        if (
            target.enabled &&
            target.reminderStyle == ReminderStyle.GENTLE &&
            PermissionIssue.NOTIFICATIONS in permissionSnapshot.issues
        ) {
            showGentleNotificationPrompt = true
        }
    }
    val today = LocalDate.now(alarmZone)
    val todayCounts = habitRecords[today] ?: HabitStore.DailyCounts()
    val pinned = remember(zoneState) { viewModel.pinnedZones(zoneState) }
    val oem = viewModel.oemPermissionSupport

    LaunchedEffect(privacyAccepted) {
        if (privacyAccepted) {
            viewModel.ensureHomeZoneInitialized()
        }
    }

    LaunchedEffect(privacyAccepted, onboardingCompleted) {
        if (privacyAccepted && onboardingCompleted) {
            viewModel.onAppReady()
        }
    }

    CompositionLocalProvider(LocalPaneSnackbarHost provides snackbarHostState) {
        Box(Modifier.fillMaxSize()) {
            when {
                !privacyAccepted -> {
                    hasBottomMainNav = false
                    PrivacyConsentScreen(
                        showRevokedAlarmsNotice = revokedAlarmsNotice,
                        onAgree = {
                            viewModel.acceptPrivacy()
                            onRefreshPermissions()
                        },
                        onDisagree = onExitApp,
                    )
                }

                !onboardingCompleted -> {
                    hasBottomMainNav = false
                    OnboardingScreen(
                        permissions = reliabilityPermissions,
                        onRequestNotification = onRequestNotificationPermission,
                        onRequestExactAlarm = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.EXACT_ALARM, permissionSnapshot.batteryIgnoring)
                        },
                        onRequestFullScreen = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.FULL_SCREEN, permissionSnapshot.batteryIgnoring)
                        },
                        onOpenBackgroundRun = { oem.openBackgroundRun(activity, permissionSnapshot.batteryIgnoring) },
                        onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
                        onOpenAdvancedReliability = {
                            openReliabilityAfterOnboarding = true
                            viewModel.completeOnboarding()
                        },
                        onFinish = { viewModel.completeOnboarding() },
                    )
                }

                else -> {
                    val navController = rememberNavController()
                    val backStackEntry by navController.currentBackStackEntryAsState()
                    val currentDestination = backStackEntry?.destination
                    val activeMainTab = when {
                        currentDestination == null -> 0
                        currentDestination.hasRoute<PaneDestination.AlarmList>() -> 0
                        currentDestination.hasRoute<PaneDestination.WorldClock>() -> 1
                        currentDestination.hasRoute<PaneDestination.Habit>() -> 2
                        currentDestination.hasRoute<PaneDestination.Timer>() -> 3
                        else -> null
                    }
                    hasBottomMainNav = activeMainTab != null

                    LaunchedEffect(openReliabilityAfterOnboarding) {
                        if (openReliabilityAfterOnboarding) {
                            openReliabilityAfterOnboarding = false
                            navController.navigate(PaneDestination.ReliabilityGuide) {
                                launchSingleTop = true
                            }
                        }
                    }

                    LaunchedEffect(pendingRoute) {
                        if (pendingRoute == App.ROUTE_TIMER) {
                            navController.navigate(PaneDestination.Timer) {
                                popUpTo<PaneDestination.AlarmList> { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                            onConsumePendingRoute()
                        }
                    }

                    val switchMainTab: (Int) -> Unit = { index ->
                        val target: PaneDestination = when (index) {
                            1 -> PaneDestination.WorldClock
                            2 -> {
                                viewModel.dismissHabitHint()
                                PaneDestination.Habit
                            }
                            3 -> PaneDestination.Timer
                            else -> PaneDestination.AlarmList
                        }
                        navController.navigate(target) {
                            popUpTo<PaneDestination.AlarmList> { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    Box(Modifier.fillMaxSize()) {
                        PaneNavGraph(
                            navController = navController,
                            activity = activity,
                            viewModel = viewModel,
                            homeListState = homeListState,
                            alarms = alarms,
                            habitRecords = habitRecords,
                            today = today,
                            todayCounts = todayCounts,
                            alarmZone = alarmZone,
                            zoneState = zoneState,
                            pinnedZones = pinned,
                            systemZoneMismatch = systemZoneMismatch,
                            globalVibrate = globalVibrate,
                            themeMode = themeMode,
                            themeSeed = themeSeed,
                            followSystemFont = followSystemFont,
                            crescendoSeconds = crescendoSeconds,
                            homeLayout = homeLayout,
                            worldClockZones = worldClockZones,
                            timerSnapshot = timerSnapshot,
                            permissionSnapshot = permissionSnapshot,
                            reliabilityPermissions = reliabilityPermissions,
                            testRingScheduledAt = testRingScheduledAt,
                            testResult = testResult,
                            availableUpdateVersion = availableUpdateVersion,
                            isCheckingUpdate = isCheckingUpdate,
                            onUpdateTestRingScheduledAt = onUpdateTestRingScheduledAt,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onShowNotificationRationale = { showNotificationRationale = true },
                            onMaybePromptGentleNotification = maybePromptGentleNotificationPermission,
                            onShowDiagnostics = { showDiagnostics = true },
                            onRevokedPrivacy = { showRevokedNoticeDialog = true },
                            onShowMessage = { msg -> showPaneSnackbar(snackbarHostState, snackbarScope, msg) },
                        )

                        // 一级 4 Tab 共享唯一常驻液态玻璃底栏，切页零重建、水珠跨页连续滑行
                        if (activeMainTab != null) {
                            val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
                            val navHorizontalPadding = if (isCompactWidth) 12.dp else 16.dp
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = navHorizontalPadding)
                                    .padding(bottom = 12.dp),
                            ) {
                                PaneLiquidGlassNavBar(
                                    selectedIndex = activeMainTab,
                                    isCompact = isCompactWidth,
                                    onSelectTab = switchMainTab,
                                )
                            }
                        }
                    }
                }
            }

            ActiveRingingRecallBanner(
                ringing = activeRinging,
                alarms = alarms,
                onOpenRingScreen = { alarmId ->
                    runCatching {
                        activity.startActivity(RingActivity.launchIntent(activity, alarmId))
                    }
                },
                onStopRinging = { alarmId ->
                    RingService.send(activity, RingService.ACTION_DISMISS, alarmId, forceStop = true)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = if (hasBottomMainNav) 96.dp else 16.dp),
            )
        }
    }

    if (BuildConfig.DEBUG && showDiagnostics) {
        DiagnosticsDialog(onDismiss = { showDiagnostics = false })
    }

    if (showRevokedNoticeDialog) {
        AlertDialog(
            onDismissRequest = { showRevokedNoticeDialog = false },
            title = {
                Text(
                    stringResource(R.string.about_revoked_notice_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    parseBoldAnnotatedString(stringResource(R.string.about_revoked_notice_message)),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRevokedNoticeDialog = false
                    onExitApp()
                }) {
                    Text(stringResource(R.string.about_revoked_notice_confirm))
                }
            },
        )
    }

    if (showNotificationRationale) {
        AlertDialog(
            onDismissRequest = { showNotificationRationale = false },
            title = {
                Text(
                    stringResource(R.string.perm_rationale_notif_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    stringResource(R.string.perm_rationale_notif_desc),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationRationale = false
                    onRequestNotificationPermission()
                }) { Text(stringResource(R.string.perm_rationale_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationRationale = false }) {
                    Text(stringResource(R.string.perm_rationale_cancel))
                }
            },
        )
    }

    if (showGentleNotificationPrompt) {
        AlertDialog(
            onDismissRequest = { showGentleNotificationPrompt = false },
            title = {
                Text(
                    stringResource(R.string.gentle_notif_prompt_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    stringResource(R.string.gentle_notif_prompt_desc),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showGentleNotificationPrompt = false
                    onRequestNotificationPermission()
                }) { Text(stringResource(R.string.gentle_notif_prompt_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showGentleNotificationPrompt = false }) {
                    Text(stringResource(R.string.perm_rationale_cancel))
                }
            },
        )
    }

    pendingUpdatePrompt?.let { update ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissStoreUpdatePrompt() },
            title = {
                Text(
                    stringResource(R.string.about_update_dialog_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    stringResource(
                        R.string.about_update_dialog_message_format,
                        update.versionName,
                        BuildConfig.VERSION_NAME,
                    ),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmStoreUpdatePrompt() }) {
                    Text(stringResource(R.string.about_update_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissStoreUpdatePrompt() }) {
                    Text(stringResource(R.string.about_update_dialog_cancel))
                }
            },
        )
    }
}
