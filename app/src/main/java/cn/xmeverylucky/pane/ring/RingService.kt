package cn.xmeverylucky.pane.ring

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import cn.xmeverylucky.pane.App
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.core.di.paneEntryPoint
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.diag.DiagLog
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.RingBehavior
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import cn.xmeverylucky.pane.scheduler.MissedAlarmNotifier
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
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject

@AndroidEntryPoint
class RingService : Service() {

    @Inject lateinit var store: AlarmStore
    @Inject lateinit var settings: AppSettings
    @Inject lateinit var coordinator: AlarmCoordinator

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audioPlayer: AlarmAudioPlayer

    private var wakeLock: PowerManager.WakeLock? = null
    private var lastStartId: Int = -1
    private var isForegroundActive: Boolean = false
    private var currentNotification: Notification? = null
    private var currentIsSilent: Boolean = false
    private var autoStopJob: Job? = null
    private var popupCheckJob: Job? = null
    private var screenOffReceiver: BroadcastReceiver? = null
    private val screenOffSnoozeGuard = ScreenOffSnoozeGuard()

    override fun onCreate() {
        super.onCreate()
        audioPlayer = AlarmAudioPlayer(this, serviceScope)
    }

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
            val fallback = RingNotificationFactory.build(
                context = this,
                alarm = Alarm(id = id),
                behavior = RingBehavior(canSnooze = false, isFinalWindowSafeguard = false),
            )
            startInForeground(fallback, isSilent = true)
        }
    }

    private fun handleAutoStop() {
        val current = _ringing.value
        if (current != null && current.alarmId != TEST_ALARM_ID && current.alarmId > 0L) {
            val alarm = store.get(current.alarmId)
            if (alarm != null && !current.behavior.hasRemainingWindowOccurrences) {
                MissedAlarmNotifier.notify(
                    context = this,
                    alarm = alarm,
                    missedAt = current.firedAt,
                    zone = NextTriggerCalculator.zoneOf(alarm, settings.alarmZone()),
                    reason = MissedAlarmNotifier.MissedReason.TIMEOUT,
                )
            }
        }
        stopRinging(finalizeAlarm = true)
    }

    private fun ring(id: Long, triggerDelayMs: Long, scheduledAtMillis: Long, startedAsForeground: Boolean) {
        val isTest = id == TEST_ALARM_ID
        val alarm = if (isTest) testAlarm(getString(R.string.lock_test_screen_title)) else store.get(id)
        if (alarm == null || (!isTest && !alarm.enabled)) {
            activeTracker.onRingRejected(id)
            releaseHandoffWakeLock()
            if (_ringing.value != null && _ringing.value?.alarmId != id) {
                ensureForegroundIfPromised(startedAsForeground, id)
                DiagLog.log("Alarm#$id ignored stale/disabled ring request while Alarm#${_ringing.value?.alarmId} is ringing")
                return
            }
            val fallback = RingNotificationFactory.build(
                context = this,
                alarm = Alarm(id = id),
                behavior = RingBehavior(canSnooze = false, isFinalWindowSafeguard = false),
            )
            startInForeground(fallback, isSilent = true)
            return stopRinging(finalizeAlarm = false)
        }

        val now = Instant.now()
        val appZone = settings.alarmZone()
        val referenceAt = scheduledAtMillis.takeIf { it > 0L }?.let(Instant::ofEpochMilli) ?: now
        val behavior = NextTriggerCalculator.evaluateRingBehavior(alarm, isTest, referenceAt, appZone)
        val isSilent = alarm.ringtoneUri == Alarm.SILENT_URI
        startInForeground(RingNotificationFactory.build(this, alarm, behavior), isSilent = isSilent)
        DiagLog.log(
            "Alarm#$id RingService foreground started, delay=${triggerDelayMs}ms, fullScreen=${canFullScreen()}, " +
                "importance=${ringChannelImportance(this)}, silent=$isSilent, canSnooze=${behavior.canSnooze}, " +
                "remaining=${behavior.hasRemainingWindowOccurrences}, finalSafeguard=${behavior.isFinalWindowSafeguard}",
        )

        val previousRinging = _ringing.value
        val displacedAlarmId = activeTracker.onRingEntered(alarm.id)
        _ringing.value = Ringing(alarm.id, referenceAt, triggerDelayMs, behavior)
        if (displacedAlarmId != null && displacedAlarmId != TEST_ALARM_ID && displacedAlarmId > 0L) {
            store.get(displacedAlarmId)?.let { displacedAlarm ->
                val displacedFiredAt = previousRinging?.takeIf { it.alarmId == displacedAlarmId }?.firedAt ?: now
                MissedAlarmNotifier.notify(
                    context = this,
                    alarm = displacedAlarm,
                    missedAt = displacedFiredAt,
                    zone = NextTriggerCalculator.zoneOf(displacedAlarm, appZone),
                    reason = MissedAlarmNotifier.MissedReason.REPLACED,
                )
            }
            coordinator.dismiss(displacedAlarmId, now)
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
        startSound(alarm, duration, settings.crescendoSeconds.value)
        if (settings.globalVibrate.value && alarm.vibrate) {
            audioPlayer.startVibration(longArrayOf(0, 800, 600), repeat = 0)
        } else {
            audioPlayer.stopVibration()
        }

        autoStopJob?.cancel()
        autoStopJob = serviceScope.launch {
            delay(duration)
            handleAutoStop()
        }
    }

    private fun dismiss(id: Long, forceStop: Boolean) {
        val current = _ringing.value
        if (current != null && current.alarmId == id && current.behavior.isFinalWindowSafeguard && !forceStop) {
            DiagLog.log("Alarm#$id ignored non-slide dismiss during final window safeguard")
            return
        }
        stopRinging(finalizeAlarm = false) {
            if (id != TEST_ALARM_ID && id > 0L) {
                coordinator.dismiss(id, Instant.now())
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
        val scheduled = coordinator.snooze(id, Instant.now())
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
            coordinator.endWindow(id, firedAt)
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

    private fun startSound(alarm: Alarm, ringDurationMs: Long, crescendoSeconds: Int) {
        if (alarm.ringtoneUri == Alarm.SILENT_URI) {
            audioPlayer.releaseAudio()
            return
        }
        val candidates = listOfNotNull(
            alarm.ringtoneUri?.let(Uri::parse),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        val crescendoMs = AlarmFeedback.effectiveCrescendoMs(crescendoSeconds, ringDurationMs)
        audioPlayer.playLooping(
            candidateUris = candidates,
            crescendoMs = crescendoMs,
            logTag = "Alarm#${alarm.id}",
        )
    }

    private fun showRingScreen(id: Long, triggerDelayMs: Long) {
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val screenOff = !getSystemService(PowerManager::class.java).isInteractive
        synchronized(watchLock) {
            popupWatch = PopupWatchState(
                alarmId = id,
                isTest = id == TEST_ALARM_ID,
                startedLockedOrOff = locked || screenOff,
                triggerDelayMs = triggerDelayMs,
            )
        }
        try {
            startActivity(RingActivity.launchIntent(this, id))
        } catch (e: ActivityNotFoundException) {
            DiagLog.error("Alarm#$id direct startActivity(RingActivity) failed", e)
        } catch (e: SecurityException) {
            DiagLog.error("Alarm#$id direct startActivity(RingActivity) failed", e)
        }

        popupCheckJob?.cancel()
        popupCheckJob = serviceScope.launch {
            delay(POPUP_CHECK_MS)
            if (_ringing.value?.alarmId != id) return@launch
            val decision = synchronized(watchLock) {
                val current = popupWatch ?: return@launch
                val result = RingPopupPolicy.onCheckTimeout(current, RingActivity.isWindowFocusedFor(this@RingService, current.alarmId))
                popupWatch = result.nextState
                result
            }
            decision.lockScreenPopupFailed?.let { failed ->
                setLockScreenPopupFailed(this@RingService, failed)
                if (failed) DiagLog.log("Alarm#$id RingActivity did not popup on lock screen")
            }
            decision.testResult?.let { _testRingResult.value = it }
        }
    }

    private fun canFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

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
                        if (
                            screenOffSnoozeGuard.shouldTriggerOnScreenOff(now) &&
                            RingActivity.consumeForegroundForScreenOff(current.alarmId, now)
                        ) {
                            val isTest = current.alarmId == TEST_ALARM_ID
                            val alarm = if (isTest) null else store.get(current.alarmId)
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
        val receiver = screenOffReceiver
        screenOffReceiver = null
        if (receiver != null) {
            try {
                unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {
            }
        }
        screenOffSnoozeGuard.reset()
    }

    private fun stopRinging(
        finalizeAlarm: Boolean,
        afterClear: (() -> Unit)? = null,
    ) {
        unregisterScreenOffReceiver()
        autoStopJob?.cancel()
        autoStopJob = null
        popupCheckJob?.cancel()
        popupCheckJob = null

        val finalDecision = synchronized(watchLock) {
            val current = popupWatch
            popupWatch = null
            if (current != null && !current.detected && !current.timedOut) {
                RingPopupPolicy.onCheckTimeout(current, RingActivity.isWindowFocusedFor(this, current.alarmId))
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

        if (::audioPlayer.isInitialized) {
            audioPlayer.releaseAll()
        }
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        releaseHandoffWakeLock()

        val stoppedAlarmId = _ringing.value?.alarmId
        activeTracker.onRingStopped(stoppedAlarmId)
        _ringing.value = null
        afterClear?.invoke()
        if (finalizeAlarm && stoppedAlarmId != null && stoppedAlarmId != TEST_ALARM_ID && stoppedAlarmId > 0L) {
            coordinator.dismiss(stoppedAlarmId, Instant.now())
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
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForeground(notification: Notification, isSilent: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isSilent) {
            val startedExempted = try {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
                )
                true
            } catch (e: RuntimeException) {
                DiagLog.error("Fallback to mediaPlayback FGS type for silent alarm", e)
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
            val dispatched = try {
                appContext.startService(
                    Intent(appContext, RingService::class.java)
                        .setAction(action)
                        .putExtra(EXTRA_ALARM_ID, alarmId)
                        .putExtra(EXTRA_FORCE_STOP, forceStop),
                )
                true
            } catch (err: IllegalStateException) {
                DiagLog.error("RingService.send($action, Alarm#$alarmId) failed, applying fallback", err)
                false
            } catch (err: SecurityException) {
                DiagLog.error("RingService.send($action, Alarm#$alarmId) failed, applying fallback", err)
                false
            }
            if (!dispatched) {
                val current = _ringing.value
                val coordinator = appContext.paneEntryPoint().alarmCoordinator()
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
                            coordinator.dismiss(alarmId, Instant.now())
                        }
                    }
                    ACTION_SNOOZE -> {
                        activeTracker.clearForStop(alarmId)
                        if (current?.alarmId == alarmId) _ringing.value = null
                        if (alarmId != TEST_ALARM_ID && alarmId > 0L) {
                            coordinator.snooze(alarmId, Instant.now())
                        }
                    }
                    ACTION_END_WINDOW -> {
                        val firedAt = current?.takeIf { it.alarmId == alarmId }?.firedAt ?: Instant.now()
                        activeTracker.clearForStop(alarmId)
                        if (current?.alarmId == alarmId) _ringing.value = null
                        if (alarmId != TEST_ALARM_ID && alarmId > 0L) {
                            coordinator.endWindow(alarmId, firedAt)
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
