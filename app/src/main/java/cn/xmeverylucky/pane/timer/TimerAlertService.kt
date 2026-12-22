package cn.xmeverylucky.pane.timer

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.ring.AlarmAudioPlayer
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TimerAlertService : Service() {

    @Inject lateinit var settings: AppSettings

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioPlayer: AlarmAudioPlayer
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastStartId: Int = -1
    private var isForegroundActive: Boolean = false
    private var autoStopJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        audioPlayer = AlarmAudioPlayer(this, serviceScope)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true
        when (intent?.action) {
            ACTION_START_ALERT -> {
                val totalDurationMs = intent.getLongExtra(EXTRA_TOTAL_DURATION_MS, TimerEngine.DEFAULT_TIMER_MS)
                startAlertInternal(totalDurationMs)
            }
            else -> {
                if (startedAsForeground && !isForegroundActive) {
                    startInForeground(buildAlertNotification(this, TimerEngine.DEFAULT_TIMER_MS))
                }
                stopAlertInternal()
            }
        }
        return START_NOT_STICKY
    }

    private fun startAlertInternal(totalDurationMs: Long) {
        startInForeground(buildAlertNotification(this, totalDurationMs))
        _isAlerting.value = true
        serviceRunning = true
        DiagLog.log("TimerAlertService foreground started (durationMs=$totalDurationMs)")

        val wl = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pane:timer_alert")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        wl.acquire(MAX_ALERT_MS + 10_000L)
        releaseHandoffWakeLock()

        val candidates = listOfNotNull(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        audioPlayer.playLooping(candidates, crescendoMs = 0L, logTag = "TimerAlertService")
        if (settings.globalVibrate.value) {
            audioPlayer.startVibration(longArrayOf(0, 500, 300, 500, 800), repeat = 0)
        } else {
            audioPlayer.stopVibration()
        }

        autoStopJob?.cancel()
        autoStopJob = serviceScope.launch {
            delay(MAX_ALERT_MS)
            stopAlertInternal()
        }
    }

    private fun stopAlertInternal() {
        autoStopJob?.cancel()
        autoStopJob = null
        if (::audioPlayer.isInitialized) {
            audioPlayer.releaseAll()
        }
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        releaseHandoffWakeLock()
        _isAlerting.value = false
        serviceRunning = false
        isForegroundActive = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (lastStartId != -1) {
            stopSelfResult(lastStartId)
        } else {
            stopSelf()
        }
    }

    override fun onDestroy() {
        isForegroundActive = false
        if (serviceRunning || _isAlerting.value) {
            autoStopJob?.cancel()
            if (::audioPlayer.isInitialized) {
                audioPlayer.releaseAll()
            }
            wakeLock?.takeIf { it.isHeld }?.release()
            wakeLock = null
            releaseHandoffWakeLock()
            _isAlerting.value = false
            serviceRunning = false
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundActive = true
    }

    companion object {
        const val ACTION_START_ALERT = "cn.xmeverylucky.pane.TIMER_START_ALERT"
        const val ACTION_STOP_ALERT = "cn.xmeverylucky.pane.TIMER_STOP_ALERT"
        private const val EXTRA_TOTAL_DURATION_MS = "total_duration_ms"
        private const val EXTRA_STARTED_AS_FOREGROUND = "started_as_foreground"

        private const val NOTIFICATION_ID = 3001
        private const val MAX_ALERT_MS = 3 * 60_000L
        private const val HANDOFF_WAKELOCK_MS = 10_000L

        private val _isAlerting = MutableStateFlow(false)
        val isAlerting: StateFlow<Boolean> = _isAlerting.asStateFlow()

        @Volatile
        private var serviceRunning = false

        private val handoffLock = Any()
        private var handoffWakeLock: PowerManager.WakeLock? = null

        fun acquireHandoffWakeLock(context: Context) {
            synchronized(handoffLock) {
                val wl = handoffWakeLock ?: context.applicationContext
                    .getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pane:timer_handoff")
                    .apply { setReferenceCounted(false) }
                    .also { handoffWakeLock = it }
                wl.acquire(HANDOFF_WAKELOCK_MS)
            }
        }

        fun releaseHandoffWakeLock() {
            synchronized(handoffLock) {
                handoffWakeLock?.takeIf { it.isHeld }?.release()
            }
        }

        fun startAlert(context: Context, totalDurationMs: Long): Boolean {
            val appContext = context.applicationContext
            serviceRunning = true
            return try {
                appContext.startForegroundService(
                    Intent(appContext, TimerAlertService::class.java)
                        .setAction(ACTION_START_ALERT)
                        .putExtra(EXTRA_TOTAL_DURATION_MS, totalDurationMs)
                        .putExtra(EXTRA_STARTED_AS_FOREGROUND, true),
                )
                true
            } catch (e: RuntimeException) {
                serviceRunning = false
                releaseHandoffWakeLock()
                DiagLog.error("TimerAlertService failed to start in foreground, falling back to notification", e)
                postFallbackNotification(appContext, totalDurationMs)
                false
            }
        }

        fun stopAlert(context: Context) {
            val appContext = context.applicationContext
            appContext.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            if (serviceRunning || _isAlerting.value) {
                try {
                    appContext.startService(
                        Intent(appContext, TimerAlertService::class.java)
                            .setAction(ACTION_STOP_ALERT),
                    )
                } catch (e: RuntimeException) {
                    _isAlerting.value = false
                    serviceRunning = false
                    DiagLog.error("TimerAlertService failed to dispatch stop", e)
                }
            }
        }

        private fun postFallbackNotification(context: Context, totalDurationMs: Long) {
            try {
                context.getSystemService(NotificationManager::class.java)
                    ?.notify(NOTIFICATION_ID, buildAlertNotification(context, totalDurationMs))
            } catch (e: SecurityException) {
                DiagLog.error("Timer fallback notification failed", e)
            }
        }

        private fun buildAlertNotification(context: Context, totalDurationMs: Long): Notification {
            val openTimer = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                App.launchTimerIntent(context),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val stopIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID + 1,
                Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_TIMER_STOP_ALERT),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val restartIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID + 2,
                Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_TIMER_RESTART),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val formattedDuration = TimerEngine.formatClock(totalDurationMs)
            return NotificationCompat.Builder(context, App.CHANNEL_TIMER)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle(context.getString(R.string.timer_finished_title))
                .setContentText(context.getString(R.string.timer_notification_duration_format, formattedDuration))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(openTimer)
                .addAction(0, context.getString(R.string.timer_finished_stop), stopIntent)
                .addAction(0, context.getString(R.string.timer_finished_restart), restartIntent)
                .build()
        }
    }
}
