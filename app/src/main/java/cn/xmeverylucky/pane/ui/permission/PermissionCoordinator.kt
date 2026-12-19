package cn.xmeverylucky.pane.ui.permission

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.StringRes
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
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

/**
 * 权限状态巡检与跳转修复协调器，隔离系统版本差异与地区防拦截策略。
 */
object PermissionCoordinator {

    fun areNotificationsAvailable(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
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
        if (!scheduler.canScheduleExact()) issues += PermissionIssue.EXACT_ALARM
        if (Build.VERSION.SDK_INT >= 34 && !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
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
            .isIgnoringBatteryOptimizations(context.packageName)
        if (RegionConfig.showBatteryOptimizationGuide && !ignoringBattery) {
            issues += PermissionIssue.BATTERY
        }
        val unusedRestrictionsEnabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            runCatching { !context.packageManager.isAutoRevokeWhitelisted }.getOrDefault(false)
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
                val settings = App.of(activity).settings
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

    @SuppressLint("InlinedApi")
    fun fixIssue(context: Context, issue: PermissionIssue, batteryIgnoring: Boolean) {
        val oem = RegionConfig.oemSupport
        val pkg = Uri.parse("package:${context.packageName}")
        when (issue) {
            PermissionIssue.BATTERY -> {
                oem.openBackgroundRun(context, batteryIgnoring)
                return
            }
            PermissionIssue.AUTOSTART -> {
                App.of(context).scheduler.acknowledgeAutostartFixedForCurrentBoot()
                oem.openAutostart(context)
                return
            }
            PermissionIssue.UNUSED_APP_RESTRICTIONS -> {
                oem.openAntiFreeze(context)
                return
            }
            PermissionIssue.RING_CHANNEL -> {
                oem.openLockScreenNotification(context)
                return
            }
            PermissionIssue.LOCK_SCREEN_POPUP -> {
                oem.openBackgroundPopup(context)
                return
            }
            else -> Unit
        }
        val intent = when (issue) {
            PermissionIssue.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            PermissionIssue.EXACT_ALARM -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            PermissionIssue.FULL_SCREEN -> Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { oem.openAppDetails(context) }
    }
}
