package cn.xmeverylucky.pane.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import cn.xmeverylucky.pane.core.database.migration.LegacyJsonMigrator
import cn.xmeverylucky.pane.data.AppSettings
import cn.xmeverylucky.pane.domain.Alarm
import cn.xmeverylucky.pane.domain.NextTriggerCalculator
import cn.xmeverylucky.pane.scheduler.AlarmCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.ZoneId
import javax.inject.Inject

data class OnboardingUiState(
    val currentStep: Int = 0,
    val wakeUpDraft: Alarm,
    val savedAlarmId: Long? = null,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val settings: AppSettings,
    private val coordinator: AlarmCoordinator,
) : ViewModel() {

    val alarmZone: ZoneId get() = settings.alarmZone()

    private val _uiState: MutableStateFlow<OnboardingUiState>
    val uiState: StateFlow<OnboardingUiState>

    init {
        val restoredDraft = savedStateHandle.get<String>(KEY_DRAFT_JSON)
            ?.let(LegacyJsonMigrator::decodeAlarmDraft)
            ?: coordinator.createWakeUpTemplate()
        val restoredStep = savedStateHandle.get<Int>(KEY_STEP) ?: 0
        val restoredSavedId = savedStateHandle.get<Long>(KEY_SAVED_ID)
        _uiState = MutableStateFlow(
            OnboardingUiState(
                currentStep = restoredStep,
                wakeUpDraft = restoredDraft,
                savedAlarmId = restoredSavedId,
            ),
        )
        uiState = _uiState.asStateFlow()
    }

    fun updateDraft(updated: Alarm) {
        savedStateHandle[KEY_DRAFT_JSON] = LegacyJsonMigrator.encodeAlarmDraft(updated)
        _uiState.update { it.copy(wakeUpDraft = updated) }
    }

    fun goToStep(step: Int) {
        val clamped = step.coerceIn(0, 1)
        savedStateHandle[KEY_STEP] = clamped
        _uiState.update { it.copy(currentStep = clamped) }
    }

    fun saveWakeUpDraft(): Alarm? {
        val state = _uiState.value
        val toSave = state.savedAlarmId?.let { state.wakeUpDraft.copy(id = it) } ?: state.wakeUpDraft
        if (!NextTriggerCalculator.hasValidWindowPoints(toSave)) return null
        val saved = coordinator.saveAlarm(toSave)
        savedStateHandle[KEY_SAVED_ID] = saved.id
        _uiState.update { it.copy(savedAlarmId = saved.id) }
        return saved
    }

    companion object {
        private const val KEY_DRAFT_JSON = "onboarding_draft_json"
        private const val KEY_STEP = "onboarding_step"
        private const val KEY_SAVED_ID = "onboarding_saved_id"
    }
}
