package com.example.jadwal.ui.misc

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.LibraryRepository
import com.example.jadwal.data.ProfileRepository
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.domain.DayKey
import com.example.jadwal.notifications.NotificationScheduler
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.ui.home.currentWeekDays
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MiscViewModel(
    private val settingsRepository: SettingsRepository,
    profileRepository: ProfileRepository,
    libraryRepository: LibraryRepository,
    private val scheduler: NotificationScheduler,
) : ViewModel() {

    private val _state = MutableStateFlow(MiscUiState())
    val state: StateFlow<MiscUiState> = _state.asStateFlow()

    private val _effects = Channel<MiscEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        _state.update { it.copy(weekDays = currentWeekDays(LocalDate.now())) }
        viewModelScope.launch {
            settingsRepository.periodCount.collect { count ->
                _state.update { it.copy(periodCount = count) }
            }
        }
        viewModelScope.launch {
            settingsRepository.dutySchedule.collect { schedule ->
                _state.update { it.copy(dutySchedule = schedule) }
            }
        }
        viewModelScope.launch {
            combine(profileRepository.profiles, profileRepository.activeId) { profiles, activeId ->
                profiles.firstOrNull { it.id == activeId }?.name ?: "Default"
            }.collect { name ->
                _state.update { it.copy(activeProfileName = name) }
            }
        }
        viewModelScope.launch {
            combine(libraryRepository.entries, libraryRepository.activeId) { entries, activeId ->
                entries to (entries.firstOrNull { it.id == activeId }?.name ?: "Active")
            }.collect { (entries, activeName) ->
                _state.update {
                    it.copy(savedCount = entries.size, activeTimetableName = activeName)
                }
            }
        }
    }

    fun refreshPermissions(
        notificationsEnabled: Boolean,
        exactAlarmsEnabled: Boolean,
        batteryOptimized: Boolean,
    ) {
        _state.update {
            it.copy(
                notifGranted = notificationsEnabled,
                exactAlarmGranted = exactAlarmsEnabled,
                batteryOptimized = batteryOptimized,
            )
        }
    }

    fun setPeriodCount(count: Int) {
        if (count !in 1..15) return
        viewModelScope.launch {
            settingsRepository.setPeriodCount(count)
            _state.update { it.copy(periodCount = count) }
        }
    }

    fun toggleOffDate(date: LocalDate) {
        viewModelScope.launch {
            settingsRepository.toggleOffDate(date, LocalDate.now())
        }
    }

    fun toggleWeeklyOffDay(day: DayKey) {
        viewModelScope.launch {
            settingsRepository.toggleWeeklyOffDay(day, LocalDate.now())
        }
    }

    fun clearDutySchedule() {
        viewModelScope.launch {
            settingsRepository.clearDutySchedule()
        }
    }

    fun sendTestNotification() {
        if (!_state.value.notifGranted) {
            _effects.trySend(
                MiscEffect.Message("Notification permission denied", FeedbackKind.Error),
            )
            return
        }
        viewModelScope.launch {
            try {
                scheduler.showTestNotification()
                _effects.send(MiscEffect.Message("Test notification sent", FeedbackKind.Success))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                _effects.send(
                    MiscEffect.Message("Could not send test notification", FeedbackKind.Error),
                )
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MiscViewModel(
                        settingsRepository = container.settingsRepository,
                        profileRepository = container.profileRepository,
                        libraryRepository = container.libraryRepository,
                        scheduler = container.scheduler,
                    ) as T
            }
    }
}
