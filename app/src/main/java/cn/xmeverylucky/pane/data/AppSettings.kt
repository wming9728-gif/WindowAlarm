package cn.xmeverylucky.pane.data

import android.content.Context
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.AlarmMode
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.ReminderStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId

enum class FeatureGuide {
    /** 进入首页时触发：锁屏响铃实测引导 */
    LOCK_SCREEN_TEST,
    /** 首次进入习惯 Tab 时触发：喝水轻提醒与打卡引导 */
    HABIT_GENTLE,
    /** 首次进入首页布局页时触发：自定义组件与排序引导 */
    HOME_LAYOUT,
    /** 闹钟编辑页首次切换到「时段内随机」时触发 */
    EDIT_RANDOM_MODE,
    /** 闹钟编辑页首次切换到「轻提醒」样式时触发 */
    EDIT_GENTLE_STYLE,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ThemeSeed {
    DYNAMIC,
    INDIGO,
    TERRACOTTA,
    SAGE,
    GRAPHITE,
}

class AppSettings(context: Context) {

    data class ZoneState(
        val home: String?,
        val current: String?,
        val recents: List<String>,
    ) {
        val isConfigured: Boolean get() = home != null

        val isAway: Boolean get() = current != null && current != home

        val activeId: String? get() = current ?: home
    }

    data class SystemZoneMismatch(
        val systemZone: ZoneId,
        val activeZone: ZoneId,
        val offsetDiffSeconds: Int,
    )

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _zone = MutableStateFlow(read())
    val zone: StateFlow<ZoneState> = _zone.asStateFlow()

    private val _dismissedSystemZoneMismatchId =
        MutableStateFlow(prefs.getString(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH, null))
    val dismissedSystemZoneMismatchId: StateFlow<String?> = _dismissedSystemZoneMismatchId.asStateFlow()

    private val _privacyAccepted = MutableStateFlow(prefs.getBoolean(KEY_PRIVACY_ACCEPTED, false))
    val privacyAccepted: StateFlow<Boolean> = _privacyAccepted.asStateFlow()

    private val _revokedAlarmsNotice =
        MutableStateFlow(prefs.getBoolean(KEY_REVOKED_ALARMS_NOTICE, false))
    val revokedAlarmsNotice: StateFlow<Boolean> = _revokedAlarmsNotice.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false))
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    private val _reliabilityGuideDismissed =
        MutableStateFlow(prefs.getBoolean(KEY_RELIABILITY_GUIDE_DISMISSED, false))
    val reliabilityGuideDismissed: StateFlow<Boolean> = _reliabilityGuideDismissed.asStateFlow()

    private val _habitHintDismissed =
        MutableStateFlow(prefs.getBoolean(KEY_HABIT_HINT_DISMISSED, false))
    val habitHintDismissed: StateFlow<Boolean> = _habitHintDismissed.asStateFlow()

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _themeSeed = MutableStateFlow(readThemeSeed())
    val themeSeed: StateFlow<ThemeSeed> = _themeSeed.asStateFlow()

    private val _followSystemFont = MutableStateFlow(prefs.getBoolean(KEY_FOLLOW_SYSTEM_FONT, false))
    val followSystemFont: StateFlow<Boolean> = _followSystemFont.asStateFlow()

    private val _globalVibrate = MutableStateFlow(prefs.getBoolean(KEY_GLOBAL_VIBRATE, true))
    val globalVibrate: StateFlow<Boolean> = _globalVibrate.asStateFlow()

    private val _crescendoSeconds = MutableStateFlow(sanitizeCrescendo(prefs.getInt(KEY_CRESCENDO_SECONDS, 0)))
    val crescendoSeconds: StateFlow<Int> = _crescendoSeconds.asStateFlow()

    private val _homeLayout = MutableStateFlow(readHomeLayout())
    val homeLayout: StateFlow<HomeLayoutConfig> = _homeLayout.asStateFlow()

    private val _worldClockZones = MutableStateFlow(readWorldClockZones())
    val worldClockZones: StateFlow<List<String>> = _worldClockZones.asStateFlow()

    private val _seenFeatureGuides = MutableStateFlow(readSeenFeatureGuides())
    val seenFeatureGuides: StateFlow<Set<FeatureGuide>> = _seenFeatureGuides.asStateFlow()

    fun alarmZone(): ZoneId = parse(_zone.value.activeId) ?: ZoneId.systemDefault()

    fun homeZone(): ZoneId? = parse(_zone.value.home)

    fun acceptPrivacy() {
        ensureHomeZoneInitialized()
        prefs.edit()
            .putBoolean(KEY_PRIVACY_ACCEPTED, true)
            .putBoolean(KEY_REVOKED_ALARMS_NOTICE, false)
            .apply()
        _privacyAccepted.value = true
        _revokedAlarmsNotice.value = false
    }

    /** 首次启动静默将常驻时区初始化为系统默认时区，已配置的老用户保持原值不覆盖。 */
    fun ensureHomeZoneInitialized() {
        if (_zone.value.home == null) {
            setHome(ZoneId.systemDefault().id)
        }
    }

    fun revokePrivacy() {
        prefs.edit()
            .putBoolean(KEY_PRIVACY_ACCEPTED, false)
            .putBoolean(KEY_REVOKED_ALARMS_NOTICE, true)
            .apply()
        _privacyAccepted.value = false
        _revokedAlarmsNotice.value = true
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
        _onboardingCompleted.value = true
    }

    fun dismissReliabilityGuide() {
        prefs.edit().putBoolean(KEY_RELIABILITY_GUIDE_DISMISSED, true).apply()
        _reliabilityGuideDismissed.value = true
    }

    fun dismissHabitHint() {
        if (!_habitHintDismissed.value) {
            prefs.edit().putBoolean(KEY_HABIT_HINT_DISMISSED, true).apply()
            _habitHintDismissed.value = true
        }
    }

    fun markFeatureGuideSeen(guide: FeatureGuide) {
        val current = _seenFeatureGuides.value
        if (guide in current) return
        writeSeenFeatureGuides(current + guide)
    }

    fun resetAllFeatureGuides() {
        prefs.edit()
            .putBoolean(KEY_FEATURE_GUIDES_MIGRATED, true)
            .putString(KEY_SEEN_FEATURE_GUIDES, "")
            .apply()
        _seenFeatureGuides.value = emptySet()
    }

    /**
     * 老用户升级智能避让：仅执行一次。
     * 若升级前已完成过首启引导，则根据本地已有使用痕迹静默标记已用过的功能引导，
     * 仅在老用户首次触发从未用过的功能时弹出引导；新用户保持空集合等待按需触发。
     */
    fun seedLegacyFeatureGuidesIfNeeded(alarms: List<Alarm>, hasHabitRecords: Boolean) {
        if (prefs.getBoolean(KEY_FEATURE_GUIDES_MIGRATED, false)) return
        val seeded = buildSet {
            addAll(_seenFeatureGuides.value)
            if (_onboardingCompleted.value) {
                if (_reliabilityGuideDismissed.value) {
                    add(FeatureGuide.LOCK_SCREEN_TEST)
                }
                if (_habitHintDismissed.value || hasHabitRecords || alarms.any { it.habitType != HabitType.NONE }) {
                    add(FeatureGuide.HABIT_GENTLE)
                }
                if (prefs.getBoolean(KEY_HOME_LAYOUT_SAVED, false)) {
                    add(FeatureGuide.HOME_LAYOUT)
                }
                if (alarms.any { it.mode == AlarmMode.RANDOM_IN_WINDOW }) {
                    add(FeatureGuide.EDIT_RANDOM_MODE)
                }
                if (alarms.any { it.reminderStyle == ReminderStyle.GENTLE }) {
                    add(FeatureGuide.EDIT_GENTLE_STYLE)
                }
            }
        }
        prefs.edit()
            .putBoolean(KEY_FEATURE_GUIDES_MIGRATED, true)
            .putString(KEY_SEEN_FEATURE_GUIDES, seeded.joinToString(",") { it.name })
            .apply()
        _seenFeatureGuides.value = seeded
    }

    private fun writeSeenFeatureGuides(guides: Set<FeatureGuide>) {
        prefs.edit()
            .putString(KEY_SEEN_FEATURE_GUIDES, guides.joinToString(",") { it.name })
            .apply()
        _seenFeatureGuides.value = guides
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setThemeSeed(seed: ThemeSeed) {
        prefs.edit().putString(KEY_THEME_SEED, seed.name).apply()
        _themeSeed.value = seed
    }

    fun setFollowSystemFont(follow: Boolean) {
        prefs.edit().putBoolean(KEY_FOLLOW_SYSTEM_FONT, follow).apply()
        _followSystemFont.value = follow
    }

    fun setGlobalVibrate(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLOBAL_VIBRATE, enabled).apply()
        _globalVibrate.value = enabled
    }

    fun setCrescendoSeconds(seconds: Int) {
        val normalized = sanitizeCrescendo(seconds)
        prefs.edit().putInt(KEY_CRESCENDO_SECONDS, normalized).apply()
        _crescendoSeconds.value = normalized
    }

    /**
     * 保存首页组件布局配置，不触发闹钟保存、启停或权限变更。
     * 返回是否成功落盘，便于编辑页在失败时保留草稿并允许重试。
     */
    fun saveHomeLayout(config: HomeLayoutConfig): Boolean {
        val sanitized = config.copy(contentWidgets = config.contentWidgets.distinct())
        val committed = prefs.edit()
            .putBoolean(KEY_HOME_LAYOUT_SAVED, true)
            .putBoolean(KEY_HOME_LAYOUT_SHOW_NEXT, sanitized.showNextAlarm)
            .putString(KEY_HOME_LAYOUT_CONTENT, HomeLayoutConfig.encodeContentWidgets(sanitized.contentWidgets))
            .commit()
        if (committed) {
            _homeLayout.value = sanitized
        }
        return committed
    }

    fun addWorldClockZone(zoneId: String) {
        if (parse(zoneId) == null) return
        val current = _worldClockZones.value
        if (zoneId in current) return
        writeWorldClockZones(current + zoneId)
    }

    fun removeWorldClockZone(zoneId: String) {
        val next = _worldClockZones.value.filterNot { it == zoneId }
        writeWorldClockZones(next)
    }

    private fun writeWorldClockZones(zones: List<String>) {
        val sanitized = zones.distinct().filter { parse(it) != null }
        prefs.edit()
            .putBoolean(KEY_WORLD_CLOCK_SAVED, true)
            .putString(KEY_WORLD_CLOCK_ZONES, sanitized.joinToString(","))
            .apply()
        _worldClockZones.value = sanitized
    }

    fun hasPromptedNotification(): Boolean = prefs.getBoolean(KEY_NOTIFICATION_PROMPTED, false)

    fun markNotificationPrompted() {
        prefs.edit().putBoolean(KEY_NOTIFICATION_PROMPTED, true).apply()
    }

    fun setHome(id: String) {
        clearDismissedSystemZoneMismatch()
        write(_zone.value.copy(home = id, current = null).withRecent(id))
    }

    fun switchTo(id: String) {
        clearDismissedSystemZoneMismatch()
        val s = _zone.value
        write(s.copy(current = if (id == s.home) null else id).withRecent(id))
    }

    fun switchBackHome() {
        clearDismissedSystemZoneMismatch()
        write(_zone.value.copy(current = null))
    }

    fun dismissSystemZoneMismatch(systemZoneId: String) {
        prefs.edit().putString(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH, systemZoneId).apply()
        _dismissedSystemZoneMismatchId.value = systemZoneId
    }

    fun clearDismissedSystemZoneMismatch() {
        if (_dismissedSystemZoneMismatchId.value != null) {
            prefs.edit().remove(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH).apply()
            _dismissedSystemZoneMismatchId.value = null
        }
    }

    fun detectSystemZoneMismatch(
        now: Instant = Instant.now(),
        systemZone: ZoneId = ZoneId.systemDefault(),
    ): SystemZoneMismatch? = detectSystemZoneMismatch(
        zoneState = _zone.value,
        activeZone = alarmZone(),
        dismissedSystemZoneId = _dismissedSystemZoneMismatchId.value,
        now = now,
        systemZone = systemZone,
    )

    private fun ZoneState.withRecent(id: String) =
        copy(recents = (listOf(id) + recents.filterNot { it == id }).take(MAX_RECENTS))

    private fun write(state: ZoneState) {
        prefs.edit()
            .putString(KEY_HOME, state.home)
            .putString(KEY_CURRENT, state.current)
            .putString(KEY_RECENTS, state.recents.joinToString(","))
            .apply()
        _zone.value = state
    }

    private fun read() = ZoneState(
        home = prefs.getString(KEY_HOME, null)?.takeIf { parse(it) != null },
        current = prefs.getString(KEY_CURRENT, null)?.takeIf { parse(it) != null },
        recents = prefs.getString(KEY_RECENTS, "").orEmpty().split(',').filter { it.isNotBlank() && parse(it) != null },
    )

    private fun parse(id: String?): ZoneId? = id?.let { runCatching { ZoneId.of(it) }.getOrNull() }

    private fun readThemeMode(): ThemeMode =
        prefs.getString(KEY_THEME_MODE, null)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM

    private fun readThemeSeed(): ThemeSeed =
        prefs.getString(KEY_THEME_SEED, null)
            ?.let { runCatching { ThemeSeed.valueOf(it) }.getOrNull() }
            ?: ThemeSeed.DYNAMIC

    private fun readHomeLayout(): HomeLayoutConfig {
        if (!prefs.getBoolean(KEY_HOME_LAYOUT_SAVED, false)) {
            return HomeLayoutConfig.DEFAULT
        }
        val showNext = prefs.getBoolean(KEY_HOME_LAYOUT_SHOW_NEXT, true)
        val content = HomeLayoutConfig.decodeContentWidgets(prefs.getString(KEY_HOME_LAYOUT_CONTENT, ""))
        return HomeLayoutConfig(showNextAlarm = showNext, contentWidgets = content)
    }

    private fun readWorldClockZones(): List<String> {
        if (!prefs.getBoolean(KEY_WORLD_CLOCK_SAVED, false)) {
            return emptyList()
        }
        return prefs.getString(KEY_WORLD_CLOCK_ZONES, "")
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() && parse(it) != null }
            .distinct()
    }

    private fun readSeenFeatureGuides(): Set<FeatureGuide> =
        prefs.getString(KEY_SEEN_FEATURE_GUIDES, "")
            .orEmpty()
            .split(',')
            .mapNotNull { token ->
                val trimmed = token.trim()
                if (trimmed.isEmpty()) null
                else runCatching { FeatureGuide.valueOf(trimmed) }.getOrNull()
            }
            .toSet()

    companion object {
        const val PREFS_NAME = "settings"
        val CRESCENDO_OPTIONS = listOf(0, 10, 30, 60)
        private const val KEY_HOME = "home_zone"
        private const val KEY_CURRENT = "current_zone"
        private const val KEY_RECENTS = "recent_zones"
        private const val KEY_DISMISSED_SYSTEM_ZONE_MISMATCH = "dismissed_system_zone_mismatch"
        private const val KEY_PRIVACY_ACCEPTED = "privacy_accepted"
        private const val KEY_REVOKED_ALARMS_NOTICE = "revoked_alarms_notice"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_NOTIFICATION_PROMPTED = "notification_prompted"
        private const val KEY_RELIABILITY_GUIDE_DISMISSED = "reliability_guide_dismissed"
        private const val KEY_HABIT_HINT_DISMISSED = "habit_hint_dismissed"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_THEME_SEED = "theme_seed"
        private const val KEY_FOLLOW_SYSTEM_FONT = "follow_system_font"
        private const val KEY_GLOBAL_VIBRATE = "global_vibrate"
        private const val KEY_CRESCENDO_SECONDS = "crescendo_seconds"
        private const val KEY_HOME_LAYOUT_SAVED = "home_layout_saved"
        private const val KEY_HOME_LAYOUT_SHOW_NEXT = "home_layout_show_next"
        private const val KEY_HOME_LAYOUT_CONTENT = "home_layout_content"
        private const val KEY_WORLD_CLOCK_SAVED = "world_clock_saved"
        private const val KEY_WORLD_CLOCK_ZONES = "world_clock_zones"
        private const val KEY_SEEN_FEATURE_GUIDES = "seen_feature_guides"
        private const val KEY_FEATURE_GUIDES_MIGRATED = "feature_guides_migrated"
        private const val MAX_RECENTS = 5

        fun sanitizeCrescendo(seconds: Int): Int =
            if (seconds in CRESCENDO_OPTIONS) seconds else 0

        /**
         * 仅在未主动开启临时差旅时区且系统时区与当前闹钟时区 UTC 偏移不同、
         * 且用户未针对该系统时区显式忽略时，返回跨时区偏移提醒模型。
         */
        fun detectSystemZoneMismatch(
            zoneState: ZoneState,
            activeZone: ZoneId,
            dismissedSystemZoneId: String?,
            now: Instant,
            systemZone: ZoneId,
        ): SystemZoneMismatch? {
            if (!zoneState.isConfigured || zoneState.isAway) return null
            if (dismissedSystemZoneId == systemZone.id) return null
            val diffSeconds = systemZone.rules.getOffset(now).totalSeconds - activeZone.rules.getOffset(now).totalSeconds
            if (diffSeconds == 0) return null
            return SystemZoneMismatch(
                systemZone = systemZone,
                activeZone = activeZone,
                offsetDiffSeconds = diffSeconds,
            )
        }
    }
}
