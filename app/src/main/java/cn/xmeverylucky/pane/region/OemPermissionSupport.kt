package cn.xmeverylucky.pane.region

import android.content.Context

data class BrandGuide(
    val brandLabel: String,
    val steps: List<String>,
)

/**
 * 分地区厂商防拦截与权限设置跳转契约。
 */
interface OemPermissionSupport {
    fun brandGuide(context: Context): BrandGuide
    fun openBackgroundRun(context: Context, batteryIgnoring: Boolean)
    fun openAntiFreeze(context: Context)
    fun openAutostart(context: Context)
    fun openLockScreenNotification(context: Context)
    fun openBackgroundPopup(context: Context)
    fun openAppDetails(context: Context, toastMessage: String? = null)
}
