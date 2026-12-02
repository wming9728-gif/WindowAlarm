package cn.xmeverylucky.pane.region

import android.content.Context
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.StandardWorkdayCalendar
import cn.xmeverylucky.pane.domain.WorkdayCalendar
import java.util.Locale

/**
 * 海外地区配置：关闭中国法定调休、不请求电池豁免权限、使用通用英文防拦截引导及禁用商店自更新。
 */
object RegionConfig {
    val appLocale: Locale = Locale.ENGLISH
    const val supportsHolidaySchedule: Boolean = false
    val workdayCalendar: WorkdayCalendar = StandardWorkdayCalendar
    const val showBatteryOptimizationGuide: Boolean = false
    val oemSupport: OemPermissionSupport = GlobalOemPermissionSupport

    fun createStoreUpdateManager(
        appContext: Context,
        deviceStorage: Context,
        settings: AppSettings,
    ): StoreUpdateManager = GlobalStoreUpdateManager
}
