package cn.xmeverylucky.pane.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.data.HabitStore
import cn.xmeverylucky.pane.data.HomeLayoutConfig
import cn.xmeverylucky.pane.data.ThemeMode
import cn.xmeverylucky.pane.data.ThemeSeed
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.region.OemPermissionSupport
import cn.xmeverylucky.pane.region.StoreUpdateManager
import cn.xmeverylucky.pane.region.StoreUpdatePrompt
import cn.xmeverylucky.pane.ring.RingService
import cn.xmeverylucky.pane.ring.TestRingResult
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import cn.xmeverylucky.pane.scheduler.AlarmScheduler
import cn.xmeverylucky.pane.timer.TimerController
import cn.xmeverylucky.pane.timer.TimerSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * 顶层应用状态与跨模块业务动作 ViewModel，通过 Hilt 注入全部核心领域服务，
 * 取代 UI 层直接通过 EntryPoint 抓取依赖的做法。
 */
@HiltViewModel
class PaneAppViewModel @Inject constructor(
    private val settings: AppSettings,
    private val alarmStore: AlarmStore,
    private val habitStore: HabitStore,
    private val alarmScheduler: AlarmScheduler,
    private val alarmCoordinator: AlarmCoordinator,
    private val timerController: TimerController,
    private val storeUpdateManager: StoreUpdateManager,
    val oemPermissionSupport: OemPermissionSupport,
) : ViewModel() {

    val privacyAccepted: StateFlow<Boolean> = settings.privacyAccepted
    val revokedAlarmsNotice: StateFlow<Boolean> = settings.revokedAlarmsNotice
    val onboardingCompleted: StateFlow<Boolean> = settings.onboardingCompleted
    val alarms: StateFlow<List<Alarm>> = alarmStore.alarms
    val habitRecords: StateFlow<Map<LocalDate, HabitStore.DailyCounts>> = habitStore.records
    val zoneState: StateFlow<AppSettings.ZoneState> = settings.zone
    val dismissedSystemZoneMismatchId: StateFlow<String?> = settings.dismissedSystemZoneMismatchId
    val globalVibrate: StateFlow<Boolean> = settings.globalVibrate
    val themeMode: StateFlow<ThemeMode> = settings.themeMode
    val themeSeed: StateFlow<ThemeSeed> = settings.themeSeed
    val followSystemFont: StateFlow<Boolean> = settings.followSystemFont
    val crescendoSeconds: StateFlow<Int> = settings.crescendoSeconds
    val homeLayout: StateFlow<HomeLayoutConfig> = settings.homeLayout
    val worldClockZones: StateFlow<List<String>> = settings.worldClockZones
    val timerSnapshot: StateFlow<TimerSnapshot> = timerController.state
    val testRingResult: StateFlow<TestRingResult?> = RingService.testRingResult
    val activeRinging: StateFlow<RingService.Ringing?> = RingService.ringing

    val availableUpdateVersion: StateFlow<String?> = storeUpdateManager.availableVersionName
    val isCheckingUpdate: StateFlow<Boolean> = storeUpdateManager.isChecking
    val pendingUpdatePrompt: StateFlow<StoreUpdatePrompt?> = storeUpdateManager.pendingPrompt
    val isStoreUpdateSupported: Boolean get() = storeUpdateManager.isSupported

    fun alarmZone(): ZoneId = settings.alarmZone()

    fun pinnedZones(state: AppSettings.ZoneState): List<PinnedZone> = alarmCoordinator.pinnedZones(state)

    fun ensureHomeZoneInitialized() = settings.ensureHomeZoneInitialized()

    fun onAppReady() = storeUpdateManager.onAppReady(viewModelScope)

    fun checkStoreUpdateManually() = storeUpdateManager.checkManually(viewModelScope)

    fun confirmStoreUpdatePrompt() = storeUpdateManager.confirmUpdatePrompt()

    fun dismissStoreUpdatePrompt() = storeUpdateManager.dismissUpdatePrompt()

    fun acceptPrivacy() = alarmCoordinator.acceptPrivacy()

    fun revokePrivacy() = alarmCoordinator.revokePrivacy()

    fun completeOnboarding() = settings.completeOnboarding()

    fun dismissReliabilityGuide() = settings.dismissReliabilityGuide()

    fun dismissHabitHint() = settings.dismissHabitHint()

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    fun setThemeSeed(seed: ThemeSeed) = settings.setThemeSeed(seed)

    fun setFollowSystemFont(follow: Boolean) = settings.setFollowSystemFont(follow)

    fun setGlobalVibrate(enabled: Boolean) = settings.setGlobalVibrate(enabled)

    fun setCrescendoSeconds(seconds: Int) = settings.setCrescendoSeconds(seconds)

    fun saveHomeLayout(config: HomeLayoutConfig): Boolean = settings.saveHomeLayout(config)

    fun addWorldClockZone(zoneId: String) = settings.addWorldClockZone(zoneId)

    fun removeWorldClockZone(zoneId: String) = settings.removeWorldClockZone(zoneId)

    fun switchZoneTemporarily(zoneId: String) = alarmCoordinator.changeZone { switchTo(zoneId) }

    fun setHomeZone(zoneId: String) = alarmCoordinator.changeZone { setHome(zoneId) }

    fun switchBackHomeZone() = alarmCoordinator.changeZone { switchBackHome() }

    fun dismissSystemZoneMismatch(systemZoneId: String) = settings.dismissSystemZoneMismatch(systemZoneId)

    fun addHabitDelta(type: HabitType, delta: Int) {
        habitStore.add(type, LocalDate.now(settings.alarmZone()), delta)
    }

    fun quickCreateWakeUp(): Alarm = alarmCoordinator.saveAlarm(alarmCoordinator.createWakeUpTemplate())

    fun quickCreateWater(): Alarm = alarmCoordinator.saveAlarm(alarmCoordinator.createHabitTemplate(HabitType.WATER))

    fun saveAlarm(draft: Alarm): Alarm = alarmCoordinator.saveAlarm(draft)

    fun toggleAlarm(alarm: Alarm, enabled: Boolean): Alarm = alarmCoordinator.toggleAlarm(alarm, enabled)

    fun skipNextDate(alarm: Alarm, date: LocalDate) = alarmCoordinator.skipDate(alarm, date)

    fun clearSkips(alarm: Alarm) = alarmCoordinator.clearSkips(alarm)

    fun cancelSnooze(alarm: Alarm) = alarmCoordinator.cancelSnooze(alarm)

    fun deleteAlarm(alarm: Alarm, pruneImmediately: Boolean = false) =
        alarmCoordinator.deleteAlarm(alarm, pruneImmediately = pruneImmediately)

    fun restoreAlarm(alarm: Alarm): Alarm = alarmCoordinator.restoreAlarm(alarm)

    fun pruneUnusedRingtones() = alarmCoordinator.pruneUnusedRingtones()

    fun deleteDisabledOneShots() = alarmCoordinator.deleteDisabledOneShots()

    fun scheduleQuickNap(minutes: Int): Alarm = alarmCoordinator.scheduleQuickNap(minutes)

    fun cancelQuickNap(nap: Alarm) = alarmCoordinator.cancelQuickNap(nap)

    fun scheduleLockScreenTest(): Instant = alarmScheduler.scheduleLockScreenTest()

    fun cancelLockScreenTest() = alarmScheduler.cancelLockScreenTest()

    fun acknowledgeAutostartFixed() = alarmScheduler.acknowledgeAutostartFixedForCurrentBoot()

    // 倒计时动作透传
    fun setTimerDuration(durationMs: Long) = timerController.setDuration(durationMs)
    fun adjustTimerDuration(deltaMs: Long) = timerController.adjustIdleDuration(deltaMs)
    fun startOrResumeTimer() = timerController.startOrResume()
    fun pauseTimer() = timerController.pause()
    fun resetTimer() = timerController.reset()
    fun addOneMinuteToTimer() = timerController.addOneMinute()
    fun dismissFinishedTimer() = timerController.dismissFinished()
    fun restartTimer() = timerController.restart()
}
