package cn.xmeverylucky.pane.region

import android.content.Context
import cn.xmeverylucky.pane.R

/**
 * 海外地区标准 Android / 国际 ROM（Pixel、Samsung One UI、Xiaomi Global、OnePlus OxygenOS）权限引导。
 */
object GlobalOemPermissionSupport : BaseOemPermissionSupport() {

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

    override fun openAutostart(context: Context) {
        openAppDetails(context, context.getString(R.string.oem_tip_autostart_fallback))
    }

    override fun openBackgroundPopup(context: Context) {
        openAppDetails(context, context.getString(R.string.oem_tip_bg_popup_fallback))
    }
}
