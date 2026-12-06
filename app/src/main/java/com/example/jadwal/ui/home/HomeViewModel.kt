package com.example.jadwal.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.FinishedPeriods
import com.example.jadwal.data.LibraryRepository
import com.example.jadwal.data.ProfileRepository
import com.example.jadwal.data.SettingsRepository
import com.example.jadwal.data.TimetableRepository
import com.example.jadwal.deeplink.DeeplinkParser
import com.example.jadwal.deeplink.Inbound
import com.example.jadwal.domain.DayKey
import com.example.jadwal.domain.DutySchedule
import com.example.jadwal.domain.Period
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.ui.components.FeedbackKind
import com.example.jadwal.update.ApkDownloader
import com.example.jadwal.update.PendingUpdateInstall
import com.example.jadwal.update.ApkInstaller
import com.example.jadwal.update.UpdateCheckResult
import com.example.jadwal.update.UpdateChecker
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val timetableRepository: TimetableRepository,
    private val settingsRepository: SettingsRepository,
    private val libraryRepository: LibraryRepository,
    private val profileRepository: ProfileRepository,
    private val updateChecker: UpdateChecker,
    private val apkDownloader: ApkDownloader,
    private val apkInstaller: ApkInstaller,
    private val nowProvider: () -> LocalTime = { LocalTime.now() },
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(weekDays = currentWeekDays(dateProvider())),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val _effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var timetable: Timetable? = null
    private var finishedPeriods: FinishedPeriods? = null
    private var dutySchedule = DutySchedule()
    private var followsToday = true
    private var expandedSummaryDate: LocalDate? = null
    private var expandedOffDayDate: LocalDate? = null
    private var lastClipboard: String? = null
    private var openedSetup = false
    private var updateCheckJob: Job? = null
    private val pendingInstall = PendingUpdateInstall(
        apkDownloader::resolveCompletedDownload, apkDownloader::acknowledge,
        apkInstaller::canInstall, apkInstaller::openInstallSettings, apkInstaller::install,
    )
    val installOffer = pendingInstall.offer

    init {
        recompute()

        viewModelScope.launch {
            timetableRepository.timetable.collect {
                timetable = it
                recompute(phase = HomePhase.Ready)
                if (it == null && !openedSetup) {
                    openedSetup = true
                    _effects.send(HomeEffect.OpenSetup)
                }
            }
        }
        viewModelScope.launch {
            timetableRepository.finishedPeriods.collect { marks ->
                if (marks.savedId != finishedPeriods?.savedId) expandedSummaryDate = null
                finishedPeriods = marks
                recompute()
            }
        }
        viewModelScope.launch {
            settingsRepository.dutySchedule.collect { schedule ->
                dutySchedule = schedule
                recompute()
            }
        }
        viewModelScope.launch {
            val result = try {
                updateChecker.check(force = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (result is UpdateCheckResult.Available) {
                _state.value = _state.value.copy(
                    update = UpdateState.Available(result.release.tagName),
                    availableRelease = result.release,
                )
                _effects.send(HomeEffect.ShowUpdate(result.release))
            }
        }

    }

    fun selectDay(index: Int) {
        if (index !in 0..6) return
        followsToday = currentWeekDays(dateProvider())[index].isToday
        _state.value = _state.value.copy(selectedIndex = index)
        recompute()
    }

    fun tick() = recompute()

    fun refreshPermissions(notificationsEnabled: Boolean, exactAlarmsEnabled: Boolean) {
        _state.value = _state.value.copy(
            notifMissing = !notificationsEnabled,
            exactAlarmMissing = !exactAlarmsEnabled,
        )
    }

    fun toggleFinished(periodNumber: Int) {
        val marks = finishedPeriods ?: return
        val today = dateProvider()
        val current = _state.value
        if (current.selectedDay?.date != today) return
        val period = current.dayPeriods.firstOrNull { it.periodNumber == periodNumber } ?: return
        if (period.statusAt(nowProvider()) == PeriodStatus.Finished) return

        viewModelScope.launch {
            try {
                timetableRepository.toggleFinished(today, marks.savedId, periodNumber)
            } catch (error: java.io.IOException) {
                _effects.send(HomeEffect.Message("Could not save the class status.", FeedbackKind.Error))
            }
        }
    }

    fun showAllDoneOverride() {
        expandedSummaryDate = dateProvider()
        recompute()
    }

    fun showOffDayPeriods() {
        expandedOffDayDate = _state.value.selectedDay?.date ?: dateProvider()
        recompute()
    }

    fun toggleTodayOffDuty() {
        val today = dateProvider()
        if (calendarKey(today) == "friday") return
        val wasOff = dutySchedule.isOffDuty(today)
        viewModelScope.launch {
            settingsRepository.toggleDayStatus(today, today)
            val message = if (wasOff) "Back on duty today." else "Marked today off. Alerts paused."
            _effects.send(HomeEffect.Message(message, FeedbackKind.Success))
        }
    }

    fun toggleDayOffDuty(date: LocalDate) {
        val today = dateProvider()
        viewModelScope.launch {
            settingsRepository.toggleDayStatus(date, today)
        }
    }

    fun toggleOffDate(date: LocalDate) {
        val today = dateProvider()
        viewModelScope.launch {
            settingsRepository.toggleOffDate(date, today)
        }
    }

    fun toggleWeeklyOffDay(day: DayKey) {
        val today = dateProvider()
        viewModelScope.launch {
            settingsRepository.toggleWeeklyOffDay(day, today)
        }
    }

    fun clearDutySchedule() {
        viewModelScope.launch {
            settingsRepository.clearDutySchedule()
        }
    }

    fun requestReplace() {
        viewModelScope.launch { _effects.send(HomeEffect.ConfirmReplace) }
    }

    fun replaceConfirmed() {
        viewModelScope.launch {
            openedSetup = true
            timetableRepository.clear()
            _effects.send(HomeEffect.OpenSetup)
        }
    }

    fun openEdit() {
        viewModelScope.launch { _effects.send(HomeEffect.OpenEdit) }
    }

    fun openMisc() {
        viewModelScope.launch { _effects.send(HomeEffect.OpenMisc) }
    }

    fun openTheme() {
        viewModelScope.launch { _effects.send(HomeEffect.OpenTheme) }
    }

    /** Manual check: a forced request bypasses the 24 h cooldown. */
    fun checkForUpdate() {
        if (updateCheckJob?.isActive == true) return
        updateCheckJob = viewModelScope.launch {
            _state.value = _state.value.copy(update = UpdateState.Checking)
            when (val result = updateChecker.check(force = true)) {
                is UpdateCheckResult.Available -> {
                    _state.value = _state.value.copy(
                        update = UpdateState.Available(result.release.tagName),
                        availableRelease = result.release,
                        updateBannerDismissed = false,
                    )
                    _effects.send(HomeEffect.ShowUpdate(result.release))
                }
                is UpdateCheckResult.UpToDate -> {
                    val version = result.release.currentVersion
                    _state.value = _state.value.copy(update = UpdateState.UpToDate(version))
                    _effects.send(
                        HomeEffect.Message(
                            "App is up to date (v$version)",
                            FeedbackKind.Success,
                        ),
                    )
                }
                UpdateCheckResult.Unreachable -> {
                    _state.value = _state.value.copy(update = UpdateState.Unreachable)
                    _effects.send(
                        HomeEffect.Message(
                            "Could not reach GitHub. Check your internet connection.",
                            FeedbackKind.Error,
                        ),
                    )
                }
                UpdateCheckResult.Cooldown -> _state.value =
                    _state.value.copy(update = UpdateState.Idle)
            }
        }
    }

    fun refreshDownloadedUpdate() = updateInstallOffer { pendingInstall.resume() }

    fun installDownloaded(id: Long) = updateInstallOffer { pendingInstall.confirm(id) }

    fun dismissDownloaded(id: Long) = updateInstallOffer {
        pendingInstall.dismiss(id)
        PendingUpdateInstall.Result.Idle
    }

    fun openAvailableUpdate() {
        val release = _state.value.availableRelease ?: return
        viewModelScope.launch { _effects.send(HomeEffect.ShowUpdate(release)) }
    }

    fun dismissUpdateBanner() {
        _state.value = _state.value.copy(updateBannerDismissed = true)
    }

    private fun updateInstallOffer(action: suspend () -> PendingUpdateInstall.Result) {
        viewModelScope.launch {
            val result = try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                PendingUpdateInstall.Result.Failed
            }
            when (result) {
                PendingUpdateInstall.Result.Failed -> _effects.send(
                    HomeEffect.Message("Could not open the downloaded update. Please try again.", FeedbackKind.Error),
                )
                PendingUpdateInstall.Result.Launched -> _effects.send(
                    HomeEffect.Message("Installer launched.", FeedbackKind.Success),
                )
                else -> Unit
            }
        }
    }

    fun onClipboardText(text: String?) {
        if (text == null || !com.example.jadwal.domain.ImportLimits.accepts(text)) return
        val raw = text.trim()
        if (raw.isEmpty() || raw == com.example.jadwal.ui.setup.TIMETABLE_PROMPT || raw == lastClipboard) return
        lastClipboard = raw
        viewModelScope.launch {
            if (settingsRepository.isClipboardDismissed(raw)) return@launch
            when (val inbound = DeeplinkParser.parse(raw)) {
                is Inbound.Profile -> _state.value = _state.value.copy(
                    clipboardOffer = ClipboardOffer.Profile(inbound.profile, raw),
                )
                is Inbound.Timetable -> _state.value = _state.value.copy(
                    clipboardOffer = ClipboardOffer.Timetable(inbound.timetable, raw),
                )
                null -> Unit
            }
        }
    }

    fun dismissClipboardOffer() {
        val raw = _state.value.clipboardOffer?.raw ?: return
        _state.value = _state.value.copy(clipboardOffer = null)
        viewModelScope.launch { settingsRepository.markClipboardDismissed(raw) }
    }

    fun acceptClipboardProfile() {
        val offer = _state.value.clipboardOffer as? ClipboardOffer.Profile ?: return
        _state.value = _state.value.copy(clipboardOffer = null)
        viewModelScope.launch {
            settingsRepository.markClipboardDismissed(offer.raw)
            importProfile(offer.profile)
        }
    }

    fun requestClipboardTimetableImport() {
        val offer = _state.value.clipboardOffer as? ClipboardOffer.Timetable ?: return
        viewModelScope.launch {
            _effects.send(HomeEffect.ConfirmClipboardTimetable(offer.timetable.teacher))
        }
    }

    fun confirmClipboardTimetable() {
        val offer = _state.value.clipboardOffer as? ClipboardOffer.Timetable ?: return
        _state.value = _state.value.copy(clipboardOffer = null)
        viewModelScope.launch {
            settingsRepository.markClipboardDismissed(offer.raw)
            activate(offer.timetable)
            _effects.send(
                HomeEffect.Message(
                    "Imported timetable for ${offer.timetable.teacher}",
                    FeedbackKind.Success,
                ),
            )
        }
    }

    fun importProfile(profile: TimingProfile) {
        viewModelScope.launch {
            val imported = profileRepository.import(profile)
            _effects.send(
                HomeEffect.Message(
                    "Added \"${imported.name}\" to saved profiles! " +
                        "Manage it in Misc > Period Timings.",
                    FeedbackKind.Success,
                ),
            )
        }
    }

    private suspend fun activate(timetable: Timetable) {
        libraryRepository.activate("${timetable.teacher}'s Timetable", timetable)
    }

    private fun recompute(phase: HomePhase = _state.value.phase) {
        val today = dateProvider()
        val days = currentWeekDays(today).map { day ->
            val dk = DayKey.fromKey(day.key)
            day.copy(
                isOffDuty = dutySchedule.isOffDuty(day.date),
                isWeeklyOff = dk != null && dutySchedule.isWeeklyOff(dk),
            )
        }
        val snapshot = timetable
        if (expandedSummaryDate != today) expandedSummaryDate = null
        val selectedIndex = if (followsToday) days.indexOfFirst { it.isToday } else _state.value.selectedIndex
        val selected = days.getOrNull(selectedIndex)
        if (selected?.isOffDuty != true && expandedOffDayDate == selected?.date) {
            expandedOffDayDate = null
        }
        val dayKey = selected?.key?.let(DayKey::fromKey)
        val dayPeriods = dayKey?.let { snapshot?.periods(it).orEmpty() }
            ?.sortedWith(compareBy({ it.start.minutes }, Period::periodNumber))
            .orEmpty()
        val allDayPeriods = snapshot?.let { tt ->
            days.associate { day ->
                val dk = DayKey.fromKey(day.key)
                val list = dk?.let { tt.periods(it) }.orEmpty()
                    .sortedWith(compareBy({ it.start.minutes }, Period::periodNumber))
                day.key to list
            }
        }.orEmpty()
        val todayKey = calendarKey(today)
        val todayDayKey = DayKey.fromKey(todayKey)
        val isTodayRestDay = todayKey == "friday"
        val isTodayOffDuty = !isTodayRestDay && dutySchedule.isOffDuty(today)
        val todayPeriods = todayDayKey?.let { snapshot?.periods(it).orEmpty() }
            ?.sortedWith(compareBy({ it.start.minutes }, Period::periodNumber))
            .orEmpty()
        val now = nowProvider()

        _state.value = _state.value.copy(
            phase = phase,
            teacher = snapshot?.teacher.orEmpty(),
            weekDays = days,
            weekRangeLabel = weekRangeLabel(days),
            dayPeriods = dayPeriods,
            allDayPeriods = allDayPeriods,
            selectedIndex = selectedIndex,
            isTodayOffDuty = isTodayOffDuty,
            isTodayRestDay = isTodayRestDay,
            dutySchedule = dutySchedule,
            showAllDoneOverride = expandedSummaryDate == today,
            showOffDayPeriods = selected != null && expandedOffDayDate == selected.date,
            overrides = if (todayDayKey == null) emptyMap() else {
                mapOf(todayDayKey to finishedPeriods?.on(today).orEmpty())
            },
            statusText = homeStatusText(
                todayKey = todayDayKey,
                todayPeriods = todayPeriods,
                now = now,
                isRestDay = isTodayRestDay,
                isOffDuty = isTodayOffDuty,
            ),
            now = now,
        )
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(
                        timetableRepository = container.timetableRepository,
                        settingsRepository = container.settingsRepository,
                        libraryRepository = container.libraryRepository,
                        profileRepository = container.profileRepository,
                        updateChecker = container.updateChecker,
                        apkDownloader = container.apkDownloader,
                        apkInstaller = container.apkInstaller,
                    ) as T
            }
    }
}
