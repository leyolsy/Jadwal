package com.example.jadwal.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimetableJson
import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.ui.components.FeedbackKind
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class SetupViewModel(
    private val timetableRepository: TimetableRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    private val _effects = Channel<SetupEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun leaveWelcome() {
        _state.value = _state.value.copy(step = SetupStep.One, stepOneExpanded = true)
    }

    fun showWelcome() {
        _state.value = _state.value.copy(step = SetupStep.Welcome)
    }

    fun setStepOneExpanded(expanded: Boolean) {
        _state.value = _state.value.copy(stepOneExpanded = expanded)
    }

    fun completeStepOne() {
        _state.value = _state.value.copy(
            step = SetupStep.Two,
            stepOneComplete = true,
            stepOneExpanded = false,
        )
    }

    fun setInstalledAssistants(names: Set<String>) {
        _state.value = _state.value.copy(installedAssistants = names)
    }

    fun onRawChanged(text: String) {
        val parsed = TimetableValidator.tryParseAndNormalize(text)
        _state.value = _state.value.copy(rawText = text, parsed = parsed, error = null)
    }

    fun toggleManualEditor() {
        _state.value = _state.value.copy(showManualEditor = !_state.value.showManualEditor)
    }

    fun loadSample() {
        val raw = TimetableJson.write(sampleTimetable)
        _state.value = _state.value.copy(
            step = SetupStep.Two,
            stepOneComplete = true,
            stepOneExpanded = false,
            parsed = sampleTimetable,
            rawText = raw,
            error = null,
            launchedAssistant = null,
        )
        send(SetupEffect.Message("Loaded sample schedule for Demo Teacher!", FeedbackKind.Success))
    }

    fun loadImported(timetable: Timetable, raw: String? = null, message: String? = null) {
        _state.value = _state.value.copy(
            step = SetupStep.Two,
            stepOneComplete = true,
            stepOneExpanded = false,
            parsed = timetable,
            rawText = raw ?: TimetableJson.write(timetable),
            error = null,
        )
        message?.let { send(SetupEffect.Message(it, FeedbackKind.Success)) }
    }

    fun markPromptCopied() {
        _state.value = _state.value.copy(
            step = SetupStep.Two,
            stepOneComplete = true,
            stepOneExpanded = false,
            promptCopied = true,
            error = null,
        )
    }

    fun markAssistantLaunched(name: String) {
        markPromptCopied()
        _state.value = _state.value.copy(launchedAssistant = name)
    }

    fun clearImported() {
        _state.value = _state.value.copy(parsed = null, rawText = "", error = null)
    }

    /** Validates the raw editor when needed, saves, then lets the screen pick the next step. */
    fun import() {
        val current = _state.value
        if (current.processing) return
        val timetable = current.parsed ?: run {
            if (current.rawText.isBlank()) {
                _state.value = current.copy(
                    error = "Please copy a timetable or paste JSON to continue.",
                )
                return
            }
            when (val result = TimetableValidator.validate(current.rawText)) {
                is com.example.jadwal.domain.ValidationResult.Success -> result.timetable
                is com.example.jadwal.domain.ValidationResult.Failure -> {
                    _state.value = current.copy(error = result.message)
                    return
                }
            }
        }

        _state.value = current.copy(processing = true, error = null)
        viewModelScope.launch {
            runCatching { timetableRepository.save(timetable) }
                .onSuccess {
                    _state.value = _state.value.copy(processing = false)
                    send(SetupEffect.Imported)
                }
                .onFailure {
                    _state.value = _state.value.copy(
                        processing = false,
                        error = "Something went wrong while saving: ${it.message}",
                    )
                }
        }
    }

    fun showStepThree() {
        _state.value = _state.value.copy(step = SetupStep.Three)
    }

    fun refreshPermissions(notifications: Boolean, alarms: Boolean) {
        _state.value = _state.value.copy(
            notificationsEnabled = notifications,
            alarmsEnabled = alarms,
        )
    }

    fun showError(message: String) {
        _state.value = _state.value.copy(error = message, processing = false)
    }

    fun dismissError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun send(effect: SetupEffect) {
        viewModelScope.launch { _effects.send(effect) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SetupViewModel(container.timetableRepository) as T
            }
    }
}
