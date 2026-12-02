package cn.xmeverylucky.pane.update

import cn.xmeverylucky.pane.region.DeviceVendor
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * 商店更新支持的设备厂商分类。
 */
enum class StoreVendor {
    VIVO,
    OPPO,
    XIAOMI,
    HONOR,
    HUAWEI,
    MEIZU,
    SAMSUNG,
    OTHER,
}

/**
 * vivo 应用商店自更新调起参数。
 */
data class VivoUpdateOptions(
    val delayInstall: Boolean = false,
    val halfScreen: Boolean = false,
    val grayApkId: String? = null,
)

/**
 * 商店详情页/更新页跳转目标。
 */
data class StoreLaunchTarget(
    val uri: String,
    val packageName: String? = null,
)

/**
 * 商店更新协议纯逻辑封装（不依赖 Android Framework，便于单元测试）。
 */
object StoreUpdateProtocol {

    const val VIVO_APP_STORE_PACKAGE = "com.bbk.appstore"
    const val VIVO_SELF_UPDATE_PROVIDER_URI = "content://com.bbk.appstore.self_update_query"
    const val VIVO_SELF_UPDATE_METHOD = "queryUpdate"
    const val VIVO_SELF_UPDATE_RESULT_ACTION = "third.self.update.action.SELF_UPDATE_RESULT"
    const val AUTO_CHECK_COOLDOWN_MS = 24L * 60L * 60L * 1000L

    val DEFAULT_VIVO_OPTIONS = VivoUpdateOptions(
        delayInstall = false,
        halfScreen = false,
    )

    fun detectVendor(manufacturer: String?, brand: String?): StoreVendor =
        when (DeviceVendor.detect(manufacturer, brand)) {
            DeviceVendor.VIVO -> StoreVendor.VIVO
            DeviceVendor.OPPO -> StoreVendor.OPPO
            DeviceVendor.XIAOMI -> StoreVendor.XIAOMI
            DeviceVendor.HONOR -> StoreVendor.HONOR
            DeviceVendor.HUAWEI -> StoreVendor.HUAWEI
            DeviceVendor.MEIZU -> StoreVendor.MEIZU
            DeviceVendor.SAMSUNG -> StoreVendor.SAMSUNG
            DeviceVendor.GOOGLE, DeviceVendor.OTHER -> StoreVendor.OTHER
        }

    fun buildVivoUpdateUri(
        appPackageName: String,
        options: VivoUpdateOptions = DEFAULT_VIVO_OPTIONS,
    ): String = buildString {
        append("market://details?id=")
        append(encodeParam(appPackageName))
        append("&th_name=self_update")
        if (options.delayInstall) {
            append("&th_update_delay=1")
        }
        if (options.halfScreen) {
            append("&th_update_half=1")
        }
        val grayId = options.grayApkId?.trim()
        if (!grayId.isNullOrEmpty()) {
            append("&gray_apk_id=")
            append(encodeParam(grayId))
        }
    }

    fun buildVendorStoreTargets(
        vendor: StoreVendor,
        appPackageName: String,
        vivoOptions: VivoUpdateOptions = DEFAULT_VIVO_OPTIONS,
    ): List<StoreLaunchTarget> {
        val encodedPkg = encodeParam(appPackageName)
        val genericMarket = StoreLaunchTarget("market://details?id=$encodedPkg")
        return when (vendor) {
            StoreVendor.VIVO -> listOf(
                StoreLaunchTarget(
                    uri = buildVivoUpdateUri(appPackageName, vivoOptions),
                    packageName = VIVO_APP_STORE_PACKAGE,
                ),
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg",
                    packageName = VIVO_APP_STORE_PACKAGE,
                ),
                genericMarket,
            )
            StoreVendor.OPPO -> listOf(
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg&caller=$encodedPkg&atd=false",
                    packageName = "com.heytap.market",
                ),
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg&caller=$encodedPkg&atd=false",
                    packageName = "com.oppo.market",
                ),
                genericMarket,
            )
            StoreVendor.XIAOMI -> listOf(
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg",
                    packageName = "com.xiaomi.market",
                ),
                genericMarket,
            )
            StoreVendor.HONOR -> listOf(
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg",
                    packageName = "com.hihonor.appmarket",
                ),
                genericMarket,
            )
            StoreVendor.HUAWEI -> listOf(
                StoreLaunchTarget(
                    uri = "appmarket://details?id=$encodedPkg",
                    packageName = "com.huawei.appmarket",
                ),
                StoreLaunchTarget(
                    uri = "market://details?id=$encodedPkg",
                    packageName = "com.huawei.appmarket",
                ),
                genericMarket,
            )
            StoreVendor.MEIZU -> listOf(
                StoreLaunchTarget(
                    uri = "mstore://details?package_name=$encodedPkg&source_apkname=$encodedPkg",
                ),
                genericMarket,
            )
            StoreVendor.SAMSUNG -> listOf(
                StoreLaunchTarget(
                    uri = "samsungapps://ProductDetail/$encodedPkg",
                ),
                genericMarket,
            )
            StoreVendor.OTHER -> listOf(genericMarket)
        }
    }

    fun parseVersionCode(raw: String?): Long? =
        raw?.trim()?.toLongOrNull()?.takeIf { it > 0L }

    fun isRemoteVersionNewer(remoteVersionCode: String?, currentVersionCode: Long): Boolean {
        val parsed = parseVersionCode(remoteVersionCode) ?: return true
        return parsed > currentVersionCode
    }

    fun shouldRunSilentCheck(
        lastCheckAtMillis: Long,
        nowMillis: Long,
        cooldownMillis: Long = AUTO_CHECK_COOLDOWN_MS,
    ): Boolean {
        if (lastCheckAtMillis <= 0L) return true
        if (nowMillis < lastCheckAtMillis) return true
        return nowMillis - lastCheckAtMillis >= cooldownMillis
    }

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}
