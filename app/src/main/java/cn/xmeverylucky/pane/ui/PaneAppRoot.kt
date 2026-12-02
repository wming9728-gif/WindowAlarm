package cn.xmeverylucky.pane.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.BuildConfig
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.RingService
import cn.xmeverylucky.pane.ui.navigation.PaneRoute
import cn.xmeverylucky.pane.ui.navigation.rememberPaneBackStack
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import java.time.Instant
import java.time.LocalDate

@Composable
fun PaneAppRoot(
    activity: Activity,
    app: App,
    permissionSnapshot: PermissionSnapshot,
    testRingScheduledAt: Instant?,
    onUpdateTestRingScheduledAt: (Instant?) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onExitApp: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val privacyAccepted by app.settings.privacyAccepted.collectAsState()
    val revokedAlarmsNotice by app.settings.revokedAlarmsNotice.collectAsState()
    val onboardingCompleted by app.settings.onboardingCompleted.collectAsState()
    val reliabilityGuideDismissed by app.settings.reliabilityGuideDismissed.collectAsState()
    val habitHintDismissed by app.settings.habitHintDismissed.collectAsState()
    val alarms by app.store.alarms.collectAsState()
    val habitRecords by app.habitStore.records.collectAsState()
    val zoneState by app.settings.zone.collectAsState()
    val globalVibrate by app.settings.globalVibrate.collectAsState()
    val themeMode by app.settings.themeMode.collectAsState()
    val crescendoSeconds by app.settings.crescendoSeconds.collectAsState()
    val testResult by RingService.testRingResult.collectAsState()

    val storeUpdateManager = app.storeUpdateManager
    val availableUpdateVersion by storeUpdateManager.availableVersionName.collectAsState()
    val isCheckingUpdate by storeUpdateManager.isChecking.collectAsState()
    val pendingUpdatePrompt by storeUpdateManager.pendingPrompt.collectAsState()

    val backStack = rememberPaneBackStack()
    var showZoneSettings by rememberSaveable { mutableStateOf(false) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showNotificationRationale by rememberSaveable { mutableStateOf(false) }
    var showRevokedNoticeDialog by rememberSaveable { mutableStateOf(false) }

    val reliabilityPermissions = remember(permissionSnapshot) {
        permissionSnapshot.toReliabilityState()
    }
    val alarmZone = app.settings.alarmZone()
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
            storeUpdateManager.onAppReady(this)
        }
    }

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
                testScheduledAt = testRingScheduledAt,
                testResult = testResult,
                isReplay = false,
                createWakeUpTemplate = { app.coordinator.createWakeUpTemplate() },
                createWaterTemplate = { app.coordinator.createHabitTemplate(HabitType.WATER) },
                onSaveAlarm = { draft -> app.coordinator.saveAlarm(draft) },
                onStartLockScreenTest = {
                    onUpdateTestRingScheduledAt(app.scheduler.scheduleLockScreenTest())
                },
                onCancelLockScreenTest = {
                    app.scheduler.cancelLockScreenTest()
                    onUpdateTestRingScheduledAt(null)
                },
                onDismissReliabilityGuide = { app.settings.dismissReliabilityGuide() },
                onRequestNotification = onRequestNotificationPermission,
                onRequestExactAlarm = {
                    PermissionCoordinator.fixIssue(activity, PermissionIssue.EXACT_ALARM, permissionSnapshot.batteryIgnoring)
                },
                onRequestFullScreen = {
                    PermissionCoordinator.fixIssue(activity, PermissionIssue.FULL_SCREEN, permissionSnapshot.batteryIgnoring)
                },
                onOpenBackgroundRun = { oem.openBackgroundRun(activity, permissionSnapshot.batteryIgnoring) },
                onOpenAutostart = { oem.openAutostart(activity) },
                onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
                onFinish = { app.settings.completeOnboarding() },
            )
        }
        else -> {
            BackHandler(enabled = backStack.canPop) {
                backStack.pop()
            }
            when (val route = backStack.current) {
                PaneRoute.ReplayOnboarding -> {
                    OnboardingScreen(
                        permissions = reliabilityPermissions,
                        alarmZone = alarmZone,
                        existingAlarmCount = alarms.size,
                        testScheduledAt = testRingScheduledAt,
                        testResult = testResult,
                        isReplay = true,
                        createWakeUpTemplate = { app.coordinator.createWakeUpTemplate() },
                        createWaterTemplate = { app.coordinator.createHabitTemplate(HabitType.WATER) },
                        onSaveAlarm = { draft -> app.coordinator.saveAlarm(draft) },
                        onStartLockScreenTest = {
                            onUpdateTestRingScheduledAt(app.scheduler.scheduleLockScreenTest())
                        },
                        onCancelLockScreenTest = {
                            app.scheduler.cancelLockScreenTest()
                            onUpdateTestRingScheduledAt(null)
                        },
                        onDismissReliabilityGuide = { app.settings.dismissReliabilityGuide() },
                        onRequestNotification = onRequestNotificationPermission,
                        onRequestExactAlarm = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.EXACT_ALARM, permissionSnapshot.batteryIgnoring)
                        },
                        onRequestFullScreen = {
                            PermissionCoordinator.fixIssue(activity, PermissionIssue.FULL_SCREEN, permissionSnapshot.batteryIgnoring)
                        },
                        onOpenBackgroundRun = { oem.openBackgroundRun(activity, permissionSnapshot.batteryIgnoring) },
                        onOpenAutostart = { oem.openAutostart(activity) },
                        onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                        onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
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
                        onOpenAutostart = { oem.openAutostart(activity) },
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
                        onOpenAutostart = { oem.openAutostart(activity) },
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
                            onSave = { draft ->
                                app.coordinator.saveAlarm(draft)
                                backStack.pop()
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
                        onOpenReliabilityGuide = { backStack.push(PaneRoute.ReliabilityGuide) },
                        onOpenOnboarding = { backStack.push(PaneRoute.ReplayOnboarding) },
                        onRevokePrivacy = {
                            onUpdateTestRingScheduledAt(null)
                            app.coordinator.revokePrivacy()
                            backStack.resetToRoot()
                            showRevokedNoticeDialog = true
                        },
                        availableUpdateVersion = availableUpdateVersion,
                        isCheckingUpdate = isCheckingUpdate,
                        onCheckUpdate = if (storeUpdateManager.isSupported) {
                            { storeUpdateManager.checkManually(activity, scope) }
                        } else {
                            null
                        },
                    )
                }
                PaneRoute.Settings -> {
                    SettingsScreen(
                        themeMode = themeMode,
                        globalVibrate = globalVibrate,
                        crescendoSeconds = crescendoSeconds,
                        alarmZone = alarmZone,
                        hasDisabledOneShots = alarms.any { !it.isRepeating && !it.enabled },
                        onBack = { backStack.pop() },
                        onChangeThemeMode = { app.settings.setThemeMode(it) },
                        onChangeGlobalVibrate = { app.settings.setGlobalVibrate(it) },
                        onChangeCrescendoSeconds = { app.settings.setCrescendoSeconds(it) },
                        onOpenZoneSettings = { showZoneSettings = true },
                        onDeleteDisabledOneShots = { app.coordinator.deleteDisabledOneShots() },
                        onOpenReliabilityGuide = { backStack.push(PaneRoute.ReliabilityGuide) },
                        onShowDiagnostics = if (BuildConfig.DEBUG) ({ showDiagnostics = true }) else null,
                        hasStoreUpdate = storeUpdateManager.isSupported && !availableUpdateVersion.isNullOrBlank(),
                        onOpenAbout = { backStack.push(PaneRoute.About) },
                    )
                }
                PaneRoute.Habit -> {
                    HabitScreen(
                        today = today,
                        todayCounts = todayCounts,
                        habitRecords = habitRecords,
                        alarms = alarms,
                        onBack = { backStack.pop() },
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
                            app.coordinator.toggleAlarm(alarm, enabled)
                        },
                    )
                }
                PaneRoute.AlarmList -> {
                    AlarmListScreen(
                        alarms = alarms,
                        zoneState = zoneState,
                        alarmZone = alarmZone,
                        issues = permissionSnapshot.issues,
                        showReliabilityBanner = !reliabilityGuideDismissed,
                        habitHintDismissed = habitHintDismissed,
                        onFixIssue = { issue ->
                            if (issue == PermissionIssue.NOTIFICATIONS) {
                                showNotificationRationale = true
                            } else {
                                PermissionCoordinator.fixIssue(activity, issue, permissionSnapshot.batteryIgnoring)
                            }
                        },
                        onOpenReliabilityGuide = { backStack.push(PaneRoute.ReliabilityGuide) },
                        onDismissReliabilityBanner = { app.settings.dismissReliabilityGuide() },
                        onDismissHabitHint = { app.settings.dismissHabitHint() },
                        onQuickCreateWakeUp = {
                            app.coordinator.saveAlarm(app.coordinator.createWakeUpTemplate())
                        },
                        onQuickCreateWater = {
                            app.coordinator.saveAlarm(app.coordinator.createHabitTemplate(HabitType.WATER))
                        },
                        onOpenSettings = { backStack.push(PaneRoute.Settings) },
                        onSwitchBack = { app.changeZone { switchBackHome() } },
                        onAdd = { backStack.push(PaneRoute.CreateAlarm()) },
                        onOpenHabits = {
                            app.settings.dismissHabitHint()
                            backStack.push(PaneRoute.Habit)
                        },
                        onEdit = { alarm -> backStack.push(PaneRoute.EditAlarm(alarm.id)) },
                        onToggle = { alarm, enabled -> app.coordinator.toggleAlarm(alarm, enabled) },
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

    if (showZoneSettings) {
        ZoneSettingsDialog(
            zoneState = zoneState,
            alarmZone = alarmZone,
            pinned = pinned,
            onDismiss = { showZoneSettings = false },
            onSwitchTemporary = { id -> app.changeZone { switchTo(id) } },
            onChangeHome = { id -> app.changeZone { setHome(id) } },
            onSwitchBack = { app.changeZone { switchBackHome() } },
        )
    }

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
                TextButton(onClick = { storeUpdateManager.confirmUpdatePrompt(activity) }) {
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
