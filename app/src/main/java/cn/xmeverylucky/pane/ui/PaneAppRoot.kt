package cn.xmeverylucky.pane.ui

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.BuildConfig
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.FeatureGuide
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.RingActivity
import cn.xmeverylucky.pane.ring.RingService
import cn.xmeverylucky.pane.ring.TestRingOutcome
import cn.xmeverylucky.pane.ui.navigation.PaneRoute
import cn.xmeverylucky.pane.ui.navigation.rememberPaneBackStack
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun PaneAppRoot(
    activity: Activity,
    app: App,
    permissionSnapshot: PermissionSnapshot,
    testRingScheduledAt: Instant?,
    pendingRoute: String? = null,
    onConsumePendingRoute: () -> Unit = {},
    onUpdateTestRingScheduledAt: (Instant?) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onExitApp: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val privacyAccepted by app.settings.privacyAccepted.collectAsState()
    val revokedAlarmsNotice by app.settings.revokedAlarmsNotice.collectAsState()
    val onboardingCompleted by app.settings.onboardingCompleted.collectAsState()
    val alarms by app.store.alarms.collectAsState()
    val habitRecords by app.habitStore.records.collectAsState()
    val zoneState by app.settings.zone.collectAsState()
    val dismissedZoneMismatchId by app.settings.dismissedSystemZoneMismatchId.collectAsState()
    val globalVibrate by app.settings.globalVibrate.collectAsState()
    val themeMode by app.settings.themeMode.collectAsState()
    val themeSeed by app.settings.themeSeed.collectAsState()
    val followSystemFont by app.settings.followSystemFont.collectAsState()
    val crescendoSeconds by app.settings.crescendoSeconds.collectAsState()
    val homeLayout by app.settings.homeLayout.collectAsState()
    val worldClockZones by app.settings.worldClockZones.collectAsState()
    val seenFeatureGuides by app.settings.seenFeatureGuides.collectAsState()
    val testResult by RingService.testRingResult.collectAsState()
    val activeRinging by RingService.ringing.collectAsState()

    val storeUpdateManager = app.storeUpdateManager
    val availableUpdateVersion by storeUpdateManager.availableVersionName.collectAsState()
    val isCheckingUpdate by storeUpdateManager.isChecking.collectAsState()
    val pendingUpdatePrompt by storeUpdateManager.pendingPrompt.collectAsState()

    val backStack = rememberPaneBackStack()
    val homeListState = rememberLazyListState()
    val timerSnapshot by app.timerController.state.collectAsState()
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }
    var showGentleNotificationPrompt by rememberSaveable { mutableStateOf(false) }
    var showRevokedNoticeDialog by rememberSaveable { mutableStateOf(false) }
    var guidesSeeded by remember { mutableStateOf(false) }
    var activeFeatureGuide by remember { mutableStateOf<FeatureGuide?>(null) }
    var isGuidePreview by remember { mutableStateOf(false) }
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
    val alarmZone = app.settings.alarmZone()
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
    val pinned = remember(zoneState) { app.coordinator.pinnedZones(zoneState) }
    val oem = RegionConfig.oemSupport

    LaunchedEffect(privacyAccepted) {
        if (privacyAccepted) {
            app.settings.ensureHomeZoneInitialized()
        }
    }

    LaunchedEffect(privacyAccepted, onboardingCompleted) {
        if (privacyAccepted && onboardingCompleted) {
            app.settings.seedLegacyFeatureGuidesIfNeeded(
                alarms = alarms,
                hasHabitRecords = habitRecords.isNotEmpty(),
            )
            guidesSeeded = true
            storeUpdateManager.onAppReady(this)
        }
    }

    LaunchedEffect(privacyAccepted, onboardingCompleted, pendingRoute) {
        if (privacyAccepted && onboardingCompleted && pendingRoute == App.ROUTE_TIMER) {
            backStack.resetToRoot()
            backStack.push(PaneRoute.Timer)
            onConsumePendingRoute()
        }
    }

    LaunchedEffect(privacyAccepted, onboardingCompleted, guidesSeeded, backStack.current, seenFeatureGuides) {
        if (!privacyAccepted || !onboardingCompleted || !guidesSeeded || activeFeatureGuide != null) return@LaunchedEffect
        val candidate = when (backStack.current) {
            PaneRoute.Habit -> FeatureGuide.HABIT_GENTLE
            PaneRoute.HomeLayoutEditor -> FeatureGuide.HOME_LAYOUT
            else -> null
        }
        if (candidate != null && candidate !in seenFeatureGuides) {
            isGuidePreview = false
            activeFeatureGuide = candidate
        }
    }

    Box(Modifier.fillMaxSize()) {
    when {
        !privacyAccepted -> {
            PrivacyConsentScreen(
                showRevokedAlarmsNotice = revokedAlarmsNotice,
                onAgree = {
                    app.coordinator.acceptPrivacy()
                    onRefreshPermissions()
                },
                onDisagree = onExitApp,
            )
        }
        !onboardingCompleted -> {
            OnboardingScreen(
                permissions = reliabilityPermissions,
                alarmZone = alarmZone,
                existingAlarmCount = alarms.size,
                isReplay = false,
                createWakeUpTemplate = { app.coordinator.createWakeUpTemplate() },
                onSaveAlarm = { draft -> app.coordinator.saveAlarm(draft) },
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
                    app.settings.completeOnboarding()
                    backStack.resetToRoot()
                    backStack.push(PaneRoute.ReliabilityGuide)
                },
                onFinish = { app.settings.completeOnboarding() },
            )
        }
        else -> {
            BackHandler(enabled = backStack.canPop) {
                backStack.pop()
            }
            val switchMainTab: (Int) -> Unit = { index ->
                when (index) {
                    0 -> backStack.resetToRoot()
                    1 -> {
                        backStack.resetToRoot()
                        backStack.push(PaneRoute.WorldClock)
                    }
                    2 -> {
                        app.settings.dismissHabitHint()
                        backStack.resetToRoot()
                        backStack.push(PaneRoute.Habit)
                    }
                    3 -> {
                        backStack.resetToRoot()
                        backStack.push(PaneRoute.Timer)
                    }
                }
            }
            val route = backStack.current
            val activeMainTab = when (route) {
                PaneRoute.AlarmList -> 0
                PaneRoute.WorldClock -> 1
                PaneRoute.Habit -> 2
                PaneRoute.Timer -> 3
                else -> null
            }
            if (activeMainTab != null) {
                // 一级 4 Tab 共享唯一常驻底部导航栏，切换页面零重建、水珠跨页连续滑行
                val isCompactWidth = LocalConfiguration.current.screenWidthDp < 360
                val navHorizontalPadding = if (isCompactWidth) 12.dp else 16.dp
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize()) {
                        when (route) {
                            PaneRoute.WorldClock -> {
                                WorldClockScreen(
                                    savedZoneIds = worldClockZones,
                                    pinnedZones = pinned,
                                    onAddZone = { app.settings.addWorldClockZone(it) },
                                    onRemoveZone = { app.settings.removeWorldClockZone(it) },
                                    onOpenSettings = { backStack.push(PaneRoute.Settings) },
                                )
                            }
                            PaneRoute.Timer -> {
                                TimerScreen(
                                    snapshot = timerSnapshot,
                                    onSetDuration = app.timerController::setDuration,
                                    onAdjustDuration = app.timerController::adjustIdleDuration,
                                    onStartOrResume = app.timerController::startOrResume,
                                    onPause = app.timerController::pause,
                                    onReset = app.timerController::reset,
                                    onAddOneMinute = app.timerController::addOneMinute,
                                    onDismissFinished = app.timerController::dismissFinished,
                                    onRestart = app.timerController::restart,
                                    onOpenSettings = { backStack.push(PaneRoute.Settings) },
                                )
                            }
                            PaneRoute.Habit -> {
                                HabitScreen(
                                    today = today,
                                    todayCounts = todayCounts,
                                    habitRecords = habitRecords,
                                    alarms = alarms,
                                    onOpenSettings = { backStack.push(PaneRoute.Settings) },
                                    onHabitDelta = { type, delta ->
                                        app.habitStore.add(type, LocalDate.now(alarmZone), delta)
                                    },
                                    onQuickAddHabit = { type ->
                                        backStack.push(PaneRoute.CreateAlarm(type))
                                    },
                                    onEditAlarm = { alarm ->
                                        backStack.push(PaneRoute.EditAlarm(alarm.id))
                                    },
                                    onToggleAlarm = { alarm, enabled ->
                                        val saved = app.coordinator.toggleAlarm(alarm, enabled)
                                        if (enabled) maybePromptGentleNotificationPermission(saved)
                                    },
                                )
                            }
                            else -> {
                                AlarmListScreen(
                                    alarms = alarms,
                                    alarmZone = alarmZone,
                                    zoneState = zoneState,
                                    issues = permissionSnapshot.issues,
                                    layoutConfig = homeLayout,
                                    listState = homeListState,
                                    onFixIssue = { issue ->
                                        if (issue == PermissionIssue.NOTIFICATIONS) {
                                            showNotificationRationale = true
                                        } else {
                                            PermissionCoordinator.fixIssue(activity, issue, permissionSnapshot.batteryIgnoring)
                                        }
                                    },
                                    onOpenLayoutEditor = { backStack.push(PaneRoute.HomeLayoutEditor) },
                                    onOpenReliabilityGuide = { backStack.push(PaneRoute.ReliabilityGuide) },
                                    onQuickCreateWakeUp = {
                                        app.coordinator.saveAlarm(app.coordinator.createWakeUpTemplate())
                                    },
                                    onQuickCreateWater = {
                                        val saved = app.coordinator.saveAlarm(app.coordinator.createHabitTemplate(HabitType.WATER))
                                        maybePromptGentleNotificationPermission(saved)
                                    },
                                    onScheduleQuickNap = { minutes ->
                                        app.coordinator.scheduleQuickNap(minutes)
                                    },
                                    onCancelQuickNap = { nap ->
                                        app.coordinator.cancelQuickNap(nap)
                                    },
                                    onSwitchBackHome = {
                                        app.changeZone { switchBackHome() }
                                    },
                                    systemZoneMismatch = systemZoneMismatch,
                                    onUseSystemZoneTemporarily = { id ->
                                        app.changeZone { switchTo(id) }
                                    },
                                    onUpdateHomeToSystemZone = { id ->
                                        app.changeZone { setHome(id) }
                                    },
                                    onDismissSystemZoneMismatch = { id ->
                                        app.settings.dismissSystemZoneMismatch(id)
                                    },
                                    onOpenSettings = { backStack.push(PaneRoute.Settings) },
                                    showLockScreenTestBanner = guidesSeeded &&
                                        FeatureGuide.LOCK_SCREEN_TEST !in seenFeatureGuides &&
                                        testResult?.outcome != TestRingOutcome.PASSED_LOCKED,
                                    onDismissLockScreenTestBanner = {
                                        app.settings.markFeatureGuideSeen(FeatureGuide.LOCK_SCREEN_TEST)
                                    },
                                    onOpenLockScreenTest = {
                                        app.settings.markFeatureGuideSeen(FeatureGuide.LOCK_SCREEN_TEST)
                                        backStack.push(PaneRoute.LockScreenTest)
                                    },
                                    onAdd = { backStack.push(PaneRoute.CreateAlarm()) },
                                    onEdit = { alarm -> backStack.push(PaneRoute.EditAlarm(alarm.id)) },
                                    onQuickUpdate = { updated -> app.coordinator.saveAlarm(updated) },
                                    onToggle = { alarm, enabled ->
                                        val saved = app.coordinator.toggleAlarm(alarm, enabled)
                                        if (enabled) maybePromptGentleNotificationPermission(saved)
                                    },
                                    onSkipNext = { alarm, date -> app.coordinator.skipDate(alarm, date) },
                                    onClearSkips = { alarm -> app.coordinator.clearSkips(alarm) },
                                    onCancelSnooze = { alarm -> app.coordinator.cancelSnooze(alarm) },
                                    onDelete = { alarm -> app.coordinator.deleteAlarm(alarm, pruneImmediately = false) },
                                    onRestore = { alarm -> app.coordinator.restoreAlarm(alarm) },
                                    onUndoExpired = { app.coordinator.pruneUnusedRingtones() },
                                )
                            }
                        }
                    }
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
            } else when (route) {
                PaneRoute.ReplayOnboarding -> {
                    OnboardingScreen(
                        permissions = reliabilityPermissions,
                        alarmZone = alarmZone,
                        existingAlarmCount = alarms.size,
                        isReplay = true,
                        createWakeUpTemplate = { app.coordinator.createWakeUpTemplate() },
                        onSaveAlarm = { draft -> app.coordinator.saveAlarm(draft) },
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
                            backStack.pop()
                            backStack.push(PaneRoute.ReliabilityGuide)
                        },
                        onFinish = { backStack.pop() },
                    )
                }
                PaneRoute.LockScreenTest -> {
                    LockScreenTestScreen(
                        permissions = reliabilityPermissions,
                        scheduledAt = testRingScheduledAt,
                        testResult = testResult,
                        onBack = { backStack.pop() },
                        onStartTest = {
                            onUpdateTestRingScheduledAt(app.scheduler.scheduleLockScreenTest())
                        },
                        onCancelTest = {
                            app.scheduler.cancelLockScreenTest()
                            onUpdateTestRingScheduledAt(null)
                        },
                        onRequestNotification = onRequestNotificationPermission,
                        onRequestExactAlarm = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.EXACT_ALARM, permissionSnapshot.batteryIgnoring)
                        },
                        onRequestFullScreen = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.FULL_SCREEN, permissionSnapshot.batteryIgnoring)
                        },
                        onOpenBackgroundRun = { oem.openBackgroundRun(activity, permissionSnapshot.batteryIgnoring) },
                        onOpenAutostart = {
                            app.scheduler.acknowledgeAutostartFixedForCurrentBoot()
                            oem.openAutostart(activity)
                        },
                        onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                        onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
                    )
                }
                PaneRoute.ReliabilityGuide -> {
                    ReliabilityGuideScreen(
                        permissions = reliabilityPermissions,
                        testScheduledAt = testRingScheduledAt,
                        testResult = testResult,
                        onOpenLockScreenTest = { backStack.push(PaneRoute.LockScreenTest) },
                        onCancelLockScreenTest = {
                            app.scheduler.cancelLockScreenTest()
                            onUpdateTestRingScheduledAt(null)
                        },
                        onBack = { backStack.pop() },
                        onDone = {
                            app.settings.dismissReliabilityGuide()
                            backStack.pop()
                        },
                        onRequestNotification = onRequestNotificationPermission,
                        onRequestExactAlarm = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.EXACT_ALARM, permissionSnapshot.batteryIgnoring)
                        },
                        onRequestFullScreen = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.FULL_SCREEN, permissionSnapshot.batteryIgnoring)
                        },
                        onOpenBackgroundRun = { oem.openBackgroundRun(activity, permissionSnapshot.batteryIgnoring) },
                        onOpenAntiFreeze = { oem.openAntiFreeze(activity) },
                        onOpenAutostart = {
                            app.scheduler.acknowledgeAutostartFixedForCurrentBoot()
                            oem.openAutostart(activity)
                        },
                        onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                        onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
                    )
                }
                is PaneRoute.CreateAlarm, is PaneRoute.EditAlarm -> {
                    val isNew = route is PaneRoute.CreateAlarm
                    val initialAlarm = when (route) {
                        is PaneRoute.CreateAlarm -> remember(route.presetHabit) {
                            app.coordinator.createHabitTemplate(route.presetHabit)
                        }
                        is PaneRoute.EditAlarm -> alarms.firstOrNull { it.id == route.alarmId }
                        else -> null
                    }
                    if (initialAlarm == null) {
                        LaunchedEffect(route) { backStack.pop() }
                    } else {
                        AlarmEditScreen(
                            initial = initialAlarm,
                            isNew = isNew,
                            alarmZone = alarmZone,
                            pinned = pinned,
                            globalVibrate = globalVibrate,
                            showRandomModeGuide = FeatureGuide.EDIT_RANDOM_MODE !in seenFeatureGuides,
                            showGentleStyleGuide = FeatureGuide.EDIT_GENTLE_STYLE !in seenFeatureGuides,
                            onDismissRandomModeGuide = {
                                app.settings.markFeatureGuideSeen(FeatureGuide.EDIT_RANDOM_MODE)
                            },
                            onDismissGentleStyleGuide = {
                                app.settings.markFeatureGuideSeen(FeatureGuide.EDIT_GENTLE_STYLE)
                            },
                            onImportRingtone = { uri -> app.coordinator.importRingtone(uri) },
                            onProtectDraftRingtone = { uri -> app.coordinator.protectDraftRingtone(uri) },
                            onReleaseDraftRingtones = { uris -> app.coordinator.releaseDraftRingtones(uris) },
                            onSave = { draft ->
                                val saved = app.coordinator.saveAlarm(draft)
                                backStack.pop()
                                maybePromptGentleNotificationPermission(saved)
                            },
                            onDelete = { target ->
                                app.coordinator.deleteAlarm(target, pruneImmediately = true)
                                backStack.pop()
                            },
                            onCancel = { backStack.pop() },
                        )
                    }
                }
                PaneRoute.About -> {
                    AboutScreen(
                        onBack = { backStack.pop() },
                        onRevokePrivacy = {
                            onUpdateTestRingScheduledAt(null)
                            app.coordinator.revokePrivacy()
                            backStack.resetToRoot()
                            showRevokedNoticeDialog = true
                        },
                        availableUpdateVersion = availableUpdateVersion,
                        isCheckingUpdate = isCheckingUpdate,
                        onCheckUpdate = if (storeUpdateManager.isSupported) {
                            { storeUpdateManager.checkManually(scope) }
                        } else {
                            null
                        },
                    )
                }
                PaneRoute.Settings -> {
                    SettingsScreen(
                        themeMode = themeMode,
                        themeSeed = themeSeed,
                        globalVibrate = globalVibrate,
                        crescendoSeconds = crescendoSeconds,
                        alarmZone = alarmZone,
                        zoneState = zoneState,
                        homeLayout = homeLayout,
                        pendingPermissionIssuesCount = permissionSnapshot.issues.size,
                        onBack = { backStack.pop() },
                        onOpenAppearance = { backStack.push(PaneRoute.SettingsAppearance) },
                        onOpenHomeLayout = { backStack.push(PaneRoute.HomeLayoutEditor) },
                        onOpenRinging = { backStack.push(PaneRoute.SettingsRinging) },
                        onOpenZoneSettings = { backStack.push(PaneRoute.SettingsZone) },
                        onOpenReliabilityGuide = { backStack.push(PaneRoute.ReliabilityGuide) },
                        onOpenLockScreenTest = { backStack.push(PaneRoute.LockScreenTest) },
                        onOpenGuides = { backStack.push(PaneRoute.SettingsGuides) },
                        onShowDiagnostics = if (BuildConfig.DEBUG) ({ showDiagnostics = true }) else null,
                        hasStoreUpdate = storeUpdateManager.isSupported && !availableUpdateVersion.isNullOrBlank(),
                        onOpenAbout = { backStack.push(PaneRoute.About) },
                    )
                }
                PaneRoute.SettingsAppearance -> {
                    AppearanceSettingsScreen(
                        themeMode = themeMode,
                        themeSeed = themeSeed,
                        followSystemFont = followSystemFont,
                        onBack = { backStack.pop() },
                        onChangeThemeMode = { app.settings.setThemeMode(it) },
                        onChangeThemeSeed = { app.settings.setThemeSeed(it) },
                        onChangeFollowSystemFont = { app.settings.setFollowSystemFont(it) },
                    )
                }
                PaneRoute.SettingsRinging -> {
                    RingingSettingsScreen(
                        globalVibrate = globalVibrate,
                        crescendoSeconds = crescendoSeconds,
                        onBack = { backStack.pop() },
                        onChangeGlobalVibrate = { app.settings.setGlobalVibrate(it) },
                        onChangeCrescendoSeconds = { app.settings.setCrescendoSeconds(it) },
                    )
                }
                PaneRoute.SettingsZone -> {
                    ZoneSettingsScreen(
                        zoneState = zoneState,
                        alarmZone = alarmZone,
                        pinned = pinned,
                        hasDisabledOneShots = alarms.any { !it.isRepeating && !it.enabled },
                        onBack = { backStack.pop() },
                        onSwitchTemporary = { id -> app.changeZone { switchTo(id) } },
                        onChangeHome = { id -> app.changeZone { setHome(id) } },
                        onSwitchBack = { app.changeZone { switchBackHome() } },
                        onDeleteDisabledOneShots = { app.coordinator.deleteDisabledOneShots() },
                    )
                }
                PaneRoute.SettingsGuides -> {
                    GuidesSettingsScreen(
                        seenGuides = seenFeatureGuides,
                        onBack = { backStack.pop() },
                        onReplayCoreOnboarding = { backStack.push(PaneRoute.ReplayOnboarding) },
                        onPreviewFeatureGuide = { guide ->
                            isGuidePreview = true
                            activeFeatureGuide = guide
                        },
                        onResetAllFeatureGuides = { app.settings.resetAllFeatureGuides() },
                    )
                }
                PaneRoute.HomeLayoutEditor -> {
                    val now = remember(alarms, alarmZone) { Instant.now() }
                    val nextSummary = remember(alarms, now, alarmZone) {
                        alarms.filter { it.enabled }
                            .mapNotNull { alarm -> NextTriggerCalculator.nextIncludingSnooze(alarm, now, alarmZone) }
                            .minOrNull()
                            ?.let { formatCompactNextAlarm(it, now, alarmZone) }
                    } ?: stringResource(R.string.list_next_alarm_none_short)
                    HomeLayoutEditorScreen(
                        initialConfig = homeLayout,
                        nextAlarmSummary = nextSummary,
                        onCancel = { backStack.pop() },
                        onSave = { updated ->
                            val ok = app.settings.saveHomeLayout(updated)
                            if (ok) backStack.pop()
                            ok
                        },
                    )
                }
                else -> Unit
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

    FeatureGuideSheet(
        guide = activeFeatureGuide,
        isPreview = isGuidePreview,
        hasWaterReminder = alarms.any { it.habitType == HabitType.WATER },
        onDismiss = {
            val current = activeFeatureGuide
            if (current != null && !isGuidePreview) {
                app.settings.markFeatureGuideSeen(current)
            }
            activeFeatureGuide = null
            isGuidePreview = false
        },
        onPrimaryAction = { guide ->
            if (!isGuidePreview) {
                app.settings.markFeatureGuideSeen(guide)
            }
            val wasPreview = isGuidePreview
            activeFeatureGuide = null
            isGuidePreview = false
            when (guide) {
                FeatureGuide.LOCK_SCREEN_TEST -> backStack.push(PaneRoute.LockScreenTest)
                FeatureGuide.HABIT_GENTLE -> {
                    if (!wasPreview) {
                        val saved = app.coordinator.saveAlarm(app.coordinator.createHabitTemplate(HabitType.WATER))
                        Toast.makeText(
                            activity,
                            activity.getString(R.string.feature_guide_habit_created_toast),
                            Toast.LENGTH_SHORT,
                        ).show()
                        maybePromptGentleNotificationPermission(saved)
                    }
                }
                FeatureGuide.HOME_LAYOUT -> {
                    if (wasPreview) {
                        backStack.push(PaneRoute.HomeLayoutEditor)
                    }
                }
                FeatureGuide.EDIT_RANDOM_MODE, FeatureGuide.EDIT_GENTLE_STYLE -> Unit
            }
        },
    )

    pendingUpdatePrompt?.let { update ->
        AlertDialog(
            onDismissRequest = { storeUpdateManager.dismissUpdatePrompt() },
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
                TextButton(onClick = { storeUpdateManager.confirmUpdatePrompt() }) {
                    Text(stringResource(R.string.about_update_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { storeUpdateManager.dismissUpdatePrompt() }) {
                    Text(stringResource(R.string.about_update_dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun ActiveRingingRecallBanner(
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
        val containerColor = if (Glass.IsDark) Color(0xFF991B1B) else Color(0xFFB3261E)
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
                    imageVector = GlassIcons.Bell,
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
            if (!isSafeguard) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(PillShape)
                        .background(Color.White)
                        .clickable(role = Role.Button) { onStopRinging(current.alarmId) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ring_recall_banner_stop),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = containerColor,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .clip(PillShape)
                        .background(Color.White)
                        .clickable(role = Role.Button) { onOpenRingScreen(current.alarmId) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ring_recall_banner_open),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = containerColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
