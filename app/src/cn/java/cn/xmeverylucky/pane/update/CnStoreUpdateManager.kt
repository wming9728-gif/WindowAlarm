package cn.xmeverylucky.pane.update

import android.app.Activity
import android.content.Context
import android.widget.Toast
import cn.xmeverylucky.pane.BuildConfig
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.region.StoreUpdatePrompt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 大陆渠道商店更新管理器：独立管理更新缓存、vivo 静默巡检、手动检查与弹窗交互。
 */
class CnStoreUpdateManager(
    private val appContext: Context,
    deviceStorage: Context,
    private val settings: AppSettings,
) : StoreUpdateManager {

    private val prefs = deviceStorage.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var cachedInfo: StoreUpdateInfo? = if (settings.privacyAccepted.value) {
        readCachedUpdate(BuildConfig.VERSION_CODE.toLong())
    } else {
        null
    }

    private val _availableVersionName = MutableStateFlow(cachedInfo?.versionName)
    override val availableVersionName: StateFlow<String?> = _availableVersionName.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    override val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _pendingPrompt = MutableStateFlow<StoreUpdatePrompt?>(null)
    override val pendingPrompt: StateFlow<StoreUpdatePrompt?> = _pendingPrompt.asStateFlow()

    override val isSupported: Boolean = true

    override fun onAppReady(scope: CoroutineScope) {
        if (!settings.privacyAccepted.value ||
            !settings.onboardingCompleted.value ||
            !settings.zone.value.isConfigured ||
            !VivoSelfUpdateClient.isVivoDevice()
        ) {
            return
        }
        val now = System.currentTimeMillis()
        if (!StoreUpdateProtocol.shouldRunSilentCheck(lastCheckAtMillis(), now)) {
            return
        }
        scope.launch {
            delay(1_500L)
            when (val result = VivoSelfUpdateClient.queryVivoUpdateAsync(appContext)) {
                is StoreUpdateCheckResult.Available -> applyAvailable(result.info, showPrompt = false)
                is StoreUpdateCheckResult.UpToDate -> clearAvailable(recordCheckTime = true)
                is StoreUpdateCheckResult.Unavailable -> {
                    // 仅记录检查时间戳，保留已有有效缓存并避免短时间内反复尝试
                    recordCheck(
                        checkedAtMillis = System.currentTimeMillis(),
                        info = cachedInfo,
                    )
                }
            }
        }
    }

    override fun checkManually(activity: Activity, scope: CoroutineScope) {
        if (_isChecking.value) return
        if (!VivoSelfUpdateClient.isVivoDevice()) {
            if (!VivoSelfUpdateClient.launchStoreUpdate(activity)) {
                Toast.makeText(activity, activity.getString(R.string.about_update_no_store), Toast.LENGTH_SHORT).show()
            }
            return
        }
        _isChecking.value = true
        scope.launch {
            try {
                when (val result = VivoSelfUpdateClient.queryVivoUpdateAsync(appContext)) {
                    is StoreUpdateCheckResult.Available -> applyAvailable(result.info, showPrompt = true)
                    is StoreUpdateCheckResult.UpToDate -> {
                        clearAvailable(recordCheckTime = true)
                        Toast.makeText(
                            activity,
                            activity.getString(R.string.about_update_up_to_date),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    is StoreUpdateCheckResult.Unavailable -> {
                        if (!VivoSelfUpdateClient.launchStoreUpdate(activity)) {
                            Toast.makeText(
                                activity,
                                activity.getString(R.string.about_update_no_store),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            } finally {
                _isChecking.value = false
            }
        }
    }

    override fun confirmUpdatePrompt(activity: Activity) {
        _pendingPrompt.value = null
        val options = StoreUpdateProtocol.DEFAULT_VIVO_OPTIONS.copy(
            grayApkId = cachedInfo?.grayApkId,
        )
        if (!VivoSelfUpdateClient.launchStoreUpdate(activity, options)) {
            Toast.makeText(activity, activity.getString(R.string.about_update_no_store), Toast.LENGTH_SHORT).show()
        }
    }

    override fun dismissUpdatePrompt() {
        _pendingPrompt.value = null
    }

    override fun onPrivacyRevoked() {
        cachedInfo = null
        _availableVersionName.value = null
        _pendingPrompt.value = null
        prefs.edit().clear().apply()
    }

    private fun applyAvailable(info: StoreUpdateInfo, showPrompt: Boolean) {
        cachedInfo = info
        _availableVersionName.value = info.versionName
        recordCheck(System.currentTimeMillis(), info)
        if (showPrompt) {
            _pendingPrompt.value = StoreUpdatePrompt(info.versionName)
        }
    }

    private fun clearAvailable(recordCheckTime: Boolean) {
        cachedInfo = null
        _availableVersionName.value = null
        if (recordCheckTime) {
            recordCheck(System.currentTimeMillis(), null)
        }
    }

    private fun lastCheckAtMillis(): Long = prefs.getLong(KEY_LAST_CHECK_AT, 0L)

    private fun recordCheck(checkedAtMillis: Long, info: StoreUpdateInfo?) {
        prefs.edit().apply {
            putLong(KEY_LAST_CHECK_AT, checkedAtMillis)
            if (info != null && info.versionName.isNotBlank()) {
                putString(KEY_VERSION_NAME, info.versionName)
                putLong(KEY_VERSION_CODE, info.versionCode ?: -1L)
                putString(KEY_GRAY_APK_ID, info.grayApkId)
            } else {
                remove(KEY_VERSION_NAME)
                remove(KEY_VERSION_CODE)
                remove(KEY_GRAY_APK_ID)
            }
        }.apply()
    }

    private fun readCachedUpdate(currentVersionCode: Long): StoreUpdateInfo? {
        val name = prefs.getString(KEY_VERSION_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val code = prefs.getLong(KEY_VERSION_CODE, -1L).takeIf { it > 0L }
        if (code != null && code <= currentVersionCode) {
            prefs.edit()
                .remove(KEY_VERSION_NAME)
                .remove(KEY_VERSION_CODE)
                .remove(KEY_GRAY_APK_ID)
                .apply()
            return null
        }
        return StoreUpdateInfo(
            versionName = name,
            versionCode = code,
            grayApkId = prefs.getString(KEY_GRAY_APK_ID, null)?.takeIf { it.isNotBlank() },
        )
    }

    companion object {
        private const val PREFS_NAME = "store_update"
        private const val KEY_LAST_CHECK_AT = "last_store_update_check_at"
        private const val KEY_VERSION_NAME = "cached_store_update_version_name"
        private const val KEY_VERSION_CODE = "cached_store_update_version_code"
        private const val KEY_GRAY_APK_ID = "cached_store_update_gray_id"
    }
}
