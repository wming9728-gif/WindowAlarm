package cn.xmeverylucky.pane.feature.alarm.edit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.xmeverylucky.pane.core.database.migration.LegacyJsonMigrator
import cn.xmeverylucky.pane.data.AlarmStore
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.HabitType
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.domain.PinnedZone
import cn.xmeverylucky.pane.domain.ScheduleMode
import cn.xmeverylucky.pane.region.RegionConfig
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class AlarmEditUiState(
    val draft: Alarm,
    val initialAlarm: Alarm,
    val isNew: Boolean,
    val missingTarget: Boolean = false,
    val importingRingtone: Boolean = false,
)

@HiltViewModel
class AlarmEditViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    alarmStore: AlarmStore,
    private val settings: AppSettings,
    private val coordinator: AlarmCoordinator,
) : ViewModel() {

    private val importedDraftUris = mutableSetOf<String>()
    private var submitted = false

    val alarmZone: ZoneId get() = settings.alarmZone()
    val globalVibrate: StateFlow<Boolean> = settings.globalVibrate
    val zoneState: StateFlow<AppSettings.ZoneState> = settings.zone

    private val _uiState: MutableStateFlow<AlarmEditUiState>
    val uiState: StateFlow<AlarmEditUiState>

    init {
        val editId = savedStateHandle.get<Long>(ARG_ALARM_ID)
        val isNew = editId == null
        val loadedInitial: Alarm? = if (isNew) {
            val habitName = savedStateHandle.get<String>(ARG_PRESET_HABIT)
            val habit = HabitType.entries.firstOrNull { it.name == habitName } ?: HabitType.NONE
            coordinator.createHabitTemplate(habit)
        } else {
            alarmStore.get(editId)
        }

        val normalizedInitial = normalizeForRegion(loadedInitial ?: Alarm())
        val restoredDraft = savedStateHandle.get<String>(KEY_DRAFT_JSON)
            ?.let(LegacyJsonMigrator::decodeAlarmDraft)
            ?: normalizedInitial

        val restoredImports = savedStateHandle.get<ArrayList<String>>(KEY_IMPORTED_URIS).orEmpty()
        restoredImports.forEach { uri ->
            importedDraftUris += uri
            coordinator.protectDraftRingtone(uri)
        }

        _uiState = MutableStateFlow(
            AlarmEditUiState(
                draft = restoredDraft,
                initialAlarm = normalizedInitial,
                isNew = isNew,
                missingTarget = !isNew && loadedInitial == null,
            ),
        )
        uiState = _uiState.asStateFlow()
    }

    fun pinnedZones(state: AppSettings.ZoneState): List<PinnedZone> =
        coordinator.pinnedZones(state)

    fun updateDraft(transform: (Alarm) -> Alarm) {
        _uiState.update { current ->
            val updated = transform(current.draft)
            savedStateHandle[KEY_DRAFT_JSON] = LegacyJsonMigrator.encodeAlarmDraft(updated)
            current.copy(draft = updated)
        }
    }

    fun importRingtone(uri: Uri, onError: (String?) -> Unit) {
        _uiState.update { it.copy(importingRingtone = true) }
        viewModelScope.launch {
            val result = coordinator.importRingtone(uri)
            _uiState.update { it.copy(importingRingtone = false) }
            result
                .onSuccess { imported ->
                    val importedStr = imported.toString()
                    importedDraftUris += importedStr
                    savedStateHandle[KEY_IMPORTED_URIS] = ArrayList(importedDraftUris)
                    coordinator.protectDraftRingtone(importedStr)
                    updateDraft { it.copy(ringtoneUri = importedStr) }
                }
                .onFailure { err ->
                    onError(err.message)
                }
        }
    }

    fun saveIfValid(): Alarm? {
        if (submitted) return null
        val currentDraft = _uiState.value.draft
        if (!NextTriggerCalculator.hasValidWindowPoints(currentDraft)) {
            return null
        }
        submitted = true
        return coordinator.saveAlarm(currentDraft)
    }

    fun deleteAlarm() {
        val target = _uiState.value.initialAlarm
        if (target.id > 0L) {
            coordinator.deleteAlarm(target, pruneImmediately = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (importedDraftUris.isNotEmpty()) {
            coordinator.releaseDraftRingtones(importedDraftUris.toList())
            importedDraftUris.clear()
        }
    }

    private fun normalizeForRegion(alarm: Alarm): Alarm =
        if (!RegionConfig.supportsHolidaySchedule && alarm.scheduleMode != ScheduleMode.WEEKDAYS) {
            alarm.copy(
                scheduleMode = ScheduleMode.WEEKDAYS,
                weekdays = if (alarm.scheduleMode == ScheduleMode.CN_WORKDAY) Alarm.MON_TO_FRI else Alarm.SAT_SUN,
            )
        } else {
            alarm
        }

    companion object {
        private const val ARG_ALARM_ID = "alarmId"
        private const val ARG_PRESET_HABIT = "presetHabitName"
        private const val KEY_DRAFT_JSON = "alarm_edit_draft_json"
        private const val KEY_IMPORTED_URIS = "alarm_edit_imported_uris"
    }
}
