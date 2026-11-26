package cn.xmeverylucky.pane.ring

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.ui.describeWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalTime

class RingService : Service() {

    private var player: MediaPlayer? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { stopRinging() }
    private var crescendoTask: Runnable? = null
    private var popupCheck: Runnable? = null
    private var screenOffReceiver: BroadcastReceiver? = null
    private val screenOffSnoozeGuard = ScreenOffSnoozeGuard()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getLongExtra(EXTRA_ALARM_ID, -1) ?: -1
        val triggerDelayMs = intent?.getLongExtra(EXTRA_TRIGGER_DELAY_MS, 0L) ?: 0L
        when (intent?.action) {
            ACTION_RING -> ring(id, triggerDelayMs)
            ACTION_SNOOZE -> snooze(id)
            ACTION_END_WINDOW -> endWindow(id)
            else -> stopRinging()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: Long, triggerDelayMs: Long) {
        val isTest = id == TEST_ALARM_ID
        val alarm = if (isTest) testAlarm() else App.of(this).store.get(id)
        if (alarm == null) {
            startInForeground(buildNotification(Alarm(id = id)))
            releaseHandoffWakeLock()
            return stopRinging()
        }
        startInForeground(buildNotification(alarm))
        DiagLog.log("闹钟#$id 响铃服务已在前台运行，延迟=${triggerDelayMs}ms，全屏通知权限=${canFullScreen()}，响铃通知重要程度=${ringChannelImportance(this)}")
        _ringing.value = Ringing(alarm.id, Instant.now(), triggerDelayMs)
        registerScreenOffReceiver()
        showRingScreen(alarm.id, triggerDelayMs)

        val wl = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pane:ring")
            .apply { setReferenceCounted(false) }
            .also { wakeLock = it }
        wl.acquire(MAX_RING_MS + 10_000)
        releaseHandoffWakeLock()
        val duration = when {
            isTest -> TEST_RING_MAX_MS
            alarm.mode == AlarmMode.REPEAT_IN_WINDOW ->
                (alarm.intervalMinutes * 60_000L - 10_000).coerceIn(20_000, 60_000)
            else -> MAX_RING_MS
        }
        val settings = App.of(this).settings
        startSound(alarm, duration, settings.crescendoSeconds.value)
        if (settings.globalVibrate.value && alarm.vibrate) startVibration() else stopVibration()

        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, duration)
    }

    private fun snooze(id: Long) {
        if (id == TEST_ALARM_ID) {
            stopRinging()
            return
        }
        val app = App.of(this)
        app.store.update(id) {
            it.copy(enabled = true, snoozeAt = Instant.now().plusSeconds(it.snoozeMinutes * 60L).toEpochMilli())
        }?.let { app.scheduler.sync(it) }
        stopRinging()
    }

    private fun endWindow(id: Long) {
        if (id == TEST_ALARM_ID) {
            stopRinging()
            return
        }
        val app = App.of(this)
        val firedAt = _ringing.value?.takeIf { it.alarmId == id }?.firedAt ?: Instant.now()
        app.store.update(id) { alarm ->
            val end = NextTriggerCalculator.currentWindowEnd(alarm, firedAt, app.settings.alarmZone())
            alarm.copy(dismissedUntil = (end ?: firedAt).toEpochMilli(), snoozeAt = null)
        }?.let { app.scheduler.sync(it) }
        stopRinging()
    }

    private fun releasePlayer() {
        crescendoTask?.let(handler::removeCallbacks)
        crescendoTask = null
        player?.let { mp ->
            mp.setOnErrorListener(null)
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }

    private fun startSound(alarm: Alarm, ringDurationMs: Long, crescendoSeconds: Int) {
        releasePlayer()
        if (alarm.ringtoneUri == GentleReminderNotifier.SILENT_URI) {
            abandonAudioFocus()
            return
        }
        val uris = listOfNotNull(
            alarm.ringtoneUri?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val crescendoMs = AlarmFeedback.effectiveCrescendoMs(crescendoSeconds, ringDurationMs)
        requestAudioFocus(alarmAttrs)
        for (uri in uris) {
            val mp = MediaPlayer()
            var pendingCrescendo: Runnable? = null
            val ok = runCatching {
                mp.setAudioAttributes(alarmAttrs)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.setOnErrorListener { _, _, _ ->
                    if (player === mp) releasePlayer()
                    true
                }
                mp.prepare()
                if (crescendoMs > 0L) {
                    pendingCrescendo = AlarmFeedback.startCrescendo(mp, crescendoMs, handler) { player === mp }
                }
                mp.start()
            }.isSuccess
            if (ok) {
                DiagLog.log("闹钟#${alarm.id} 正在播放铃声 $uri（渐强=${crescendoMs}ms）")
                player = mp
                crescendoTask = pendingCrescendo
                return
            }
            pendingCrescendo?.let(handler::removeCallbacks)
            DiagLog.log("闹钟#${alarm.id} 铃声无法播放 $uri")
            runCatching { mp.release() }
        }
        abandonAudioFocus()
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

    private fun showRingScreen(id: Long, triggerDelayMs: Long) {
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val screenOff = !getSystemService(PowerManager::class.java).isInteractive
        val startedLockedOrOff = locked || screenOff
        // 先建立监视状态再拉起 Activity，防止 onCreate 回调早于初始化
        synchronized(watchLock) {
            popupWatch = PopupWatchState(
                alarmId = id,
                isTest = id == TEST_ALARM_ID,
                startedLockedOrOff = startedLockedOrOff,
                triggerDelayMs = triggerDelayMs,
            )
        }
        if (RingActivity.shown) {
            onRingActivityShown(this, id)
            return
        }
        runCatching {
            startActivity(
                Intent(this, RingActivity::class.java)
                    .putExtra(EXTRA_ALARM_ID, id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            )
        }.onFailure { DiagLog.error("闹钟#$id 直接打开响铃界面失败", it) }
        popupCheck?.let(handler::removeCallbacks)
        popupCheck = Runnable {
            if (_ringing.value?.alarmId != id) return@Runnable
            val decision = synchronized(watchLock) {
                val current = popupWatch ?: return@Runnable
                val result = RingPopupPolicy.onCheckTimeout(current, RingActivity.shown)
                popupWatch = result.nextState
                result
            }
            decision.lockScreenPopupFailed?.let { failed ->
                setLockScreenPopupFailed(this, failed)
                if (failed) DiagLog.log("闹钟#$id 锁屏响铃时响铃界面没有自动弹出")
            }
            decision.testResult?.let { _testRingResult.value = it }
        }.also { handler.postDelayed(it, POPUP_CHECK_MS) }
    }

    private fun canFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    private fun startVibration() {
        stopVibration()
        vibrator = AlarmFeedback.startVibration(
            context = this,
            pattern = longArrayOf(0, 800, 600),
            repeat = 0,
            isAlarmUsage = true,
        )
    }

    private fun stopVibration() {
        vibrator?.cancel()
        vibrator = null
    }

    private fun registerScreenOffReceiver() {
        unregisterScreenOffReceiver()
        val interactive = getSystemService(PowerManager::class.java).isInteractive
        screenOffSnoozeGuard.onRingingStarted(interactive, SystemClock.elapsedRealtime())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val now = SystemClock.elapsedRealtime()
                when (intent.action) {
                    Intent.ACTION_SCREEN_ON -> screenOffSnoozeGuard.onScreenOn(now)
                    Intent.ACTION_SCREEN_OFF -> {
                        val current = _ringing.value ?: return
                        if (screenOffSnoozeGuard.shouldTriggerOnScreenOff(now)) {
                            DiagLog.log("闹钟#${current.alarmId} 检测到电源键熄屏，触发贪睡")
                            snooze(current.alarmId)
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenOffReceiver = receiver
    }

    private fun unregisterScreenOffReceiver() {
        screenOffReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenOffReceiver = null
        screenOffSnoozeGuard.reset()
    }

    private fun stopRinging() {
        unregisterScreenOffReceiver()
        handler.removeCallbacks(autoStop)
        popupCheck?.let(handler::removeCallbacks)
        popupCheck = null
        synchronized(watchLock) { popupWatch = null }
        releasePlayer()
        abandonAudioFocus()
        stopVibration()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        releaseHandoffWakeLock()
        _ringing.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        unregisterScreenOffReceiver()
        if (_ringing.value != null) stopRinging()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(alarm: Alarm): Notification {
        val isTest = alarm.id == TEST_ALARM_ID
        val open = PendingIntent.getActivity(
            this, alarm.id.toInt(),
            Intent(this, RingActivity::class.java)
                .putExtra(EXTRA_ALARM_ID, alarm.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, App.CHANNEL_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(if (isTest) "锁屏模拟响铃测试" else alarm.label.ifBlank { "闹钟" })
            .setContentText(
                if (isTest) "若能自动亮屏弹出关闭界面，说明防拦截配置已生效" else describeWindow(alarm),
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (!isTest) {
            builder.addAction(0, "贪睡 ${alarm.snoozeMinutes} 分钟", actionIntent(ACTION_SNOOZE, alarm.id))
        }
        builder.addAction(0, "关闭", actionIntent(ACTION_DISMISS, alarm.id))
        if (!isTest && alarm.mode == AlarmMode.REPEAT_IN_WINDOW) {
            builder.addAction(0, "结束本轮", actionIntent(ACTION_END_WINDOW, alarm.id))
        }
        return builder.build()
    }

    private fun actionIntent(action: String, id: Long): PendingIntent =
        PendingIntent.getService(
            this, action.hashCode() + id.toInt(),
            Intent(this, RingService::class.java).setAction(action).putExtra(EXTRA_ALARM_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    data class Ringing(val alarmId: Long, val firedAt: Instant, val triggerDelayMs: Long = 0L)

    companion object {
        const val TEST_ALARM_ID = -100L
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_TRIGGER_DELAY_MS = "trigger_delay_ms"
        const val ACTION_RING = "cn.xmeverylucky.pane.RING"
        const val ACTION_SNOOZE = "cn.xmeverylucky.pane.SNOOZE"
        const val ACTION_DISMISS = "cn.xmeverylucky.pane.DISMISS"
        const val ACTION_END_WINDOW = "cn.xmeverylucky.pane.END_WINDOW"
        private const val NOTIFICATION_ID = 1
        private const val MAX_RING_MS = 5 * 60_000L
        private const val TEST_RING_MAX_MS = 30_000L
        private const val HANDOFF_WAKELOCK_MS = 5_000L
        private const val POPUP_CHECK_MS = 4_000L
        private const val PREFS = "ring"
        private const val KEY_POPUP_FAILED = "lock_screen_popup_failed"

        private val _ringing = MutableStateFlow<Ringing?>(null)
        val ringing: StateFlow<Ringing?> = _ringing.asStateFlow()

        private val _testRingResult = MutableStateFlow<TestRingResult?>(null)
        val testRingResult: StateFlow<TestRingResult?> = _testRingResult.asStateFlow()

        private val watchLock = Any()
        @Volatile
        private var popupWatch: PopupWatchState? = null

        private val handoffLock = Any()
        private var handoffWakeLock: PowerManager.WakeLock? = null

        fun testAlarm(): Alarm = Alarm(
            id = TEST_ALARM_ID,
            label = "锁屏模拟响铃测试",
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.now(),
            vibrate = true,
            snoozeMinutes = 1,
        )

        fun clearTestRingResult() {
            _testRingResult.value = null
        }

        fun acquireHandoffWakeLock(context: Context) {
            synchronized(handoffLock) {
                val wl = handoffWakeLock ?: context.applicationContext
                    .getSystemService(PowerManager::class.java)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Pane:alarm_handoff")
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

        fun onRingActivityShown(context: Context, alarmId: Long) {
            val decision = synchronized(watchLock) {
                val current = popupWatch ?: return
                val result = RingPopupPolicy.onActivityShown(current, alarmId)
                popupWatch = result.nextState
                result
            }
            decision.lockScreenPopupFailed?.let { setLockScreenPopupFailed(context, it) }
            decision.testResult?.let { _testRingResult.value = it }
        }

        fun start(context: Context, alarmId: Long, triggerDelayMs: Long = 0L) {
            context.startForegroundService(
                Intent(context, RingService::class.java)
                    .setAction(ACTION_RING)
                    .putExtra(EXTRA_ALARM_ID, alarmId)
                    .putExtra(EXTRA_TRIGGER_DELAY_MS, triggerDelayMs),
            )
        }

        fun lockScreenPopupFailed(context: Context): Boolean =
            prefs(context).getBoolean(KEY_POPUP_FAILED, false)

        private fun setLockScreenPopupFailed(context: Context, failed: Boolean) {
            prefs(context).edit().putBoolean(KEY_POPUP_FAILED, failed).apply()
        }

        private fun prefs(context: Context) =
            context.createDeviceProtectedStorageContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun ringChannelImportance(context: Context): Int =
            context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(App.CHANNEL_RING)?.importance ?: NotificationManager.IMPORTANCE_NONE

        fun send(context: Context, action: String, alarmId: Long) {
            context.startService(
                Intent(context, RingService::class.java).setAction(action).putExtra(EXTRA_ALARM_ID, alarmId),
            )
        }
    }
}

internal class ScreenOffSnoozeGuard(
    private val guardMs: Long = DEFAULT_GUARD_MS,
) {
    private var screenWasInteractive = false
    private var screenReadyAtElapsedMs = 0L

    fun onRingingStarted(isInteractiveNow: Boolean, nowElapsedMs: Long) {
        screenWasInteractive = isInteractiveNow
        screenReadyAtElapsedMs = if (isInteractiveNow) nowElapsedMs else 0L
    }

    fun onScreenOn(nowElapsedMs: Long) {
        screenWasInteractive = true
        screenReadyAtElapsedMs = nowElapsedMs
    }

    fun shouldTriggerOnScreenOff(nowElapsedMs: Long): Boolean {
        if (!screenWasInteractive) return false
        return nowElapsedMs - screenReadyAtElapsedMs >= guardMs
    }

    fun reset() {
        screenWasInteractive = false
        screenReadyAtElapsedMs = 0L
    }

    companion object {
        const val DEFAULT_GUARD_MS = 500L
    }
}
