package cn.xmeverylucky.pane.region

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R

/**
 * 跨渠道复用的权限跳转基类：统一处理闲置防冻、锁屏通知通道、应用详情页与兜底提示。
 */
abstract class BaseOemPermissionSupport : OemPermissionSupport {

    override fun openAntiFreeze(context: Context) {
        val pkgUri = Uri.parse("package:${context.packageName}")
        val tip = context.getString(R.string.oem_tip_anti_freeze_direct)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val autoRevokeIntent = Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, pkgUri)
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
        val appNotifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        if (tryStartAny(context, listOf(channelIntent, appNotifIntent))) {
            showTip(context, context.getString(R.string.oem_tip_lock_notif_direct))
        } else {
            openAppDetails(context, context.getString(R.string.oem_tip_lock_notif_fallback))
        }
    }

    override fun openAppDetails(context: Context, toastMessage: String?) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            )
        }
        if (!toastMessage.isNullOrBlank()) showTip(context, toastMessage)
    }

    protected fun tryStartAny(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }

    protected fun showTip(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
