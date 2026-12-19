package cn.xmeverylucky.pane.region

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 海外渠道零开销商店更新空实现（更新完全交由 Google Play 托管）。
 */
object GlobalStoreUpdateManager : StoreUpdateManager {
    private val emptyString = MutableStateFlow<String?>(null)
    private val notChecking = MutableStateFlow(false)
    private val emptyPrompt = MutableStateFlow<StoreUpdatePrompt?>(null)

    override val isSupported: Boolean = false
    override val availableVersionName: StateFlow<String?> = emptyString.asStateFlow()
    override val isChecking: StateFlow<Boolean> = notChecking.asStateFlow()
    override val pendingPrompt: StateFlow<StoreUpdatePrompt?> = emptyPrompt.asStateFlow()

    override fun onAppReady(scope: CoroutineScope) = Unit
    override fun checkManually(scope: CoroutineScope) = Unit
    override fun confirmUpdatePrompt() = Unit
    override fun dismissUpdatePrompt() = Unit
    override fun onPrivacyRevoked() = Unit
}
