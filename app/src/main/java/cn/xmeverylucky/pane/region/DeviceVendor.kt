package cn.xmeverylucky.pane.region

import android.os.Build

/**
 * 统一的设备品牌识别分类，供权限引导与渠道商店更新模块复用。
 */
enum class DeviceVendor {
    VIVO,
    OPPO,
    XIAOMI,
    HONOR,
    HUAWEI,
    MEIZU,
    SAMSUNG,
    GOOGLE,
    OTHER,
    ;

    companion object {
        fun current(): DeviceVendor = detect(Build.MANUFACTURER, Build.BRAND)

        fun detect(manufacturer: String?, brand: String?): DeviceVendor {
            val key = "${manufacturer.orEmpty()} ${brand.orEmpty()}".lowercase()
            return when {
                "vivo" in key || "iqoo" in key -> VIVO
                "oppo" in key || "oneplus" in key || "realme" in key -> OPPO
                "xiaomi" in key || "redmi" in key || "poco" in key -> XIAOMI
                "honor" in key -> HONOR
                "huawei" in key -> HUAWEI
                "meizu" in key -> MEIZU
                "samsung" in key -> SAMSUNG
                "google" in key -> GOOGLE
                else -> OTHER
            }
        }
    }
}
