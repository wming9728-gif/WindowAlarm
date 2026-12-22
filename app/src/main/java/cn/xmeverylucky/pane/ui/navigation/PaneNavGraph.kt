package cn.xmeverylucky.pane.ui.navigation

import android.app.Activity
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import cn.xmeverylucky.pane.BuildConfig
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.format.formatCompactNextAlarm
import cn.xmeverylucky.pane.feature.alarm.edit.AlarmEditRoute
import cn.xmeverylucky.pane.feature.alarm.list.AlarmListScreen
import cn.xmeverylucky.pane.ring.TestRingResult
import cn.xmeverylucky.pane.timer.TimerSnapshot
import cn.xmeverylucky.pane.ui.AboutScreen
import cn.xmeverylucky.pane.ui.AppearanceSettingsScreen
import cn.xmeverylucky.pane.ui.HabitScreen
import cn.xmeverylucky.pane.ui.HomeLayoutEditorScreen
import cn.xmeverylucky.pane.ui.LockScreenTestScreen
import cn.xmeverylucky.pane.ui.PaneAppViewModel
import cn.xmeverylucky.pane.ui.ReliabilityGuideScreen
import cn.xmeverylucky.pane.ui.ReliabilityPermissionState
import cn.xmeverylucky.pane.ui.RingingSettingsScreen
import cn.xmeverylucky.pane.ui.SettingsScreen
import cn.xmeverylucky.pane.ui.TimerScreen
import cn.xmeverylucky.pane.ui.WorldClockScreen
import cn.xmeverylucky.pane.ui.ZoneSettingsScreen
import cn.xmeverylucky.pane.ui.permission.PermissionCoordinator
import cn.xmeverylucky.pane.ui.permission.PermissionIssue
import cn.xmeverylucky.pane.ui.permission.PermissionSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun PaneNavGraph(
    navController: NavHostController,
    activity: Activity,
    viewModel: PaneAppViewModel,
    homeListState: LazyListState,
    alarms: List<Alarm>,
    habitRecords: Map<LocalDate, HabitStore.DailyCounts>,
    today: LocalDate,
    todayCounts: HabitStore.DailyCounts,
    alarmZone: ZoneId,
    zoneState: AppSettings.ZoneState,
    pinnedZones: List<PinnedZone>,
    systemZoneMismatch: AppSettings.SystemZoneMismatch?,
    globalVibrate: Boolean,
    themeMode: ThemeMode,
    themeSeed: ThemeSeed,
    followSystemFont: Boolean,
    crescendoSeconds: Int,
    homeLayout: HomeLayoutConfig,
    worldClockZones: List<String>,
    timerSnapshot: TimerSnapshot,
    permissionSnapshot: PermissionSnapshot,
    reliabilityPermissions: ReliabilityPermissionState,
    testRingScheduledAt: Instant?,
    testResult: TestRingResult?,
    availableUpdateVersion: String?,
    isCheckingUpdate: Boolean,
    onUpdateTestRingScheduledAt: (Instant?) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onShowNotificationRationale: () -> Unit,
    onMaybePromptGentleNotification: (Alarm) -> Unit,
    onShowDiagnostics: () -> Unit,
    onRevokedPrivacy: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val oem = viewModel.oemPermissionSupport

    NavHost(
        navController = navController,
        startDestination = PaneDestination.AlarmList,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
        modifier = modifier.fillMaxSize(),
    ) {
        composable<PaneDestination.AlarmList> {
            AlarmListScreen(
                alarms = alarms,
                alarmZone = alarmZone,
                zoneState = zoneState,
                issues = permissionSnapshot.issues,
                layoutConfig = homeLayout,
                listState = homeListState,
                onFixIssue = { issue ->
                    if (issue == PermissionIssue.NOTIFICATIONS) {
                        onShowNotificationRationale()
                    } else {
                        PermissionCoordinator.fixIssue(activity, issue, permissionSnapshot.batteryIgnoring)
                    }
                },
                onOpenLayoutEditor = { navController.navigateSingleTop(PaneDestination.HomeLayoutEditor) },
                onOpenReliabilityGuide = { navController.navigateSingleTop(PaneDestination.ReliabilityGuide) },
                onQuickCreateWakeUp = { viewModel.quickCreateWakeUp() },
                onQuickCreateWater = {
                    val saved = viewModel.quickCreateWater()
                    onMaybePromptGentleNotification(saved)
                },
                onScheduleQuickNap = { minutes -> viewModel.scheduleQuickNap(minutes) },
                onCancelQuickNap = { nap -> viewModel.cancelQuickNap(nap) },
                onSwitchBackHome = { viewModel.switchBackHomeZone() },
                systemZoneMismatch = systemZoneMismatch,
                onUseSystemZoneTemporarily = { id -> viewModel.switchZoneTemporarily(id) },
                onUpdateHomeToSystemZone = { id -> viewModel.setHomeZone(id) },
                onDismissSystemZoneMismatch = { id -> viewModel.dismissSystemZoneMismatch(id) },
                onOpenSettings = { navController.navigateSingleTop(PaneDestination.Settings) },
                onAdd = { navController.navigateSingleTop(PaneDestination.CreateAlarm()) },
                onEdit = { alarm -> navController.navigateSingleTop(PaneDestination.EditAlarm(alarm.id)) },
                onQuickUpdate = { updated -> viewModel.saveAlarm(updated) },
                onToggle = { alarm, enabled ->
                    val saved = viewModel.toggleAlarm(alarm, enabled)
                    if (enabled) onMaybePromptGentleNotification(saved)
                },
                onSkipNext = { alarm, date -> viewModel.skipNextDate(alarm, date) },
                onClearSkips = { alarm -> viewModel.clearSkips(alarm) },
                onCancelSnooze = { alarm -> viewModel.cancelSnooze(alarm) },
                onDelete = { alarm -> viewModel.deleteAlarm(alarm, pruneImmediately = false) },
                onRestore = { alarm -> viewModel.restoreAlarm(alarm) },
                onUndoExpired = { viewModel.pruneUnusedRingtones() },
            )
        }

        composable<PaneDestination.WorldClock> {
            WorldClockScreen(
                savedZoneIds = worldClockZones,
                pinnedZones = pinnedZones,
                onAddZone = { viewModel.addWorldClockZone(it) },
                onRemoveZone = { viewModel.removeWorldClockZone(it) },
                onOpenSettings = { navController.navigateSingleTop(PaneDestination.Settings) },
            )
        }

        composable<PaneDestination.Habit> {
            HabitScreen(
                today = today,
                todayCounts = todayCounts,
                habitRecords = habitRecords,
                alarms = alarms,
                onOpenSettings = { navController.navigateSingleTop(PaneDestination.Settings) },
                onHabitDelta = { type, delta -> viewModel.addHabitDelta(type, delta) },
                onQuickAddHabit = { type ->
                    navController.navigateSingleTop(PaneDestination.CreateAlarm(type.name))
                },
                onEditAlarm = { alarm ->
                    navController.navigateSingleTop(PaneDestination.EditAlarm(alarm.id))
                },
                onToggleAlarm = { alarm, enabled ->
                    val saved = viewModel.toggleAlarm(alarm, enabled)
                    if (enabled) onMaybePromptGentleNotification(saved)
                },
            )
        }

        composable<PaneDestination.Timer> {
            TimerScreen(
                snapshot = timerSnapshot,
                onSetDuration = viewModel::setTimerDuration,
                onAdjustDuration = viewModel::adjustTimerDuration,
                onStartOrResume = viewModel::startOrResumeTimer,
                onPause = viewModel::pauseTimer,
                onReset = viewModel::resetTimer,
                onAddOneMinute = viewModel::addOneMinuteToTimer,
                onDismissFinished = viewModel::dismissFinishedTimer,
                onRestart = viewModel::restartTimer,
                onOpenSettings = { navController.navigateSingleTop(PaneDestination.Settings) },
            )
        }

        composable<PaneDestination.CreateAlarm> {
            AlarmEditRoute(
                onSaved = { saved ->
                    navController.popBackStack()
                    onMaybePromptGentleNotification(saved)
                },
                onDeleted = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }

        composable<PaneDestination.EditAlarm> {
            AlarmEditRoute(
                onSaved = { saved ->
                    navController.popBackStack()
                    onMaybePromptGentleNotification(saved)
                },
                onDeleted = { navController.popBackStack() },
                onBack = { navController.popBackStack() },
            )
        }

        composable<PaneDestination.HomeLayoutEditor> {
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
                onCancel = { navController.popBackStack() },
                onSave = { updated ->
                    val ok = viewModel.saveHomeLayout(updated)
                    if (ok) navController.popBackStack()
                    ok
                },
            )
        }

        composable<PaneDestination.Settings> {
            SettingsScreen(
                themeMode = themeMode,
                themeSeed = themeSeed,
                globalVibrate = globalVibrate,
                crescendoSeconds = crescendoSeconds,
                alarmZone = alarmZone,
                zoneState = zoneState,
                homeLayout = homeLayout,
                pendingPermissionIssuesCount = permissionSnapshot.issues.size,
                onBack = { navController.popBackStack() },
                onOpenAppearance = { navController.navigateSingleTop(PaneDestination.SettingsAppearance) },
                onOpenHomeLayout = { navController.navigateSingleTop(PaneDestination.HomeLayoutEditor) },
                onOpenRinging = { navController.navigateSingleTop(PaneDestination.SettingsRinging) },
                onOpenZoneSettings = { navController.navigateSingleTop(PaneDestination.SettingsZone) },
                onOpenReliabilityGuide = { navController.navigateSingleTop(PaneDestination.ReliabilityGuide) },
                onOpenLockScreenTest = { navController.navigateSingleTop(PaneDestination.LockScreenTest) },
                onShowDiagnostics = if (BuildConfig.DEBUG) onShowDiagnostics else null,
                hasStoreUpdate = viewModel.isStoreUpdateSupported && !availableUpdateVersion.isNullOrBlank(),
                onOpenAbout = { navController.navigateSingleTop(PaneDestination.About) },
            )
        }

        composable<PaneDestination.SettingsAppearance> {
            AppearanceSettingsScreen(
                themeMode = themeMode,
                themeSeed = themeSeed,
                followSystemFont = followSystemFont,
                onBack = { navController.popBackStack() },
                onChangeThemeMode = { viewModel.setThemeMode(it) },
                onChangeThemeSeed = { viewModel.setThemeSeed(it) },
                onChangeFollowSystemFont = { viewModel.setFollowSystemFont(it) },
            )
        }

        composable<PaneDestination.SettingsRinging> {
            RingingSettingsScreen(
                globalVibrate = globalVibrate,
                crescendoSeconds = crescendoSeconds,
                onBack = { navController.popBackStack() },
                onChangeGlobalVibrate = { viewModel.setGlobalVibrate(it) },
                onChangeCrescendoSeconds = { viewModel.setCrescendoSeconds(it) },
            )
        }

        composable<PaneDestination.SettingsZone> {
            ZoneSettingsScreen(
                zoneState = zoneState,
                alarmZone = alarmZone,
                pinned = pinnedZones,
                hasDisabledOneShots = alarms.any { !it.isRepeating && !it.enabled },
                onBack = { navController.popBackStack() },
                onSwitchTemporary = { id -> viewModel.switchZoneTemporarily(id) },
                onChangeHome = { id -> viewModel.setHomeZone(id) },
                onSwitchBack = { viewModel.switchBackHomeZone() },
                onDeleteDisabledOneShots = { viewModel.deleteDisabledOneShots() },
                onShowMessage = onShowMessage,
            )
        }

        composable<PaneDestination.About> {
            AboutScreen(
                onBack = { navController.popBackStack() },
                onRevokePrivacy = {
                    onUpdateTestRingScheduledAt(null)
                    viewModel.revokePrivacy()
                    navController.popBackStack(PaneDestination.AlarmList, inclusive = false)
                    onRevokedPrivacy()
                },
                availableUpdateVersion = availableUpdateVersion,
                isCheckingUpdate = isCheckingUpdate,
                onCheckUpdate = if (viewModel.isStoreUpdateSupported) {
                    { viewModel.checkStoreUpdateManually() }
                } else {
                    null
                },
            )
        }

        composable<PaneDestination.ReliabilityGuide> {
            ReliabilityGuideScreen(
                permissions = reliabilityPermissions,
                testScheduledAt = testRingScheduledAt,
                testResult = testResult,
                onOpenLockScreenTest = { navController.navigateSingleTop(PaneDestination.LockScreenTest) },
                onCancelLockScreenTest = {
                    viewModel.cancelLockScreenTest()
                    onUpdateTestRingScheduledAt(null)
                },
                onBack = { navController.popBackStack() },
                onDone = {
                    viewModel.dismissReliabilityGuide()
                    navController.popBackStack()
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
                    viewModel.acknowledgeAutostartFixed()
                    oem.openAutostart(activity)
                },
                onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
            )
        }

        composable<PaneDestination.LockScreenTest> {
            LockScreenTestScreen(
                permissions = reliabilityPermissions,
                scheduledAt = testRingScheduledAt,
                testResult = testResult,
                onBack = { navController.popBackStack() },
                onStartTest = {
                    onUpdateTestRingScheduledAt(viewModel.scheduleLockScreenTest())
                },
                onCancelTest = {
                    viewModel.cancelLockScreenTest()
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
                    viewModel.acknowledgeAutostartFixed()
                    oem.openAutostart(activity)
                },
                onOpenLockScreenNotification = { oem.openLockScreenNotification(activity) },
                onOpenBackgroundPopup = { oem.openBackgroundPopup(activity) },
            )
        }
    }
}

private fun NavHostController.navigateSingleTop(destination: PaneDestination) {
    navigate(destination) {
        launchSingleTop = true
    }
}
