package cn.xmeverylucky.pane.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import cn.xmeverylucky.pane.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class StoreUpdateInfo(
    val versionName: String,
    val versionCode: Long?,
    val grayApkId: String? = null,
)

sealed interface StoreUpdateCheckResult {
    data class Available(val info: StoreUpdateInfo) : StoreUpdateCheckResult
    data class UpToDate(val message: String? = null) : StoreUpdateCheckResult
    data class Unavailable(val reason: String) : StoreUpdateCheckResult
}

/**
 * 大陆渠道应用商店自更新客户端（零 INTERNET 权限）。
 */
object VivoSelfUpdateClient {

    private const val DEFAULT_QUERY_TIMEOUT_MS = 5_000L

    fun currentVendor(): StoreVendor =
        StoreUpdateProtocol.detectVendor(Build.MANUFACTURER, Build.BRAND)

    fun isVivoDevice(): Boolean = currentVendor() == StoreVendor.VIVO

    fun isVivoStoreInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(StoreUpdateProtocol.VIVO_APP_STORE_PACKAGE, 0)
        true
    }.getOrDefault(false)

    suspend fun queryVivoUpdate(
        context: Context,
        currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
        timeoutMs: Long = DEFAULT_QUERY_TIMEOUT_MS,
    ): StoreUpdateCheckResult {
        if (!isVivoDevice()) {
            return StoreUpdateCheckResult.Unavailable("not_vivo_device")
        }
        val appContext = context.applicationContext
        if (!isVivoStoreInstalled(appContext)) {
            return StoreUpdateCheckResult.Unavailable("vivo_store_not_installed")
        }

        val result = withTimeoutOrNull(timeoutMs) {
            queryVivoUpdateInternal(appContext, currentVersionCode)
        }
        return result ?: StoreUpdateCheckResult.Unavailable("timeout")
    }

    private suspend fun queryVivoUpdateInternal(
        appContext: Context,
        currentVersionCode: Long,
    ): StoreUpdateCheckResult = suspendCancellableCoroutine { cont ->
        val unregistered = AtomicBoolean(false)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                // 优先校验目标包名，阻止三方应用在 5 秒窗口内伪造广播或提前注销合法接收器
                val targetPackage = intent.getStringExtra("packageName")?.trim()
                if (targetPackage != appContext.packageName) return
                if (!unregistered.compareAndSet(false, true)) return
                runCatching { appContext.unregisterReceiver(this) }

                val resultCode = intent.getIntExtra("resultCode", -1)
                val resultMsg = intent.getStringExtra("resultMsg")
                val versionName = intent.getStringExtra("versionName").orEmpty().trim()
                val versionCodeRaw = intent.getStringExtra("versionCode")
                val grayApkId = intent.getStringExtra("grayApkId")?.trim()?.takeIf { it.isNotEmpty() }

                val parsedResult = when {
                    resultCode != 0 -> StoreUpdateCheckResult.Unavailable("result_code_$resultCode")
                    StoreUpdateProtocol.isRemoteVersionNewer(versionCodeRaw, currentVersionCode) -> {
                        StoreUpdateCheckResult.Available(
                            StoreUpdateInfo(
                                versionName = versionName.ifEmpty { versionCodeRaw.orEmpty() },
                                versionCode = StoreUpdateProtocol.parseVersionCode(versionCodeRaw),
                                grayApkId = grayApkId,
                            ),
                        )
                    }
                    else -> StoreUpdateCheckResult.UpToDate(resultMsg)
                }
                if (cont.isActive) cont.resume(parsedResult)
            }
        }

        fun cleanupReceiver() {
            if (unregistered.compareAndSet(false, true)) {
                runCatching { appContext.unregisterReceiver(receiver) }
            }
        }

        cont.invokeOnCancellation { cleanupReceiver() }

        // 按官方文档要求：必须在调用 ContentProvider 之前先注册结果广播接收器
        val registered = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(StoreUpdateProtocol.VIVO_SELF_UPDATE_RESULT_ACTION),
                ContextCompat.RECEIVER_EXPORTED,
            )
            true
        }.getOrDefault(false)

        if (!registered) {
            cleanupReceiver()
            if (cont.isActive) cont.resume(StoreUpdateCheckResult.Unavailable("register_receiver_failed"))
            return@suspendCancellableCoroutine
        }

        val uri = Uri.parse(StoreUpdateProtocol.VIVO_SELF_UPDATE_PROVIDER_URI)
        val param = Bundle().apply {
            putString("packageName", appContext.packageName)
        }
        val dispatched = runCatching {
            val client = appContext.contentResolver.acquireUnstableContentProviderClient(uri)
                ?: return@runCatching false
            try {
                client.call(StoreUpdateProtocol.VIVO_SELF_UPDATE_METHOD, null, param)
                true
            } finally {
                client.close()
            }
        }.getOrDefault(false)

        if (!dispatched) {
            cleanupReceiver()
            if (cont.isActive) cont.resume(StoreUpdateCheckResult.Unavailable("provider_unavailable"))
        }
    }

    suspend fun queryVivoUpdateAsync(
        context: Context,
        currentVersionCode: Long = BuildConfig.VERSION_CODE.toLong(),
        timeoutMs: Long = DEFAULT_QUERY_TIMEOUT_MS,
    ): StoreUpdateCheckResult = withContext(Dispatchers.IO) {
        queryVivoUpdate(context, currentVersionCode, timeoutMs)
    }

    fun launchStoreUpdate(
        context: Context,
        options: VivoUpdateOptions = StoreUpdateProtocol.DEFAULT_VIVO_OPTIONS,
    ): Boolean {
        val targets = StoreUpdateProtocol.buildVendorStoreTargets(
            vendor = currentVendor(),
            appPackageName = context.packageName,
            vivoOptions = options,
        )
        for (target in targets) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target.uri)).apply {
                target.packageName?.let(::setPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return true
            }
        }
        return false
    }
}
