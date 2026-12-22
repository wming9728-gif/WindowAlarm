package cn.xmeverylucky.pane.region

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R

abstract class BaseOemPermissionSupport : OemPermissionSupport {

    override fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!tryStartAny(context, listOf(intent))) {
            openAppDetails(context)
        }
    }

    @SuppressLint("InlinedApi")
    override fun openExactAlarmSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!tryStartAny(context, listOf(intent))) {
            openAppDetails(context)
        }
    }

    @SuppressLint("InlinedApi")
    override fun openFullScreenIntentSettings(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!tryStartAny(context, listOf(intent))) {
            openAppDetails(context)
        }
    }

    override fun openAntiFreeze(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val tip = context.getString(R.string.oem_tip_anti_freeze_direct)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val autoRevokeIntent = Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, pkgUri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStartAny(context, listOf(autoRevokeIntent))) {
                showTip(context, tip)
                return
            }
        }
        openAppDetails(context, tip)
    }

    override fun openLockScreenNotification(context: Context) {
        val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, App.CHANNEL_RING)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val appNotifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (tryStartAny(context, listOf(channelIntent, appNotifIntent))) {
            showTip(context, context.getString(R.string.oem_tip_lock_notif_direct))
        } else {
            openAppDetails(context, context.getString(R.string.oem_tip_lock_notif_fallback))
        }
    }

    override fun openAppDetails(context: Context, toastMessage: String?) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        tryStartAny(context, listOf(intent))
        if (!toastMessage.isNullOrBlank()) showTip(context, toastMessage)
    }

    protected fun tryStartAny(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            val started = try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
            if (started) return true
        }
        return false
    }

    protected fun showTip(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
