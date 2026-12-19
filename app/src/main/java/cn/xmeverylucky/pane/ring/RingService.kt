package cn.xmeverylucky.pane.ring

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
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
import cn.xmeverylucky.pane.domain.RingBehavior
import cn.xmeverylucky.pane.format.describeWindow
import cn.xmeverylucky.pane.scheduler.MissedAlarmNotifier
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
    private var lastStartId: Int = -1
    private var isForegroundActive: Boolean = false
    private var currentNotification: Notification? = null
    private var currentIsSilent: Boolean = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { handleAutoStop() }
    private var crescendoTask: Runnable? = null
    private var popupCheck: Runnable? = null
    private var screenOffReceiver: BroadcastReceiver? = null
    private val screenOffSnoozeGuard = ScreenOffSnoozeGuard()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val id = intent?.getLongExtra(EXTRA_ALARM_ID, -1) ?: -1
        val triggerDelayMs = intent?.getLongExtra(EXTRA_TRIGGER_DELAY_MS, 0L) ?: 0L
        val scheduledAtMillis = intent?.getLongExtra(EXTRA_SCHEDULED_AT, -1L) ?: -1L
        val forceStop = intent?.getBooleanExtra(EXTRA_FORCE_STOP, false) ?: false
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true
        when (intent?.action) {
            ACTION_RING -> ring(id, triggerDelayMs, scheduledAtMillis, startedAsForeground)
            ACTION_SNOOZE -> {
                ensureForegroundIfPromised(startedAsForeground, id)
                snooze(id)
            }
            ACTION_END_WINDOW -> {
                ensureForegroundIfPromised(startedAsForeground, id)
                endWindow(id)
            }
            ACTION_DISMISS -> {
                ensureForegroundIfPromised(startedAsForeground, id)
                dismiss(id, forceStop)
            }
            ACTION_STOP_ONLY -> {
                ensureForegroundIfPromised(startedAsForeground, id)
                stopOnly(id)
            }
            else -> {
                ensureForegroundIfPromised(startedAsForeground, id)
                stopRinging(finalizeAlarm = true)
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureForegroundIfPromised(startedAsForeground: Boolean, id: Long) {
        if (!startedAsForeground) return
        val existing = currentNotification
        if (existing != null && isForegroundActive) {
            startInForeground(existing, currentIsSilent)
        } else {
            startInForeground(
                buildNotification(Alarm(id = id), RingBehavior(canSnooze = false, isFinalWindowSafeguard = false)),
                isSilent = true,
            )
        }
    }

    private fun handleAutoStop() {
        val current = _ringing.value
        if (current != null && current.alarmId != TEST_ALARM_ID && current.alarmId > 0L) {
            val app = App.of(this)
            val alarm = app.store.get(current.alarmId)
            // 非时段中间刻度（即普通闹钟、单次闹钟、快捷小睡或时段末次兜底）超时无人操作时补发未接通知
            if (alarm != null && !current.behavior.hasRemainingWindowOccurrences) {
                MissedAlarmNotifier.notify(
                    context = this,
                    alarm = alarm,
                    missedAt = current.firedAt,
                    zone = NextTriggerCalculator.zoneOf(alarm, app.settings.alarmZone()),
                    reason = MissedAlarmNotifier.MissedReason.TIMEOUT,
                )
            }
        }
        stopRinging(finalizeAlarm = true)
    }

    private fun ring(id: Long, triggerDelayMs: Long, scheduledAtMillis: Long, startedAsForeground: Boolean) {
        val isTest = id == TEST_ALARM_ID
        val app = App.of(this)
        val alarm = if (isTest) testAlarm(getString(R.string.lock_test_screen_title)) else app.store.get(id)
        if (alarm == null || (!isTest && !alarm.enabled)) {
            activeTracker.onRingRejected(id)
            releaseHandoffWakeLock()
            if (_ringing.value != null && _ringing.value?.alarmId != id) {
                // 即使忽略过期请求，若本次由 startForegroundService 发起也必须兑现 startForeground 避免系统报超时闪退
                ensureForegroundIfPromised(startedAsForeground, id)
                DiagLog.log("Alarm#$id ignored stale/disabled ring request while Alarm#${_ringing.value?.alarmId} is ringing")
                return
            }
            startInForeground(
                buildNotification(Alarm(id = id), RingBehavior(canSnooze = false, isFinalWindowSafeguard = false)),
                isSilent = true,
            )
            return stopRinging(finalizeAlarm = false)
        }
        val now = Instant.now()
        val appZone = app.settings.alarmZone()
        val referenceAt = scheduledAtMillis.takeIf { it > 0L }?.let(Instant::ofEpochMilli) ?: now
        val behavior = NextTriggerCalculator.evaluateRingBehavior(alarm, isTest, referenceAt, appZone)
        val isSilent = alarm.ringtoneUri == Alarm.SILENT_URI
        startInForeground(buildNotification(alarm, behavior), isSilent = isSilent)
        DiagLog.log(
            "Alarm#$id RingService foreground started, delay=${triggerDelayMs}ms, fullScreen=${canFullScreen()}, " +
                "importance=${ringChannelImportance(this)}, silent=$isSilent, canSnooze=${behavior.canSnooze}, " +
                "remaining=${behavior.hasRemainingWindowOccurrences}, finalSafeguard=${behavior.isFinalWindowSafeguard}",
        )
        val previousRinging = _ringing.value
        val displacedAlarmId = activeTracker.onRingEntered(alarm.id)
        _ringing.value = Ringing(alarm.id, referenceAt, triggerDelayMs, behavior)
        if (displacedAlarmId != null && displacedAlarmId != TEST_ALARM_ID && displacedAlarmId > 0L) {
            app.store.get(displacedAlarmId)?.let { displacedAlarm ->
                val displacedFiredAt = previousRinging?.takeIf { it.alarmId == displacedAlarmId }?.firedAt ?: now
                MissedAlarmNotifier.notify(
                    context = this,
                    alarm = displacedAlarm,
                    missedAt = displacedFiredAt,
                    zone = NextTriggerCalculator.zoneOf(displacedAlarm, appZone),
                    reason = MissedAlarmNotifier.MissedReason.REPLACED,
                )
            }
            // 若旧单次/小睡闹钟在响铃期被新闹钟顶替，补做状态结算防止残留
            app.coordinator.dismiss(displacedAlarmId, now)
        }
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
            alarm.mode == AlarmMode.REPEAT_IN_WINDOW && !behavior.isFinalWindowSafeguard ->
                (alarm.intervalMinutes * 60_000L - 10_000).coerceIn(20_000, 60_000)
            else -> MAX_RING_MS
        }
        val settings = app.settings
        startSound(alarm, duration, settings.crescendoSeconds.value)
        if (settings.globalVibrate.value && alarm.vibrate) startVibration() else stopVibration()

        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, duration)
    }

    private fun dismiss(id: Long, forceStop: Boolean) {
        val current = _ringing.value
        if (current != null && current.alarmId == id && current.behavior.isFinalWindowSafeguard && !forceStop) {
            DiagLog.log("Alarm#$id ignored non-slide dismiss during final window safeguard")
            return
        }
        stopRinging(finalizeAlarm = false) {
            if (id != TEST_ALARM_ID && id > 0L) {
                App.of(this).coordinator.dismiss(id, Instant.now())
            }
        }
    }

    private fun snooze(id: Long) {
        if (id == TEST_ALARM_ID) {
            stopRinging(finalizeAlarm = false)
            return
        }
        val current = _ringing.value
        if (current != null && current.alarmId == id && !current.behavior.canSnooze) {
            DiagLog.log("Alarm#$id ignored snooze because window end reached")
            return
        }
        val scheduled = App.of(this).coordinator.snooze(id, Instant.now())
        if (scheduled) {
            stopRinging(finalizeAlarm = false)
        } else if (current?.behavior?.isFinalWindowSafeguard != true) {
            stopRinging(finalizeAlarm = true)
        }
    }

    private fun endWindow(id: Long) {
        if (id == TEST_ALARM_ID) {
            stopRinging(finalizeAlarm = false)
            return
        }
        val current = _ringing.value
        if (current != null && current.alarmId == id && current.behavior.isFinalWindowSafeguard) {
            DiagLog.log("Alarm#$id ignored one-tap endWindow during final window safeguard")
            return
        }
        val firedAt = current?.takeIf { it.alarmId == id }?.firedAt ?: Instant.now()
        stopRinging(finalizeAlarm = false) {
            App.of(this).coordinator.endWindow(id, firedAt)
        }
    }

    private fun stopOnly(id: Long) {
        val currentId = _ringing.value?.alarmId
        if (id == STOP_ANY_ALARM_ID || currentId == null || currentId == id) {
            stopRinging(finalizeAlarm = false)
        } else {
            DiagLog.log("Alarm#$id ignored stopOnly because Alarm#$currentId is currently ringing")
        }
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
        if (alarm.ringtoneUri == Alarm.SILENT_URI) {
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
                DiagLog.log("Alarm#${alarm.id} playing ringtone $uri (crescendo=${crescendoMs}ms)")
                player = mp
                crescendoTask = pendingCrescendo
                return
            }
            pendingCrescendo?.let(handler::removeCallbacks)
            DiagLog.log("Alarm#${alarm.id} ringtone failed: $uri")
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
        // 先建立监视状态再拉起 Activity，防止 onStart/onNewIntent 回调早于初始化
        synchronized(watchLock) {
            popupWatch = PopupWatchState(
                alarmId = id,
                isTest = id == TEST_ALARM_ID,
                startedLockedOrOff = startedLockedOrOff,
                triggerDelayMs = triggerDelayMs,
            )
        }
        // 始终通过 startActivity 拉起或唤醒 singleInstance 的 RingActivity：
        // 后台态时拉回前台触发 onNewIntent -> onStart，前台态时触发 onNewIntent 更新当前闹钟，
        // 杜绝因静态标志跳过拉起导致的并发闹钟无法唤起及 10 秒锁屏实测假阳性
        runCatching {
            startActivity(RingActivity.launchIntent(this, id))
        }.onFailure { DiagLog.error("Alarm#$id direct startActivity(RingActivity) failed", it) }
        popupCheck?.let(handler::removeCallbacks)
        popupCheck = Runnable {
            if (_ringing.value?.alarmId != id) return@Runnable
            val decision = synchronized(watchLock) {
                val current = popupWatch ?: return@Runnable
                val result = RingPopupPolicy.onCheckTimeout(current, RingActivity.isForegroundFor(current.alarmId))
                popupWatch = result.nextState
                result
            }
            decision.lockScreenPopupFailed?.let { failed ->
                setLockScreenPopupFailed(this, failed)
                if (failed) DiagLog.log("Alarm#$id RingActivity did not popup on lock screen")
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
                    Intent.ACTION_SCREEN_ON -> {
                        screenOffSnoozeGuard.onScreenOn(now)
                        RingActivity.onScreenOn()
                    }
                    Intent.ACTION_SCREEN_OFF -> {
                        val current = _ringing.value ?: return
                        // 仅在全屏响铃页前台展示期间响应电源键熄屏，避免横幅模式或退后台后系统自动超时息屏误掐断响铃
                        if (
                            screenOffSnoozeGuard.shouldTriggerOnScreenOff(now) &&
                            RingActivity.consumeForegroundForScreenOff(current.alarmId, now)
                        ) {
                            val isTest = current.alarmId == TEST_ALARM_ID
                            val alarm = if (isTest) null else App.of(this@RingService).store.get(current.alarmId)
                            val action = RingActivity.resolveHardwareKeyAction(alarm, isTest, current.behavior)
                            DiagLog.log("Alarm#${current.alarmId} power key screen-off -> ${action ?: "blocked"}")
                            when (action) {
                                ACTION_DISMISS -> dismiss(current.alarmId, forceStop = true)
                                ACTION_SNOOZE -> snooze(current.alarmId)
                            }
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

    private fun stopRinging(
        finalizeAlarm: Boolean,
        afterClear: (() -> Unit)? = null,
    ) {
        unregisterScreenOffReceiver()
        handler.removeCallbacks(autoStop)
        popupCheck?.let(handler::removeCallbacks)
        popupCheck = null
        // 若在 4 秒检测到期前用户已通过通知栏手动关闭响铃且全屏页始终未弹出，立即结算为锁屏弹窗失败
        val finalDecision = synchronized(watchLock) {
            val current = popupWatch
            popupWatch = null
            if (current != null && !current.detected && !current.timedOut) {
                RingPopupPolicy.onCheckTimeout(current, RingActivity.isForegroundFor(current.alarmId))
            } else {
                null
            }
        }
        RingActivity.clearPendingScreenOff()
        finalDecision?.lockScreenPopupFailed?.let { failed ->
            setLockScreenPopupFailed(this, failed)
            if (failed) DiagLog.log("Alarm#${finalDecision.nextState.alarmId} dismissed before timeout without lock-screen popup")
        }
        finalDecision?.testResult?.let { _testRingResult.value = it }
        releasePlayer()
        abandonAudioFocus()
        stopVibration()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        releaseHandoffWakeLock()
        val stoppedAlarmId = _ringing.value?.alarmId
        activeTracker.onRingStopped(stoppedAlarmId)
        _ringing.value = null
        afterClear?.invoke()
        if (finalizeAlarm && stoppedAlarmId != null && stoppedAlarmId != TEST_ALARM_ID && stoppedAlarmId > 0L) {
            App.of(this).coordinator.dismiss(stoppedAlarmId, Instant.now())
        }
        isForegroundActive = false
        currentNotification = null
        currentIsSilent = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (lastStartId != -1) {
            stopSelfResult(lastStartId)
        } else {
            stopSelf()
        }
    }

    override fun onDestroy() {
        unregisterScreenOffReceiver()
        isForegroundActive = false
        currentNotification = null
        if (_ringing.value != null) stopRinging(finalizeAlarm = true)
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification, isSilent: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isSilent) {
            val startedExempted = runCatching {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
                )
                true
            }.getOrElse {
                DiagLog.error("Fallback to mediaPlayback FGS type for silent alarm", it)
                false
            }
            if (!startedExempted) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundActive = true
        currentNotification = notification
        currentIsSilent = isSilent
    }

    private fun buildNotification(alarm: Alarm, behavior: RingBehavior): Notification {
        val isTest = alarm.id == TEST_ALARM_ID
        val open = PendingIntent.getActivity(
            this,
            alarm.id.toInt(),
            RingActivity.launchIntent(this, alarm.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val defaultAlarmLabel = getString(R.string.alarm_default_label)
        val contentText = when {
            isTest -> getString(R.string.ring_test_notification_text)
            behavior.isFinalWindowSafeguard -> getString(R.string.ring_final_safeguard_notif_text)
            else -> describeWindow(alarm)
        }
        val builder = NotificationCompat.Builder(this, App.CHANNEL_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(
                if (isTest) getString(R.string.lock_test_screen_title) else alarm.label.ifBlank { defaultAlarmLabel },
            )
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
        if (!behavior.isFinalWindowSafeguard) {
            if (!isTest && behavior.canSnooze) {
                builder.addAction(
                    0,
                    getString(R.string.ring_snooze_button_format, alarm.snoozeMinutes),
                    actionIntent(ACTION_SNOOZE, alarm.id),
                )
            }
            builder.addAction(0, getString(R.string.ring_action_dismiss), actionIntent(ACTION_DISMISS, alarm.id))
            if (!isTest && alarm.mode == AlarmMode.REPEAT_IN_WINDOW && behavior.hasRemainingWindowOccurrences) {
                builder.addAction(0, getString(R.string.alarm_action_end_window), actionIntent(ACTION_END_WINDOW, alarm.id))
            }
        }
        return builder.build()
    }

    private fun actionIntent(action: String, id: Long): PendingIntent =
        PendingIntent.getService(
            this,
            action.hashCode() + id.toInt(),
            Intent(this, RingService::class.java).setAction(action).putExtra(EXTRA_ALARM_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    data class Ringing(
        val alarmId: Long,
        val firedAt: Instant,
        val triggerDelayMs: Long = 0L,
        val behavior: RingBehavior = RingBehavior(canSnooze = true, isFinalWindowSafeguard = false),
    )

    companion object {
        const val TEST_ALARM_ID = -100L
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_TRIGGER_DELAY_MS = "trigger_delay_ms"
        const val EXTRA_SCHEDULED_AT = "scheduled_at"
        const val EXTRA_FORCE_STOP = "force_stop"
        private const val EXTRA_STARTED_AS_FOREGROUND = "started_as_foreground"
        const val ACTION_RING = "cn.xmeverylucky.pane.RING"
        const val ACTION_SNOOZE = "cn.xmeverylucky.pane.SNOOZE"
        const val ACTION_DISMISS = "cn.xmeverylucky.pane.DISMISS"
        const val ACTION_END_WINDOW = "cn.xmeverylucky.pane.END_WINDOW"
        const val ACTION_STOP_ONLY = "cn.xmeverylucky.pane.STOP_ONLY"
        private const val STOP_ANY_ALARM_ID = Long.MIN_VALUE
        private const val NOTIFICATION_ID = 1
        private const val MAX_RING_MS = 5 * 60_000L
        private const val TEST_RING_MAX_MS = 30_000L
        private const val HANDOFF_WAKELOCK_MS = 10_000L
        private const val POPUP_CHECK_MS = 4_000L
        private const val PREFS = "ring"
        private const val KEY_POPUP_FAILED = "lock_screen_popup_failed"

        private val _ringing = MutableStateFlow<Ringing?>(null)
        val ringing: StateFlow<Ringing?> = _ringing.asStateFlow()

        private val activeTracker = ActiveRingTracker()

        private val _testRingResult = MutableStateFlow<TestRingResult?>(null)
        val testRingResult: StateFlow<TestRingResult?> = _testRingResult.asStateFlow()

        private val watchLock = Any()
        @Volatile
        private var popupWatch: PopupWatchState? = null

        private val handoffLock = Any()
        private var handoffWakeLock: PowerManager.WakeLock? = null

        fun testAlarm(label: String = ""): Alarm = Alarm(
            id = TEST_ALARM_ID,
            label = label,
            mode = AlarmMode.FIXED,
            windowStart = LocalTime.now(),
            vibrate = true,
            snoozeMinutes = 1,
        )

        fun clearTestRingResult() {
            _testRingResult.value = null
        }

        fun isActiveFor(alarmId: Long): Boolean = activeTracker.isActive(alarmId)

        fun stopIfRinging(context: Context, alarmId: Long) {
            if (activeTracker.isActive(alarmId) || ringing.value?.alarmId == alarmId) {
                activeTracker.clearForStop(alarmId)
                send(context, ACTION_STOP_ONLY, alarmId, forceStop = true)
            }
        }

        fun stopActiveRinging(context: Context) {
            if (activeTracker.hasAnyActive() || ringing.value != null) {
                activeTracker.clearAllForStop()
                send(context, ACTION_STOP_ONLY, STOP_ANY_ALARM_ID, forceStop = true)
            }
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

        fun markStarting(alarmId: Long) {
            activeTracker.markStarting(alarmId)
        }

        fun cancelStarting(alarmId: Long) {
            activeTracker.cancelStarting(alarmId)
        }

        fun start(
            context: Context,
            alarmId: Long,
            triggerDelayMs: Long = 0L,
            scheduledAtMillis: Long = -1L,
            alreadyMarkedStarting: Boolean = false,
        ) {
            if (!alreadyMarkedStarting) {
                // 在投递前台服务前同步登记启动交接态，防止紧随其后的 sync() 提前将单次闹钟置为关闭
                activeTracker.markStarting(alarmId)
            }
            try {
                context.startForegroundService(
                    Intent(context, RingService::class.java)
                        .setAction(ACTION_RING)
                        .putExtra(EXTRA_ALARM_ID, alarmId)
                        .putExtra(EXTRA_TRIGGER_DELAY_MS, triggerDelayMs)
                        .putExtra(EXTRA_SCHEDULED_AT, scheduledAtMillis)
                        .putExtra(EXTRA_STARTED_AS_FOREGROUND, true),
                )
            } catch (e: RuntimeException) {
                if (!alreadyMarkedStarting) {
                    activeTracker.cancelStarting(alarmId)
                }
                throw e
            }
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

        fun send(context: Context, action: String, alarmId: Long, forceStop: Boolean = false) {
            val appContext = context.applicationContext
            val dispatched = runCatching {
                appContext.startService(
                    Intent(appContext, RingService::class.java)
                        .setAction(action)
                        .putExtra(EXTRA_ALARM_ID, alarmId)
                        .putExtra(EXTRA_FORCE_STOP, forceStop),
                )
                true
            }.getOrElse { err ->
                // Android 8+/12+ 下若服务恰在毫秒级前自动停服，后台 startService 会抛 IllegalStateException
                DiagLog.error("RingService.send($action, Alarm#$alarmId) failed, applying fallback", err)
                false
            }
            if (!dispatched) {
                val current = _ringing.value
                when (action) {
                    ACTION_STOP_ONLY -> {
                        if (alarmId == STOP_ANY_ALARM_ID) {
                            activeTracker.clearAllForStop()
                            _ringing.value = null
                        } else {
                            activeTracker.clearForStop(alarmId)
                            if (current?.alarmId == alarmId) _ringing.value = null
                        }
                    }
                    ACTION_DISMISS -> {
                        activeTracker.clearForStop(alarmId)
                        if (current?.alarmId == alarmId) _ringing.value = null
                        if (alarmId != TEST_ALARM_ID && alarmId > 0L) {
                            App.of(appContext).coordinator.dismiss(alarmId, Instant.now())
                        }
                    }
                    ACTION_SNOOZE -> {
                        activeTracker.clearForStop(alarmId)
                        if (current?.alarmId == alarmId) _ringing.value = null
                        if (alarmId != TEST_ALARM_ID && alarmId > 0L) {
                            App.of(appContext).coordinator.snooze(alarmId, Instant.now())
                        }
                    }
                    ACTION_END_WINDOW -> {
                        val firedAt = current?.takeIf { it.alarmId == alarmId }?.firedAt ?: Instant.now()
                        activeTracker.clearForStop(alarmId)
                        if (current?.alarmId == alarmId) _ringing.value = null
                        if (alarmId != TEST_ALARM_ID && alarmId > 0L) {
                            App.of(appContext).coordinator.endWindow(alarmId, firedAt)
                        }
                    }
                }
            }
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
