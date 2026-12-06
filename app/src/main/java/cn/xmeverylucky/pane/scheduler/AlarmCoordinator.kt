package cn.xmeverylucky.pane.scheduler

import android.content.Context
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * 核心闹钟业务协调器：收口闹钟增删改、贪睡/结束本轮、孤儿铃声清理与隐私协议状态切换。
 */
class AlarmCoordinator(
    private val appContext: Context,
    private val store: AlarmStore,
    private val settings: AppSettings,
    private val scheduler: AlarmScheduler,
    private val storeUpdateManager: StoreUpdateManager,
) {

    fun saveAlarm(draft: Alarm): Alarm {
        val saved = store.upsert(prepareForSave(draft))
        scheduler.sync(saved)
        if (!saved.enabled) {
            RingService.stopIfRinging(appContext, saved.id)
        }
        pruneUnusedRingtones()
        return saved
    }

    fun toggleAlarm(alarm: Alarm, enabled: Boolean): Alarm {
        if (!enabled) {
            RingService.stopIfRinging(appContext, alarm.id)
        }
        val saved = store.upsert(prepareForSave(alarm.copy(enabled = enabled)))
        scheduler.sync(saved)
        return saved
    }

    fun deleteAlarm(alarm: Alarm, pruneImmediately: Boolean = false) {
        RingService.stopIfRinging(appContext, alarm.id)
        scheduler.cancel(alarm.id)
        store.delete(alarm.id)
        if (pruneImmediately) {
            pruneUnusedRingtones()
        }
    }

    fun restoreAlarm(alarm: Alarm): Alarm {
        val saved = store.upsert(prepareForSave(alarm))
        scheduler.sync(saved)
        return saved
    }

    fun pruneUnusedRingtones() {
        RingtoneFiles.prune(appContext, store.alarms.value.map { it.ringtoneUri })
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
        // 清理既有快捷小睡，保持单次小睡语义清晰
        store.alarms.value
            .filter { it.autoDeleteAfterDismiss }
            .forEach { existing ->
                RingService.stopIfRinging(appContext, existing.id)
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
        scheduler.cancelLockScreenTest()
        RingService.clearTestRingResult()
        storeUpdateManager.onPrivacyRevoked()
        scheduler.cancelAll("privacy_revoked")
        GentleReminderNotifier.cancel(appContext, RingService.TEST_ALARM_ID)
        settings.revokePrivacy()
    }

    private fun prepareForSave(alarm: Alarm): Alarm =
        NextTriggerCalculator.resolveForSave(alarm, Instant.now(), settings.alarmZone())
}
