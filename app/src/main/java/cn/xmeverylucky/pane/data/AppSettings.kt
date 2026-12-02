package cn.xmeverylucky.pane.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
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

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _zone = MutableStateFlow(read())
    val zone: StateFlow<ZoneState> = _zone.asStateFlow()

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

    private val _globalVibrate = MutableStateFlow(prefs.getBoolean(KEY_GLOBAL_VIBRATE, true))
    val globalVibrate: StateFlow<Boolean> = _globalVibrate.asStateFlow()

    private val _crescendoSeconds = MutableStateFlow(sanitizeCrescendo(prefs.getInt(KEY_CRESCENDO_SECONDS, 0)))
    val crescendoSeconds: StateFlow<Int> = _crescendoSeconds.asStateFlow()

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

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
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

    fun hasPromptedNotification(): Boolean = prefs.getBoolean(KEY_NOTIFICATION_PROMPTED, false)

    fun markNotificationPrompted() {
        prefs.edit().putBoolean(KEY_NOTIFICATION_PROMPTED, true).apply()
    }

    fun setHome(id: String) = write(_zone.value.copy(home = id, current = null).withRecent(id))

    fun switchTo(id: String) {
        val s = _zone.value
        write(s.copy(current = if (id == s.home) null else id).withRecent(id))
    }

    fun switchBackHome() = write(_zone.value.copy(current = null))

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

    companion object {
        const val PREFS_NAME = "settings"
        val CRESCENDO_OPTIONS = listOf(0, 10, 30, 60)
        private const val KEY_HOME = "home_zone"
        private const val KEY_CURRENT = "current_zone"
        private const val KEY_RECENTS = "recent_zones"
        private const val KEY_PRIVACY_ACCEPTED = "privacy_accepted"
        private const val KEY_REVOKED_ALARMS_NOTICE = "revoked_alarms_notice"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_NOTIFICATION_PROMPTED = "notification_prompted"
        private const val KEY_RELIABILITY_GUIDE_DISMISSED = "reliability_guide_dismissed"
        private const val KEY_HABIT_HINT_DISMISSED = "habit_hint_dismissed"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_GLOBAL_VIBRATE = "global_vibrate"
        private const val KEY_CRESCENDO_SECONDS = "crescendo_seconds"
        private const val MAX_RECENTS = 5

        fun sanitizeCrescendo(seconds: Int): Int =
            if (seconds in CRESCENDO_OPTIONS) seconds else 0
    }
}
