package cn.xmeverylucky.pane.region

import android.content.Context
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.ChinaHolidayCalendar
import cn.xmeverylucky.pane.domain.WorkdayCalendar
import cn.xmeverylucky.pane.update.CnStoreUpdateManager
import java.util.Locale

/**
 * 中国大陆渠道配置：启用法定节假日排程、电池优化指引、大陆厂商防拦截指引及零联网商店更新。
 */
object RegionConfig {
    val appLocale: Locale = Locale.SIMPLIFIED_CHINESE
    const val supportsHolidaySchedule: Boolean = true
    val workdayCalendar: WorkdayCalendar = ChinaHolidayCalendar
    const val showBatteryOptimizationGuide: Boolean = true
    val oemSupport: OemPermissionSupport = CnOemPermissionSupport

    fun createStoreUpdateManager(
        appContext: Context,
        deviceStorage: Context,
        settings: AppSettings,
    ): StoreUpdateManager = CnStoreUpdateManager(appContext, deviceStorage, settings)
}
