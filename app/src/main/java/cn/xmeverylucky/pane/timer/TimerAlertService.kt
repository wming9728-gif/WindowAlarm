package cn.xmeverylucky.pane.timer

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.ring.AlarmFeedback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 倒计时到期前台响铃与震动服务。
 *
 * 音频播放、音频焦点、Alarm 用途硬件震动与 WakeLock 全部托管在此独立 Service，
 * 不随 TimerScreen 切 Tab 或离开组合树而销毁，且通知栏操作通过 BroadcastReceiver 单向路由至 TimerController。
 */
class TimerAlertService : Service() {

    private var player: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastStartId: Int = -1
    private var isForegroundActive: Boolean = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { stopAlertInternal() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true
        when (intent?.action) {
            ACTION_START_ALERT -> {
                val totalDurationMs = intent.getLongExtra(EXTRA_TOTAL_DURATION_MS, TimerEngine.DEFAULT_TIMER_MS)
                startAlertInternal(totalDurationMs)
            }
            ACTION_STOP_ALERT -> {
                if (startedAsForeground && !isForegroundActive) {
                    startInForeground(buildAlertNotification(this, TimerEngine.DEFAULT_TIMER_MS))
                }
                stopAlertInternal()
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
        val notification = buildAlertNotification(this, totalDurationMs)
        startInForeground(notification)
        _isAlerting.value = true
        serviceRunning = true
        DiagLog.log("TimerAlertService foreground started (durationMs=$totalDurationMs)")

        val wl = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pane:timer_alert")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        wl.acquire(MAX_ALERT_MS + 10_000L)
        releaseHandoffWakeLock()

        startSound()
        if (App.of(this).settings.globalVibrate.value) {
            startVibration()
        } else {
            stopVibration()
        }

        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, MAX_ALERT_MS)
    }

    private fun startSound() {
        releasePlayer()
        val uris = listOfNotNull(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        requestAudioFocus(attrs)
        for (uri in uris) {
            val mp = MediaPlayer()
            val ok = runCatching {
                mp.setAudioAttributes(attrs)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.setOnErrorListener { _, _, _ ->
                    if (player === mp) releasePlayer()
                    true
                }
                mp.prepare()
                mp.start()
            }.isSuccess
            if (ok) {
                DiagLog.log("TimerAlertService playing sound $uri")
                player = mp
                return
            }
            DiagLog.log("TimerAlertService sound failed: $uri")
            runCatching { mp.release() }
        }
        abandonAudioFocus()
    }

    private fun releasePlayer() {
        player?.let { mp ->
            mp.setOnErrorListener(null)
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }

    private fun requestAudioFocus(attrs: AudioAttributes) {
        if (audioFocusRequest != null) return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .build()
        val am = getSystemService(AudioManager::class.java)
        if (am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            audioFocusRequest = req
        }
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { req ->
            runCatching { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
    }

    private fun startVibration() {
        stopVibration()
        vibrator = AlarmFeedback.startVibration(
            context = this,
            pattern = longArrayOf(0, 500, 300, 500, 800),
            repeat = 0,
            isAlarmUsage = true,
        )
    }

    private fun stopVibration() {
        vibrator?.cancel()
        vibrator = null
    }

    private fun stopAlertInternal() {
        handler.removeCallbacks(autoStop)
        releasePlayer()
        abandonAudioFocus()
        stopVibration()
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
            handler.removeCallbacks(autoStop)
            releasePlayer()
            abandonAudioFocus()
            stopVibration()
            wakeLock?.takeIf { it.isHeld }?.release()
            wakeLock = null
            releaseHandoffWakeLock()
            _isAlerting.value = false
            serviceRunning = false
        }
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
            runCatching {
                appContext.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
            }
            if (serviceRunning || _isAlerting.value) {
                runCatching {
                    appContext.startService(
                        Intent(appContext, TimerAlertService::class.java)
                            .setAction(ACTION_STOP_ALERT),
                    )
                }.onFailure {
                    _isAlerting.value = false
                    serviceRunning = false
                    DiagLog.error("TimerAlertService failed to dispatch stop", it)
                }
            }
        }

        private fun postFallbackNotification(context: Context, totalDurationMs: Long) {
            runCatching {
                context.getSystemService(NotificationManager::class.java)
                    .notify(NOTIFICATION_ID, buildAlertNotification(context, totalDurationMs))
            }.onFailure { DiagLog.error("Timer fallback notification failed", it) }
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
