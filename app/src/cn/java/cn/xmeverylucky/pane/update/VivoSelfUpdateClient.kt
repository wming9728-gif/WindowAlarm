package cn.xmeverylucky.pane.update

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.RemoteException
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

object VivoSelfUpdateClient {

    private const val DEFAULT_QUERY_TIMEOUT_MS = 5_000L

    fun currentVendor(): StoreVendor =
        StoreUpdateProtocol.detectVendor(Build.MANUFACTURER, Build.BRAND)

    fun isVivoDevice(): Boolean = currentVendor() == StoreVendor.VIVO

    fun isVivoStoreInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(StoreUpdateProtocol.VIVO_APP_STORE_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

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
                val targetPackage = intent.getStringExtra("packageName")?.trim()
                if (targetPackage != appContext.packageName) return
                if (!unregistered.compareAndSet(false, true)) return
                unregisterQuietly(appContext, this)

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
                unregisterQuietly(appContext, receiver)
            }
        }

        cont.invokeOnCancellation { cleanupReceiver() }

        val registered = try {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(StoreUpdateProtocol.VIVO_SELF_UPDATE_RESULT_ACTION),
                ContextCompat.RECEIVER_EXPORTED,
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }

        if (!registered) {
            cleanupReceiver()
            if (cont.isActive) cont.resume(StoreUpdateCheckResult.Unavailable("register_receiver_failed"))
            return@suspendCancellableCoroutine
        }

        val uri = Uri.parse(StoreUpdateProtocol.VIVO_SELF_UPDATE_PROVIDER_URI)
        val param = Bundle().apply {
            putString("packageName", appContext.packageName)
        }
        val dispatched = try {
            val client = appContext.contentResolver.acquireUnstableContentProviderClient(uri)
            if (client == null) {
                false
            } else {
                try {
                    client.call(StoreUpdateProtocol.VIVO_SELF_UPDATE_METHOD, null, param)
                    true
                } finally {
                    client.close()
                }
            }
        } catch (_: RemoteException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }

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
            val started = try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
            if (started) return true
        }
        return false
    }

    private fun unregisterQuietly(context: Context, receiver: BroadcastReceiver) {
        try {
            context.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
        }
    }
}
