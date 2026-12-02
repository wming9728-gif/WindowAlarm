package cn.xmeverylucky.pane.region

import android.app.Activity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * 发现可更新版本时的弹窗展示信息（隐藏渠道内部灰度包等实现细节）。
 */
data class StoreUpdatePrompt(val versionName: String)

/**
 * 商店更新管理契约：大陆渠道实现应用商店自更新，海外渠道提供零开销空实现。
 */
interface StoreUpdateManager {
    val isSupported: Boolean
    val availableVersionName: StateFlow<String?>
    val isChecking: StateFlow<Boolean>
    val pendingPrompt: StateFlow<StoreUpdatePrompt?>

    fun onAppReady(scope: CoroutineScope)
    fun checkManually(activity: Activity, scope: CoroutineScope)
    fun confirmUpdatePrompt(activity: Activity)
    fun dismissUpdatePrompt()
    fun onPrivacyRevoked()
}
