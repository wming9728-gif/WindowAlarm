package cn.xmeverylucky.pane

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.os.UserManager
import cn.xmeverylucky.pane.core.di.DeviceProtectedContext
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.format.clearFormatCaches
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.region.withRegionLocale
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.timer.TimerController
import dagger.hilt.android.HiltAndroidApp
import java.util.Locale
import javax.inject.Inject

@HiltAndroidApp
class App : Application() {

    @Inject
    @DeviceProtectedContext
    lateinit var deviceStorage: Context

    @Inject lateinit var settings: AppSettings
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var timerController: TimerController

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base.withRegionLocale())
    }

    override fun onCreate() {
        super.onCreate()
        Locale.setDefault(RegionConfig.appLocale)
        if (BuildConfig.DEBUG) {
            DiagLog.init(deviceStorage.filesDir)
            installCrashLogger()
            DiagLog.log("Process started unlocked=${getSystemService(UserManager::class.java).isUserUnlocked}")
        } else {
            DiagLog.purge(deviceStorage.filesDir)
        }
        createChannels()
        if (settings.privacyAccepted.value) {
            scheduler.reconcileOnAppStart()
            timerController.reconcile("app_start", deferImmediateFire = true)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            clearFormatCaches()
        }
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            DiagLog.error("Crash (thread=${thread.name})", e)
            previous?.uncaughtException(thread, e)
        }
    }

    private fun createChannels() {
        val ring = NotificationChannel(
            CHANNEL_RING,
            getString(R.string.channel_ring_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_ring_desc)
            setSound(null, null)
            enableVibration(false)
        }
        val gentle = NotificationChannel(
            CHANNEL_GENTLE,
            getString(R.string.channel_gentle_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_gentle_desc)
            setSound(null, null)
            enableVibration(false)
        }
        val missed = NotificationChannel(
            CHANNEL_MISSED,
            getString(R.string.channel_missed_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = getString(R.string.channel_missed_desc)
        }
        val timer = NotificationChannel(
            CHANNEL_TIMER,
            getString(R.string.channel_timer_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_timer_desc)
            setSound(null, null)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(ring, gentle, missed, timer))
    }

    companion object {
        const val CHANNEL_RING = "ring"
        const val CHANNEL_GENTLE = "gentle"
        const val CHANNEL_MISSED = "missed"
        const val CHANNEL_TIMER = "timer"
        const val EXTRA_INITIAL_ROUTE = "pane_initial_route"
        const val ROUTE_TIMER = "timer"

        fun launchAppIntent(context: Context): Intent =
            (context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(context.packageName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        fun launchTimerIntent(context: Context): Intent =
            launchAppIntent(context)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_INITIAL_ROUTE, ROUTE_TIMER)
    }
}
