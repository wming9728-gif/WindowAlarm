package cn.xmeverylucky.pane.ui.permission

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.StringRes
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.di.paneEntryPoint
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.ring.RingService
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.ui.ReliabilityPermissionState

enum class PermissionIssue(@param:StringRes val messageRes: Int) {
    NOTIFICATIONS(R.string.issue_notifications),
    EXACT_ALARM(R.string.issue_exact_alarm),
    FULL_SCREEN(R.string.issue_full_screen),
    BATTERY(R.string.issue_battery),
    RING_CHANNEL(R.string.issue_ring_channel),
    LOCK_SCREEN_POPUP(R.string.issue_lock_screen_popup),
    AUTOSTART(R.string.issue_autostart),
    UNUSED_APP_RESTRICTIONS(R.string.issue_unused_app_restrictions),
}

data class PermissionSnapshot(
    val issues: List<PermissionIssue> = emptyList(),
    val batteryIgnoring: Boolean = false,
    val unusedAppRestrictionsEnabled: Boolean = false,
) {
    fun toReliabilityState(): ReliabilityPermissionState = ReliabilityPermissionState(
        notificationGranted = PermissionIssue.NOTIFICATIONS !in issues,
        exactAlarmGranted = PermissionIssue.EXACT_ALARM !in issues,
        fullScreenGranted = PermissionIssue.FULL_SCREEN !in issues,
        batteryIgnoring = batteryIgnoring,
        ringChannelHigh = PermissionIssue.RING_CHANNEL !in issues,
        lockScreenPopupFailed = PermissionIssue.LOCK_SCREEN_POPUP in issues,
        unusedAppRestrictionsEnabled = unusedAppRestrictionsEnabled,
    )
}

object PermissionCoordinator {

    fun areNotificationsAvailable(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    fun inspect(context: Context, scheduler: AlarmScheduler): PermissionSnapshot {
        val issues = mutableListOf<PermissionIssue>()
        if (!areNotificationsAvailable(context)) {
            issues += PermissionIssue.NOTIFICATIONS
        }
        if (!scheduler.canScheduleExact()) {
            issues += PermissionIssue.EXACT_ALARM
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && nm?.canUseFullScreenIntent() == false) {
            issues += PermissionIssue.FULL_SCREEN
        }
        if (RingService.ringChannelImportance(context) < NotificationManager.IMPORTANCE_HIGH) {
            issues += PermissionIssue.RING_CHANNEL
        }
        if (RingService.lockScreenPopupFailed(context)) {
            issues += PermissionIssue.LOCK_SCREEN_POPUP
        }
        if (scheduler.bootBroadcastBlocked()) {
            issues += PermissionIssue.AUTOSTART
        }
        val ignoringBattery = context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
        if (RegionConfig.showBatteryOptimizationGuide && !ignoringBattery) {
            issues += PermissionIssue.BATTERY
        }
        val unusedRestrictionsEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            isUnusedAppRestrictionActive(context)
        if (unusedRestrictionsEnabled) {
            issues += PermissionIssue.UNUSED_APP_RESTRICTIONS
        }
        return PermissionSnapshot(
            issues = issues,
            batteryIgnoring = ignoringBattery,
            unusedAppRestrictionsEnabled = unusedRestrictionsEnabled,
        )
    }

    fun requestNotificationPermission(
        activity: Activity,
        launcher: ActivityResultLauncher<String>,
        batteryIgnoring: Boolean,
        onAlreadyGranted: () -> Unit,
    ) {
        if (areNotificationsAvailable(activity)) {
            onAlreadyGranted()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!runtimeGranted) {
                val settings = activity.paneEntryPoint().appSettings()
                val canPromptInApp = !settings.hasPromptedNotification() ||
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
                if (canPromptInApp) {
                    settings.markNotificationPrompted()
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return
                }
            }
        }
        fixIssue(activity, PermissionIssue.NOTIFICATIONS, batteryIgnoring)
    }

    fun fixIssue(context: Context, issue: PermissionIssue, batteryIgnoring: Boolean) {
        val entryPoint = context.paneEntryPoint()
        val oem = entryPoint.oemPermissionSupport()
        when (issue) {
            PermissionIssue.NOTIFICATIONS -> oem.openNotificationSettings(context)
            PermissionIssue.EXACT_ALARM -> oem.openExactAlarmSettings(context)
            PermissionIssue.FULL_SCREEN -> oem.openFullScreenIntentSettings(context)
            PermissionIssue.BATTERY -> oem.openBackgroundRun(context, batteryIgnoring)
            PermissionIssue.AUTOSTART -> {
                entryPoint.alarmScheduler().acknowledgeAutostartFixedForCurrentBoot()
                oem.openAutostart(context)
            }
            PermissionIssue.UNUSED_APP_RESTRICTIONS -> oem.openAntiFreeze(context)
            PermissionIssue.RING_CHANNEL -> oem.openLockScreenNotification(context)
            PermissionIssue.LOCK_SCREEN_POPUP -> oem.openBackgroundPopup(context)
        }
    }

    private fun isUnusedAppRestrictionActive(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            !context.packageManager.isAutoRevokeWhitelisted
        } catch (_: SecurityException) {
            false
        }
    }
}
