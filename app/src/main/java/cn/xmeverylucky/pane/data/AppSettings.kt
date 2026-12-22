package cn.xmeverylucky.pane.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import cn.xmeverylucky.pane.domain.Alarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.time.DateTimeException
import java.time.Instant
import java.time.ZoneId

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

class AppSettings(
    deviceProtectedContext: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {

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

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        migrations = listOf(SharedPreferencesMigration(deviceProtectedContext, PREFS_NAME)),
        scope = scope,
        produceFile = { deviceProtectedContext.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
    )

    private val prefsFlow = dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    private val snapshot = MutableStateFlow(runBlocking { prefsFlow.first() })

    init {
        scope.launch {
            prefsFlow.collect { latest ->
                snapshot.value = latest
            }
        }
    }

    private fun <T> derive(mapper: (Preferences) -> T): StateFlow<T> =
        snapshot.map(mapper).stateIn(scope, SharingStarted.Eagerly, mapper(snapshot.value))

    val zone: StateFlow<ZoneState> = derive(::parseZoneState)
    val dismissedSystemZoneMismatchId: StateFlow<String?> = derive { it[KEY_DISMISSED_SYSTEM_ZONE_MISMATCH] }
    val privacyAccepted: StateFlow<Boolean> = derive { it[KEY_PRIVACY_ACCEPTED] ?: false }
    val revokedAlarmsNotice: StateFlow<Boolean> = derive { it[KEY_REVOKED_ALARMS_NOTICE] ?: false }
    val onboardingCompleted: StateFlow<Boolean> = derive { it[KEY_ONBOARDING_COMPLETED] ?: false }
    val reliabilityGuideDismissed: StateFlow<Boolean> = derive { it[KEY_RELIABILITY_GUIDE_DISMISSED] ?: false }
    val habitHintDismissed: StateFlow<Boolean> = derive { it[KEY_HABIT_HINT_DISMISSED] ?: false }
    val themeMode: StateFlow<ThemeMode> = derive(::parseThemeMode)
    val themeSeed: StateFlow<ThemeSeed> = derive(::parseThemeSeed)
    val followSystemFont: StateFlow<Boolean> = derive { it[KEY_FOLLOW_SYSTEM_FONT] ?: false }
    val globalVibrate: StateFlow<Boolean> = derive { it[KEY_GLOBAL_VIBRATE] ?: true }
    val crescendoSeconds: StateFlow<Int> = derive { sanitizeCrescendo(it[KEY_CRESCENDO_SECONDS] ?: 0) }
    val homeLayout: StateFlow<HomeLayoutConfig> = derive(::parseHomeLayout)
    val worldClockZones: StateFlow<List<String>> = derive(::parseWorldClockZones)

    fun alarmZone(): ZoneId = parseZoneOrNull(zone.value.activeId) ?: ZoneId.systemDefault()

    fun homeZone(): ZoneId? = parseZoneOrNull(zone.value.home)

    fun acceptPrivacy() {
        val defaultHome = if (zone.value.home == null) ZoneId.systemDefault().id else null
        updatePreferences { prefs ->
            if (defaultHome != null) {
                val updatedZone = zone.value.copy(home = defaultHome, current = null).withRecent(defaultHome)
                writeZoneTo(prefs, updatedZone)
            }
            prefs[KEY_PRIVACY_ACCEPTED] = true
            prefs[KEY_REVOKED_ALARMS_NOTICE] = false
        }
    }

    fun ensureHomeZoneInitialized() {
        if (zone.value.home == null) {
            setHome(ZoneId.systemDefault().id)
        }
    }

    fun revokePrivacy() {
        updatePreferences { prefs ->
            prefs[KEY_PRIVACY_ACCEPTED] = false
            prefs[KEY_REVOKED_ALARMS_NOTICE] = true
        }
    }

    fun completeOnboarding() {
        updatePreferences { it[KEY_ONBOARDING_COMPLETED] = true }
    }

    fun dismissReliabilityGuide() {
        updatePreferences { it[KEY_RELIABILITY_GUIDE_DISMISSED] = true }
    }

    fun dismissHabitHint() {
        updatePreferences { it[KEY_HABIT_HINT_DISMISSED] = true }
    }

    fun setThemeMode(mode: ThemeMode) {
        updatePreferences { it[KEY_THEME_MODE] = mode.name }
    }

    fun setThemeSeed(seed: ThemeSeed) {
        updatePreferences { it[KEY_THEME_SEED] = seed.name }
    }

    fun setFollowSystemFont(follow: Boolean) {
        updatePreferences { it[KEY_FOLLOW_SYSTEM_FONT] = follow }
    }

    fun setGlobalVibrate(enabled: Boolean) {
        updatePreferences { it[KEY_GLOBAL_VIBRATE] = enabled }
    }

    fun setCrescendoSeconds(seconds: Int) {
        val normalized = sanitizeCrescendo(seconds)
        updatePreferences { it[KEY_CRESCENDO_SECONDS] = normalized }
    }

    fun saveHomeLayout(config: HomeLayoutConfig): Boolean {
        val sanitized = config.copy(contentWidgets = config.contentWidgets.distinct())
        updatePreferences { prefs ->
            prefs[KEY_HOME_LAYOUT_SAVED] = true
            prefs[KEY_HOME_LAYOUT_SHOW_NEXT] = sanitized.showNextAlarm
            prefs[KEY_HOME_LAYOUT_CONTENT] = HomeLayoutConfig.encodeContentWidgets(sanitized.contentWidgets)
        }
        return true
    }

    fun addWorldClockZone(zoneId: String) {
        if (parseZoneOrNull(zoneId) == null) return
        val current = worldClockZones.value
        if (zoneId in current) return
        writeWorldClockZones(current + zoneId)
    }

    fun removeWorldClockZone(zoneId: String) {
        writeWorldClockZones(worldClockZones.value.filterNot { it == zoneId })
    }

    private fun writeWorldClockZones(zones: List<String>) {
        val sanitized = zones.distinct().filter { parseZoneOrNull(it) != null }
        updatePreferences { prefs ->
            prefs[KEY_WORLD_CLOCK_SAVED] = true
            prefs[KEY_WORLD_CLOCK_ZONES] = sanitized.joinToString(",")
        }
    }

    fun hasPromptedNotification(): Boolean = snapshot.value[KEY_NOTIFICATION_PROMPTED] ?: false

    fun markNotificationPrompted() {
        updatePreferences { it[KEY_NOTIFICATION_PROMPTED] = true }
    }

    fun setHome(id: String) {
        val next = zone.value.copy(home = id, current = null).withRecent(id)
        updatePreferences { prefs ->
            prefs.remove(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH)
            writeZoneTo(prefs, next)
        }
    }

    fun switchTo(id: String) {
        val current = zone.value
        val next = current.copy(current = if (id == current.home) null else id).withRecent(id)
        updatePreferences { prefs ->
            prefs.remove(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH)
            writeZoneTo(prefs, next)
        }
    }

    fun switchBackHome() {
        val next = zone.value.copy(current = null)
        updatePreferences { prefs ->
            prefs.remove(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH)
            writeZoneTo(prefs, next)
        }
    }

    fun dismissSystemZoneMismatch(systemZoneId: String) {
        updatePreferences { it[KEY_DISMISSED_SYSTEM_ZONE_MISMATCH] = systemZoneId }
    }

    fun clearDismissedSystemZoneMismatch() {
        if (dismissedSystemZoneMismatchId.value != null) {
            updatePreferences { it.remove(KEY_DISMISSED_SYSTEM_ZONE_MISMATCH) }
        }
    }

    fun detectSystemZoneMismatch(
        now: Instant = Instant.now(),
        systemZone: ZoneId = ZoneId.systemDefault(),
    ): SystemZoneMismatch? = detectSystemZoneMismatch(
        zoneState = zone.value,
        activeZone = alarmZone(),
        dismissedSystemZoneId = dismissedSystemZoneMismatchId.value,
        now = now,
        systemZone = systemZone,
    )

    private fun updatePreferences(block: (MutablePreferences) -> Unit) {
        val optimistic = snapshot.value.toMutablePreferences().also(block)
        snapshot.value = optimistic
        scope.launch {
            dataStore.edit(block)
        }
    }

    private fun writeZoneTo(prefs: MutablePreferences, state: ZoneState) {
        if (state.home != null) prefs[KEY_HOME] = state.home else prefs.remove(KEY_HOME)
        if (state.current != null) prefs[KEY_CURRENT] = state.current else prefs.remove(KEY_CURRENT)
        prefs[KEY_RECENTS] = state.recents.joinToString(",")
    }

    private fun ZoneState.withRecent(id: String): ZoneState =
        copy(recents = (listOf(id) + recents.filterNot { it == id }).take(MAX_RECENTS))

    private fun parseZoneState(prefs: Preferences): ZoneState = ZoneState(
        home = prefs[KEY_HOME]?.takeIf { parseZoneOrNull(it) != null },
        current = prefs[KEY_CURRENT]?.takeIf { parseZoneOrNull(it) != null },
        recents = prefs[KEY_RECENTS]
            .orEmpty()
            .split(',')
            .filter { it.isNotBlank() && parseZoneOrNull(it) != null },
    )

    private fun parseThemeMode(prefs: Preferences): ThemeMode =
        prefs[KEY_THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM

    private fun parseThemeSeed(prefs: Preferences): ThemeSeed =
        prefs[KEY_THEME_SEED]?.let { raw ->
            ThemeSeed.entries.firstOrNull { it.name == raw }
        } ?: ThemeSeed.DYNAMIC

    private fun parseHomeLayout(prefs: Preferences): HomeLayoutConfig {
        if (prefs[KEY_HOME_LAYOUT_SAVED] != true) {
            return HomeLayoutConfig.DEFAULT
        }
        val showNext = prefs[KEY_HOME_LAYOUT_SHOW_NEXT] ?: true
        val content = HomeLayoutConfig.decodeContentWidgets(prefs[KEY_HOME_LAYOUT_CONTENT].orEmpty())
        return HomeLayoutConfig(showNextAlarm = showNext, contentWidgets = content)
    }

    private fun parseWorldClockZones(prefs: Preferences): List<String> {
        if (prefs[KEY_WORLD_CLOCK_SAVED] != true) {
            return emptyList()
        }
        return prefs[KEY_WORLD_CLOCK_ZONES]
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() && parseZoneOrNull(it) != null }
            .distinct()
    }

    private fun parseZoneOrNull(id: String?): ZoneId? {
        if (id.isNullOrBlank()) return null
        return try {
            ZoneId.of(id)
        } catch (_: DateTimeException) {
            null
        }
    }

    companion object {
        const val PREFS_NAME = "settings"
        private const val DATASTORE_FILE_NAME = "pane_settings"
        val CRESCENDO_OPTIONS = listOf(0, 10, 30, 60)
        private const val MAX_RECENTS = 5

        private val KEY_HOME = stringPreferencesKey("home_zone")
        private val KEY_CURRENT = stringPreferencesKey("current_zone")
        private val KEY_RECENTS = stringPreferencesKey("recent_zones")
        private val KEY_DISMISSED_SYSTEM_ZONE_MISMATCH = stringPreferencesKey("dismissed_system_zone_mismatch")
        private val KEY_PRIVACY_ACCEPTED = booleanPreferencesKey("privacy_accepted")
        private val KEY_REVOKED_ALARMS_NOTICE = booleanPreferencesKey("revoked_alarms_notice")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_NOTIFICATION_PROMPTED = booleanPreferencesKey("notification_prompted")
        private val KEY_RELIABILITY_GUIDE_DISMISSED = booleanPreferencesKey("reliability_guide_dismissed")
        private val KEY_HABIT_HINT_DISMISSED = booleanPreferencesKey("habit_hint_dismissed")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_THEME_SEED = stringPreferencesKey("theme_seed")
        private val KEY_FOLLOW_SYSTEM_FONT = booleanPreferencesKey("follow_system_font")
        private val KEY_GLOBAL_VIBRATE = booleanPreferencesKey("global_vibrate")
        private val KEY_CRESCENDO_SECONDS = intPreferencesKey("crescendo_seconds")
        private val KEY_HOME_LAYOUT_SAVED = booleanPreferencesKey("home_layout_saved")
        private val KEY_HOME_LAYOUT_SHOW_NEXT = booleanPreferencesKey("home_layout_show_next")
        private val KEY_HOME_LAYOUT_CONTENT = stringPreferencesKey("home_layout_content")
        private val KEY_WORLD_CLOCK_SAVED = booleanPreferencesKey("world_clock_saved")
        private val KEY_WORLD_CLOCK_ZONES = stringPreferencesKey("world_clock_zones")

        fun sanitizeCrescendo(seconds: Int): Int =
            if (seconds in CRESCENDO_OPTIONS) seconds else 0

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
