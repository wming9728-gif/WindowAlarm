package cn.xmeverylucky.pane.scheduler

import android.content.Context
import android.net.Uri
import cn.xmeverylucky.pane.R
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.RingtoneFiles
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.domain.ReminderStyle
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.ring.GentleReminderNotifier
import cn.xmeverylucky.pane.ring.RingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.ConcurrentHashMap

/**
 * 核心闹钟业务协调器：收口闹钟增删改、贪睡/结束本轮、孤儿铃声清理与隐私协议状态切换。
 */
class AlarmCoordinator(
    private val appContext: Context,
    private val store: AlarmStore,
    private val settings: AppSettings,
    private val scheduler: AlarmScheduler,
    private val storeUpdateManager: StoreUpdateManager,
    private val isAlarmRinging: (Long) -> Boolean = RingService::isActiveFor,
    private val stopAlarmRinging: (Long) -> Unit = { RingService.stopIfRinging(appContext, it) },
    private val onCancelTimerForPrivacyRevoke: () -> Unit = {},
) {

    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val protectedDraftRingtones = ConcurrentHashMap.newKeySet<String>()
    private val pendingUndoRingtones = ConcurrentHashMap<Long, String>()
    private val pendingUndoJobs = ConcurrentHashMap<Long, Job>()

    fun saveAlarm(draft: Alarm): Alarm {
        val wasRinging = draft.id > 0L && isAlarmRinging(draft.id)
        val saved = store.upsert(prepareForSave(draft))
        if (wasRinging || !saved.enabled) {
            stopAlarmRinging(saved.id)
        }
        scheduler.sync(saved)
        pruneUnusedRingtones()
        return saved
    }

    fun toggleAlarm(alarm: Alarm, enabled: Boolean): Alarm {
        return when (resolveToggleDecision(alarm, requestedEnabled = enabled, isActivelyRinging = isAlarmRinging(alarm.id))) {
            ToggleDecision.STOP_AND_DELETE -> {
                stopAlarmRinging(alarm.id)
                scheduler.cancel(alarm.id)
                store.delete(alarm.id)
                alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null)
            }
            ToggleDecision.STOP_AND_DISABLE -> {
                stopAlarmRinging(alarm.id)
                val saved = store.upsert(alarm.copy(enabled = false, snoozeAt = null, dismissedUntil = null))
                scheduler.sync(saved)
                saved
            }
            ToggleDecision.STOP_AND_ENABLE -> {
                stopAlarmRinging(alarm.id)
                val saved = store.upsert(prepareForSave(alarm.copy(enabled = true)))
                scheduler.sync(saved)
                saved
            }
            ToggleDecision.NORMAL_TOGGLE -> {
                if (!enabled) {
                    stopAlarmRinging(alarm.id)
                }
                val saved = store.upsert(prepareForSave(alarm.copy(enabled = enabled)))
                scheduler.sync(saved)
                saved
            }
        }
    }

    fun deleteAlarm(alarm: Alarm, pruneImmediately: Boolean = false) {
        stopAlarmRinging(alarm.id)
        scheduler.cancel(alarm.id)
        store.delete(alarm.id)
        pendingUndoJobs.remove(alarm.id)?.cancel()
        if (pruneImmediately) {
            pendingUndoRingtones.remove(alarm.id)
            pruneUnusedRingtones()
        } else {
            val uri = alarm.ringtoneUri
            if (!uri.isNullOrBlank()) {
                pendingUndoRingtones[alarm.id] = uri
            }
            // 在 Application 作用域定时回收，防止用户删完闹钟 5 秒内切 Tab 或跳转导致撤销条协程取消而漏清理
            pendingUndoJobs[alarm.id] = backgroundScope.launch {
                delay(UNDO_PRUNE_DELAY_MS)
                pendingUndoRingtones.remove(alarm.id)
                pendingUndoJobs.remove(alarm.id)
                pruneUnusedRingtones()
            }
        }
    }

    fun restoreAlarm(alarm: Alarm): Alarm {
        pendingUndoJobs.remove(alarm.id)?.cancel()
        pendingUndoRingtones.remove(alarm.id)
        val saved = store.upsert(prepareForSave(alarm))
        scheduler.sync(saved)
        return saved
    }

    suspend fun importRingtone(source: Uri): Result<Uri> = withContext(Dispatchers.IO) {
        RingtoneFiles.import(appContext, source).onSuccess { uri ->
            protectedDraftRingtones.add(uri.toString())
        }
    }

    fun protectDraftRingtone(uri: String?) {
        if (!uri.isNullOrBlank()) {
            protectedDraftRingtones.add(uri)
        }
    }

    fun releaseDraftRingtones(uris: Collection<String>) {
        if (uris.isNotEmpty()) {
            protectedDraftRingtones.removeAll(uris.toSet())
            pruneUnusedRingtones()
        }
    }

    fun pruneUnusedRingtones() {
        RingtoneFiles.pruneAsync(appContext) {
            buildList {
                store.alarms.value.forEach { add(it.ringtoneUri) }
                addAll(protectedDraftRingtones)
                addAll(pendingUndoRingtones.values)
            }
        }
    }

    fun deleteDisabledOneShots() {
        store.alarms.value
            .filter { !it.isRepeating && !it.enabled }
            .forEach { alarm ->
                scheduler.cancel(alarm.id)
                store.delete(alarm.id)
            }
        pruneUnusedRingtones()
    }

    fun skipDate(alarm: Alarm, date: LocalDate) {
        store.update(alarm.id) {
            it.copy(skipDates = it.skipDates + date, snoozeAt = null)
        }?.let { scheduler.sync(it) }
    }

    fun clearSkips(alarm: Alarm) {
        store.update(alarm.id) {
            it.copy(skipDates = emptySet())
        }?.let { scheduler.sync(it) }
    }

    fun cancelSnooze(alarm: Alarm) {
        store.update(alarm.id) {
            it.copy(snoozeAt = null)
        }?.let { scheduler.sync(it) }
    }

    fun dismiss(alarmId: Long, now: Instant = Instant.now()) {
        val current = store.get(alarmId) ?: return
        if (current.autoDeleteAfterDismiss) {
            scheduler.cancel(alarmId)
            store.delete(alarmId)
            return
        }
        store.update(alarmId) { alarm ->
            if (alarm.snoozeAt != null) alarm.copy(snoozeAt = null) else alarm
        }?.let { scheduler.sync(it, now) }
    }

    /**
     * 一键创建「快捷小睡」一次性精准闹钟（锁屏稳响，响铃关闭后自动删除）。
     * 若已有待响的快捷小睡闹钟，会先自动替换清理，避免列表中堆积多个小睡项。
     */
    fun scheduleQuickNap(minutes: Int, now: Instant = Instant.now()): Alarm {
        val safeMinutes = minutes.coerceAtLeast(1)
        val zone = settings.alarmZone()
        store.alarms.value
            .filter { it.autoDeleteAfterDismiss }
            .forEach { existing ->
                stopAlarmRinging(existing.id)
                scheduler.cancel(existing.id)
                store.delete(existing.id)
            }
        val nowZdt = ZonedDateTime.ofInstant(now, zone)
        // 秒数 >= 30 时向后取整一分钟，使实际倒计时最贴近设定分钟数
        val extraMinute = if (nowZdt.second >= 30) 1L else 0L
        var targetZdt = nowZdt
            .plusMinutes(safeMinutes.toLong() + extraMinute)
            .withSecond(0)
            .withNano(0)
        if (!targetZdt.toInstant().isAfter(now)) {
            targetZdt = targetZdt.plusMinutes(1)
        }
        val draft = Alarm(
            label = appContext.getString(R.string.widget_quick_nap_alarm_label_format, safeMinutes),
            enabled = true,
            mode = AlarmMode.FIXED,
            windowStart = targetZdt.toLocalTime(),
            scheduleMode = ScheduleMode.WEEKDAYS,
            weekdays = 0,
            oneShotDate = targetZdt.toLocalDate(),
            oneShotDateExplicit = true,
            vibrate = true,
            snoozeMinutes = 5,
            reminderStyle = ReminderStyle.FULL_ALARM,
            habitType = HabitType.NONE,
            autoDeleteAfterDismiss = true,
        )
        return saveAlarm(draft)
    }

    fun cancelQuickNap(alarm: Alarm) {
        deleteAlarm(alarm, pruneImmediately = false)
    }

    fun snooze(alarmId: Long, now: Instant = Instant.now()): Boolean {
        val zone = settings.alarmZone()
        val current = store.get(alarmId) ?: return false
        val target = NextTriggerCalculator.computeSnoozeTarget(current, now, zone) ?: return false
        val nextRegular = if (current.mode == AlarmMode.REPEAT_IN_WINDOW) {
            NextTriggerCalculator.next(current.copy(snoozeAt = null), now, zone)
        } else {
            null
        }
        val redundantWithRegular = nextRegular != null && target.toEpochMilli() == nextRegular.toEpochMilli()
        store.update(alarmId) { alarm ->
            alarm.copy(
                enabled = true,
                snoozeAt = if (redundantWithRegular) null else target.toEpochMilli(),
            )
        }?.let { scheduler.sync(it, now) }
        return true
    }

    fun endWindow(alarmId: Long, referenceInstant: Instant = Instant.now()) {
        val zone = settings.alarmZone()
        store.update(alarmId) { alarm ->
            val end = NextTriggerCalculator.currentWindowEnd(alarm, referenceInstant, zone)
            val until = if (end != null && end.isAfter(referenceInstant)) end else referenceInstant
            alarm.copy(dismissedUntil = until.toEpochMilli(), snoozeAt = null)
        }?.let { scheduler.sync(it) }
    }

    /** 创建默认「时段起床」预设闹钟，按渠道自动匹配中国大陆法定工作日或周一至周五。 */
    fun createWakeUpTemplate(): Alarm = Alarm(
        label = appContext.getString(R.string.onboarding_wakeup_default_label),
        mode = AlarmMode.REPEAT_IN_WINDOW,
        windowStart = LocalTime.of(7, 0),
        windowEnd = LocalTime.of(7, 30),
        intervalMinutes = 5,
        scheduleMode = if (RegionConfig.supportsHolidaySchedule) ScheduleMode.CN_WORKDAY else ScheduleMode.WEEKDAYS,
        weekdays = if (RegionConfig.supportsHolidaySchedule) 0 else Alarm.MON_TO_FRI,
        vibrate = true,
        snoozeMinutes = 5,
        reminderStyle = ReminderStyle.FULL_ALARM,
        habitType = HabitType.NONE,
    )

    fun createHabitTemplate(type: HabitType): Alarm = when (type) {
        HabitType.WATER -> Alarm(
            label = appContext.getString(R.string.habit_template_water_label),
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(9, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            weekdays = Alarm.EVERYDAY,
            vibrate = true,
            snoozeMinutes = 15,
            reminderStyle = ReminderStyle.GENTLE,
            habitType = HabitType.WATER,
        )
        HabitType.STAND -> Alarm(
            label = appContext.getString(R.string.habit_template_stand_label),
            mode = AlarmMode.REPEAT_IN_WINDOW,
            windowStart = LocalTime.of(9, 0),
            windowEnd = LocalTime.of(18, 0),
            intervalMinutes = 60,
            weekdays = Alarm.EVERYDAY,
            vibrate = true,
            snoozeMinutes = 15,
            reminderStyle = ReminderStyle.GENTLE,
            habitType = HabitType.STAND,
        )
        HabitType.NONE -> Alarm()
    }

    fun pinnedZones(state: AppSettings.ZoneState): List<PinnedZone> = buildList {
        state.home?.let { add(PinnedZone(it, appContext.getString(R.string.zone_tag_home))) }
        state.recents
            .filterNot { it == state.home }
            .forEach { add(PinnedZone(it, appContext.getString(R.string.zone_tag_recent))) }
        val system = ZoneId.systemDefault().id
        if (none { it.id == system }) {
            add(PinnedZone(system, appContext.getString(R.string.zone_tag_system)))
        }
    }

    fun acceptPrivacy() {
        settings.ensureHomeZoneInitialized()
        settings.acceptPrivacy()
        scheduler.rescheduleAll("privacy_accepted")
    }

    fun revokePrivacy() {
        RingService.stopActiveRinging(appContext)
        onCancelTimerForPrivacyRevoke()
        scheduler.cancelLockScreenTest()
        RingService.clearTestRingResult()
        storeUpdateManager.onPrivacyRevoked()
        scheduler.cancelAll("privacy_revoked")
        GentleReminderNotifier.cancel(appContext, RingService.TEST_ALARM_ID)
        settings.revokePrivacy()
    }

    private fun prepareForSave(alarm: Alarm): Alarm =
        NextTriggerCalculator.resolveForSave(alarm, Instant.now(), settings.alarmZone())

    internal enum class ToggleDecision {
        /** 正在响铃且开启了关闭后自动删除（如快捷小睡）：立即停铃并移除闹钟。 */
        STOP_AND_DELETE,
        /** 正在响铃的闹钟需停铃并保持关闭（含单次闹钟异常处于 OFF 时点击开关的兜底停铃，避免误排次日）。 */
        STOP_AND_DISABLE,
        /** 正在响铃的重复闹钟被触发开启：先停掉当前铃声再同步下一次排程。 */
        STOP_AND_ENABLE,
        /** 未在响铃：按正常开关逻辑保存并同步排程。 */
        NORMAL_TOGGLE,
    }

    companion object {
        private const val UNDO_PRUNE_DELAY_MS = 5_500L

        internal fun resolveToggleDecision(
            alarm: Alarm,
            requestedEnabled: Boolean,
            isActivelyRinging: Boolean,
        ): ToggleDecision {
            if (!requestedEnabled && alarm.autoDeleteAfterDismiss) {
                return ToggleDecision.STOP_AND_DELETE
            }
            if (!isActivelyRinging) return ToggleDecision.NORMAL_TOGGLE
            if (!requestedEnabled || !alarm.isRepeating) {
                return if (alarm.autoDeleteAfterDismiss) {
                    ToggleDecision.STOP_AND_DELETE
                } else {
                    ToggleDecision.STOP_AND_DISABLE
                }
            }
            return ToggleDecision.STOP_AND_ENABLE
        }
    }
}
