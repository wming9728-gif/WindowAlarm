package cn.xmeverylucky.pane.region

import android.content.Context

data class BrandGuide(
    val brandLabel: String,
    val steps: List<String>,
)

interface OemPermissionSupport {
    fun brandGuide(context: Context): BrandGuide
    fun openNotificationSettings(context: Context)
    fun openExactAlarmSettings(context: Context)
    fun openFullScreenIntentSettings(context: Context)
    fun openBackgroundRun(context: Context, batteryIgnoring: Boolean)
    fun openAntiFreeze(context: Context)
    fun openAutostart(context: Context)
    fun openLockScreenNotification(context: Context)
    fun openBackgroundPopup(context: Context)
    fun openAppDetails(context: Context, toastMessage: String? = null)
}
