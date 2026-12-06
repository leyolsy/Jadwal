package com.example.jadwal.ui.timings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.ProfileRepository
import com.example.jadwal.data.ProfileRepository.ApplyResult
import com.example.jadwal.data.ProfileRepository.DeleteResult
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.ShareService
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.deeplink.DeeplinkParser
import com.example.jadwal.deeplink.Inbound
import com.example.jadwal.domain.BellSchedule
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.TimingProfileCodec
import com.example.jadwal.domain.TimingSlot
import com.example.jadwal.ui.components.FeedbackKind
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PeriodTimingsViewModel(
    private val profileRepository: ProfileRepository,
    private val timetableRepository: TimetableRepository,
    private val settingsRepository: SettingsRepository,
    private val shareService: ShareService,
) : ViewModel() {

    private val _state = MutableStateFlow(PeriodTimingsUiState())
    val state: StateFlow<PeriodTimingsUiState> = _state.asStateFlow()

    private val _effects = Channel<PeriodTimingsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        write("Could not load timing profiles.") {
            val count = settingsRepository.periodCount.value
            val profiles = profileRepository.load(count, timetableRepository.timetable.value)
            val active = profileRepository.activeId.value
            _state.update {
                it.copy(
                    loading = false,
                    profiles = profiles,
                    selectedId = active ?: profiles.firstOrNull()?.id,
                    periodCount = count,
                    activeProfileId = active,
                )
            }
        }
        viewModelScope.launch {
            profileRepository.profiles.collect { stored ->
                if (stored.isEmpty()) return@collect
                _state.update { current ->
                    if (current.busy || current.hasUnsavedProfileChanges) return@update current
                    val selected = current.selectedId?.takeIf { id -> stored.any { it.id == id } }
                        ?: current.activeProfileId?.takeIf { id -> stored.any { it.id == id } }
                        ?: stored.first().id
                    current.copy(profiles = stored, selectedId = selected, loading = false)
                }
            }
        }
        viewModelScope.launch {
            profileRepository.activeId.collect { id ->
                _state.update { it.copy(activeProfileId = id) }
            }
        }
        viewModelScope.launch {
            settingsRepository.periodCount.collect { count ->
                _state.update { current ->
                    if (current.hasUnsavedProfileChanges || current.busy) current
                    else current.copy(periodCount = count)
                }
            }
        }
    }

    fun select(id: String) {
        if (_state.value.busy || _state.value.profiles.none { it.id == id }) return
        _state.update { it.copy(selectedId = id) }
    }

    fun create(name: String) {
        val current = _state.value
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val source = current.selectedProfile
        val slots = (1..current.periodCount).associateWith { number ->
            source?.timingFor(number) ?: BellSchedule.defaultTimingForPeriod(number)
        }
        val profile = TimingProfile(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            slots = slots,
        )
        write("Could not create the timing profile.") {
            profileRepository.saveProfile(profile)
            addToDraft(profile)
            message("Saved profile \"${profile.name}\"")
        }
    }

    fun rename(name: String) {
        val profile = _state.value.selectedProfile ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty() || trimmed == profile.name) return
        write("Could not rename the timing profile.") {
            checkNotNull(profileRepository.rename(profile.id, trimmed))
            _state.update { current ->
                current.copy(profiles = current.profiles.map {
                    if (it.id == profile.id) it.copy(name = trimmed) else it
                })
            }
            message("Renamed profile to \"$trimmed\"")
        }
    }

    fun duplicate() {
        val profile = _state.value.selectedProfile ?: return
        write("Could not duplicate the timing profile.") {
            addToDraft(profileRepository.duplicate(profile))
        }
    }

    fun delete() {
        val profile = _state.value.selectedProfile ?: return
        write("Could not delete the timing profile.") {
            when (profileRepository.delete(profile.id)) {
                DeleteResult.Deleted -> _state.update { current ->
                    val remaining = current.profiles.filterNot { it.id == profile.id }
                    current.copy(
                        profiles = remaining,
                        selectedId = remaining.firstOrNull()?.id,
                        activeProfileId = current.activeProfileId?.takeUnless { it == profile.id },
                    )
                }
                DeleteResult.LastProfile -> message("Cannot delete the only profile.", FeedbackKind.Error)
                DeleteResult.NotFound -> message("Profile no longer exists.", FeedbackKind.Error)
            }
        }
    }

    fun setStart(periodNumber: Int, time: MinuteOfDay) {
        updateSlot(periodNumber) { it.copy(start = time) }
    }

    fun setEnd(periodNumber: Int, time: MinuteOfDay) {
        updateSlot(periodNumber) { it.copy(end = time) }
    }

    fun addPeriodSlot() {
        val current = _state.value
        if (current.busy) return
        val result = profileRepository.addPeriodSlot(current.profiles, current.periodCount)
        if (result.atMax) {
            message("Maximum 15 periods supported.", FeedbackKind.Info)
            return
        }
        _state.update { it.copy(profiles = result.profiles, periodCount = result.periodCount, hasUnsavedProfileChanges = true) }
    }

    fun removeLastPeriodSlot() {
        val current = _state.value
        if (current.busy || current.periodCount <= 1) return
        val result = profileRepository.removeLastPeriodSlot(current.profiles, current.periodCount)
        _state.update { it.copy(profiles = result.profiles, periodCount = result.periodCount, hasUnsavedProfileChanges = true) }
    }

    fun saveProfile() {
        val current = _state.value
        val profile = current.selectedProfile ?: return
        write("Failed to save profile. Please try again.") {
            profileRepository.saveProfiles(current.profiles, current.periodCount)
            _state.update { it.copy(hasUnsavedProfileChanges = false) }
            message("Saved profile \"${profile.name}\"")
        }
    }

    fun apply() {
        val current = _state.value
        val profile = current.selectedProfile ?: return
        write("Could not update the timetable.") {
            when (profileRepository.apply(profile, current.profiles, current.periodCount)) {
                is ApplyResult.Applied -> {
                    _state.update { it.copy(
                        activeProfileId = profile.id,
                        timetableModified = true,
                        hasUnsavedProfileChanges = false,
                    ) }
                    message("Timetable updated with \"${profile.name}\" timings!")
                }
                ApplyResult.NoTimetable -> message("No timetable found to update.", FeedbackKind.Error)
            }
        }
    }

    fun importPayload(raw: String) {
        val parsed = parseProfilePayload(raw)
        if (parsed == null) {
            message("Could not parse timing profile from link or code.", FeedbackKind.Error)
            return
        }
        write("Could not save imported profile.") {
            val imported = profileRepository.import(parsed)
            addToDraft(imported)
            message("Added \"${imported.name}\" to saved profiles!")
        }
    }

    private fun addToDraft(profile: TimingProfile) {
        _state.update { current ->
            current.copy(profiles = current.profiles.filterNot { it.id == profile.id } + profile, selectedId = profile.id)
        }
    }

    fun share() {
        val profile = _state.value.selectedProfile ?: return
        val shared = shareService.shareText(TimingProfileCodec.formatShareText(profile))
        if (!shared) {
            _effects.trySend(
                PeriodTimingsEffect.Message(
                    "Unable to open system share sheet",
                    FeedbackKind.Error,
                ),
            )
        }
    }

    private fun updateSlot(periodNumber: Int, transform: (TimingSlot) -> TimingSlot) {
        val current = _state.value
        val profile = current.selectedProfile ?: return
        if (current.busy || periodNumber !in 1..current.periodCount) return
        val updated = profile.copy(
            slots = profile.slots + (periodNumber to transform(profile.timingFor(periodNumber))),
        )
        _state.update {
            it.copy(
                profiles = it.profiles.map { row -> if (row.id == profile.id) updated else row },
                hasUnsavedProfileChanges = true,
            )
        }
    }

    private fun message(text: String, kind: FeedbackKind = FeedbackKind.Success) {
        _effects.trySend(PeriodTimingsEffect.Message(text, kind))
    }

    private fun write(failure: String, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                message(error.message ?: failure, FeedbackKind.Error)
            } catch (_: Exception) {
                message(failure, FeedbackKind.Error)
            } finally {
                _state.update { it.copy(busy = false, loading = false) }
            }
        }
    }

    companion object {
        /** All four intake forms: `jadwal://`, `JADWAL_PROFILE:`, `http(s)://`, raw JSON. */
        fun parseProfilePayload(raw: String): TimingProfile? =
            (DeeplinkParser.parse(raw) as? Inbound.Profile)?.profile

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PeriodTimingsViewModel(
                        profileRepository = container.profileRepository,
                        timetableRepository = container.timetableRepository,
                        settingsRepository = container.settingsRepository,
                        shareService = container.shareService,
                    ) as T
            }
    }
}
