package cn.xmeverylucky.pane.region

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * 按当前发行风味强制绑定应用 Locale，避免在非目标语言系统手机上
 * Material3 DatePicker / TimePicker 等系统与库组件出现中英混杂。
 */
fun Context.withRegionLocale(): Context {
    val locale = RegionConfig.appLocale
    Locale.setDefault(locale)
    val config = Configuration(resources.configuration)
    config.setLocales(LocaleList(locale))
    return createConfigurationContext(config)
}
