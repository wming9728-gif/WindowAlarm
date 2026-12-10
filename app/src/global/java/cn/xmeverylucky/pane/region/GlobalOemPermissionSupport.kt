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
 * 海外地区标准 Android / 国际 ROM（Pixel、Samsung One UI、Xiaomi Global、OnePlus OxygenOS）权限引导。
 */
object GlobalOemPermissionSupport : OemPermissionSupport {

    override fun brandGuide(context: Context): BrandGuide {
        return when (DeviceVendor.current()) {
            DeviceVendor.GOOGLE -> BrandGuide(
                brandLabel = "Google Pixel (Stock Android)",
                steps = listOf(
                    "Background & anti-freeze: App info -> App battery usage -> Unrestricted, and turn off \"Pause app activity if unused\".",
                    "Lock screen notifications: App info -> Notifications -> Alarm Ringing -> Enable lock screen & pop-on-screen.",
                    "Full-screen alarm: Ensure Notifications, Alarms & reminders, and Full screen intents are allowed.",
                ),
            )
            DeviceVendor.SAMSUNG -> BrandGuide(
                brandLabel = "Samsung (One UI)",
                steps = listOf(
                    "Battery & anti-freeze: App info -> Battery -> Select \"Unrestricted\", and turn off \"Remove permissions if app is unused\".",
                    "Never sleeping apps: Settings -> Battery -> Background usage limits -> Add Pane Alarm to \"Never auto sleeping apps\".",
                    "Lock screen notifications: App info -> Notifications -> Notification categories -> Alarm Ringing -> Enable lock screen & pop-up.",
                ),
            )
            DeviceVendor.VIVO -> BrandGuide(
                brandLabel = "vivo / iQOO (OriginOS / FuntouchOS)",
                steps = listOf(
                    "Background & anti-freeze: App info -> Battery -> Allow high background power consumption, and turn off \"Pause app activity if unused\".",
                    "Autostart: App info -> Permissions -> Enable \"Autostart\".",
                    "Lock screen display: App info -> Permissions -> Enable \"Display on lock screen\" and \"Display pop-up windows while running in the background\".",
                ),
            )
            DeviceVendor.XIAOMI -> BrandGuide(
                brandLabel = "Xiaomi / POCO (HyperOS / MIUI Global)",
                steps = listOf(
                    "Battery & anti-freeze: App info -> Battery saver -> Select \"No restrictions\", and turn off \"Pause app activity if unused\".",
                    "Autostart: App info -> Enable \"Autostart\".",
                    "Other permissions: App info -> Other permissions -> Enable \"Show on Lock screen\" and \"Display pop-up windows while running in the background\".",
                ),
            )
            DeviceVendor.OPPO -> BrandGuide(
                brandLabel = "OnePlus / OPPO / realme (OxygenOS / ColorOS)",
                steps = listOf(
                    "Battery & anti-freeze: App info -> Battery usage -> Enable \"Allow background activity\", and turn off \"Pause app activity if unused\".",
                    "Auto launch: App info -> Battery usage -> Enable \"Allow auto launch\".",
                    "Lock screen display: App info -> Notifications -> Alarm Ringing -> Allow lock screen & banner alerts.",
                ),
            )
            else -> BrandGuide(
                brandLabel = "Standard Android",
                steps = listOf(
                    "Background & anti-freeze: App info -> Battery -> Select \"Unrestricted\" and turn off \"Pause app activity if unused\".",
                    "Startup & standby: Allow app startup after reboot if your device provides an auto-launch toggle.",
                    "Lock screen notifications: App info -> Notifications -> Alarm Ringing -> Keep urgent priority and lock screen visibility enabled.",
                ),
            )
        }
    }

    override fun openBackgroundRun(context: Context, batteryIgnoring: Boolean) {
        openAppDetails(context, context.getString(R.string.oem_tip_bg_run_fallback))
    }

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

    override fun openAutostart(context: Context) {
        openAppDetails(context, context.getString(R.string.oem_tip_autostart_fallback))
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

    override fun openBackgroundPopup(context: Context) {
        openAppDetails(context, context.getString(R.string.oem_tip_bg_popup_fallback))
    }

    override fun openAppDetails(context: Context, toastMessage: String?) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
            )
        }
        if (!toastMessage.isNullOrBlank()) showTip(context, toastMessage)
    }

    private fun tryStartAny(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            if (runCatching { context.startActivity(intent) }.isSuccess) return true
        }
        return false
    }

    private fun showTip(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}
