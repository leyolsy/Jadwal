package com.example.jadwal.data

import com.example.jadwal.domain.TimetableValidator
import com.example.jadwal.domain.ValidationResult
import com.example.jadwal.domain.ImportLimits
import com.example.jadwal.domain.BellSchedule
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.domain.Timetable
import com.example.jadwal.domain.TimingProfile
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * The library writes: activate an imported schedule in one transaction, snapshot
 * the live timetable, or run the CRUD the saved-timetables screen needs.
 */
class LibraryRepository(
    private val store: LibraryStore,
    private val timetableRepository: TimetableRepository,
    scope: CoroutineScope,
    private val clock: () -> LocalDateTime = { LocalDateTime.now() },
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
) {
    private val _entries = MutableStateFlow<List<SavedTimetable>>(emptyList())
    val entries: StateFlow<List<SavedTimetable>> = _entries.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    init {
        store.library.onEach { _entries.value = it }.launchIn(scope)
        store.activeId.onEach { _activeId.value = it }.launchIn(scope)
    }

    /** Home's import path: new entry, active, live timetable, effects. */
    suspend fun activate(name: String, timetable: Timetable): SavedTimetable {
        val entry = entry(name, timetable)
        store.activate(entry)
        timetableRepository.notifyTimetableWritten(timetable)
        return entry
    }

    suspend fun saveOnly(name: String, timetable: Timetable): SavedTimetable {
        val entry = entry(name, timetable)
        store.upsert(entry)
        return entry
    }

    suspend fun load(): List<SavedTimetable> {
        val entries = store.read().entries
        _entries.value = entries
        return entries
    }

    suspend fun activate(entry: SavedTimetable) {
        store.activate(entry)
        timetableRepository.notifyTimetableWritten(entry.data)
    }

    /** Snapshots the live timetable; null when nothing is stored. */
    suspend fun saveCurrent(name: String): SavedTimetable? {
        val timetable = timetableRepository.timetable.value ?: return null
        val entry = entry(name, timetable)
        store.upsert(entry)
        return entry
    }

    suspend fun importFile(name: String, raw: String): ImportResult {
        if (!ImportLimits.accepts(raw)) return ImportResult.Invalid(ImportLimits.TOO_LARGE)
        val timetable = when (val result = TimetableValidator.validate(raw)) {
            is ValidationResult.Success -> result.timetable
            is ValidationResult.Failure -> return ImportResult.Invalid(result.message)
        }
        val base = name.trim()
            .replace(Regex("\\.(jadwal|json)$", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .trim()
        val entry = entry(base.ifEmpty { "${timetable.teacher} Timetable" }, timetable)
        store.upsert(entry)
        return ImportResult.Imported(entry)
    }

    suspend fun rename(id: String, name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val existing = store.read().entries.firstOrNull { it.id == id } ?: return false
        store.upsert(existing.copy(name = trimmed, updatedAt = clock()))
        return true
    }

    suspend fun duplicate(entry: SavedTimetable): SavedTimetable {
        val now = clock()
        val copy = entry.copy(
            id = idProvider(),
            name = "${entry.name} (Copy)",
            createdAt = now,
            updatedAt = now,
        )
        store.upsert(copy)
        return copy
    }

    suspend fun delete(id: String): DeleteResult {
        val entries = store.read().entries
        if (entries.none { it.id == id }) return DeleteResult.NotFound
        if (id == store.activeId.first() && entries.size > 1) {
            return DeleteResult.ActiveProtected
        }
        store.delete(id)
        return DeleteResult.Deleted
    }

    /** `[^a-zA-Z0-9_-] -> _`, all-underscore/empty -> `Jadwal`, `.jadwal` suffix. */
    fun exportFileName(entry: SavedTimetable): String {
        val raw = entry.name.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val sanitized = if (raw.replace("_", "").isEmpty()) "Jadwal" else raw
        return "${sanitized}_Timetable.jadwal"
    }

    private fun entry(name: String, timetable: Timetable): SavedTimetable {
        val now = clock()
        return SavedTimetable(
            id = idProvider(),
            name = name.trim().ifEmpty { "${timetable.teacher}'s Timetable" },
            createdAt = now,
            updatedAt = now,
            data = timetable,
        )
    }

    sealed interface ImportResult {
        data class Imported(val entry: SavedTimetable) : ImportResult
        data class Invalid(val message: String) : ImportResult
    }

    sealed interface DeleteResult {
        data object Deleted : DeleteResult
        data object ActiveProtected : DeleteResult
        data object NotFound : DeleteResult
    }
}

/** Named timing profiles, their active id, and the atomic apply operation. */
class ProfileRepository(
    private val store: ProfileStore,
    private val timetableRepository: TimetableRepository,
    scope: CoroutineScope,
) {
    private val _profiles = MutableStateFlow<List<TimingProfile>>(emptyList())
    val profiles: StateFlow<List<TimingProfile>> = _profiles.asStateFlow()

    private val _activeId = MutableStateFlow<String?>(null)
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    init {
        store.profiles.onEach { _profiles.value = it }.launchIn(scope)
        store.activeId.onEach { _activeId.value = it }.launchIn(scope)
    }

    /** Import with the source's case-insensitive name disambiguation. */
    suspend fun import(profile: TimingProfile): TimingProfile {
        val existing = store.read().entries
        val base = profile.name.trim().ifEmpty { "Schedule" }
        var candidate = base
        var suffix = 1
        while (existing.any { it.name.equals(candidate, ignoreCase = true) }) {
            candidate = "$base ($suffix)"
            suffix++
        }
        val imported = profile.copy(id = UUID.randomUUID().toString(), name = candidate)
        store.upsert(imported)
        return imported
    }

    /**
     * Returns the stored profiles, seeding and persisting the default profile on
     * the first read (the source's side-effecting read, made explicit).
     */
    suspend fun load(periodCount: Int, timetable: Timetable?): List<TimingProfile> {
        val stored = store.read().entries
        if (stored.isNotEmpty()) {
            _profiles.value = stored
            return stored
        }

        val count = periodCount.coerceIn(1, 15)
        val seed = TimingProfile.defaultProfile(count, timetable)
        store.saveProfilesAndCount(listOf(seed), count)
        store.setActiveId(seed.id)
        _profiles.value = listOf(seed)
        _activeId.value = seed.id
        return listOf(seed)
    }

    suspend fun saveProfiles(profiles: List<TimingProfile>, count: Int) {
        requireValidTimes(profiles)
        store.saveProfilesAndCount(profiles, count)
        _profiles.value = profiles
    }

    suspend fun saveProfile(profile: TimingProfile) {
        requireValidTimes(listOf(profile))
        store.upsert(profile)
    }

    suspend fun rename(id: String, name: String): TimingProfile? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = store.read().entries.firstOrNull { it.id == id } ?: return null
        val updated = existing.copy(name = trimmed)
        store.upsert(updated)
        return updated
    }

    suspend fun duplicate(profile: TimingProfile): TimingProfile {
        requireValidTimes(listOf(profile))
        val copy = profile.copy(
            id = UUID.randomUUID().toString(),
            name = "${profile.name} (Copy)",
        )
        store.upsert(copy)
        return copy
    }

    suspend fun delete(id: String): DeleteResult {
        val entries = store.read().entries
        if (entries.none { it.id == id }) return DeleteResult.NotFound
        if (entries.size <= 1) return DeleteResult.LastProfile

        store.delete(id)
        return DeleteResult.Deleted
    }

    /** Adds period `currentCount + 1` to every profile, capped at 15. */
    fun addPeriodSlot(
        profiles: List<TimingProfile>,
        currentCount: Int,
    ): SlotUpdate {
        if (currentCount >= MAX_PERIODS) {
            return SlotUpdate(profiles, currentCount, atMax = true)
        }
        val nextCount = currentCount + 1
        val slot = BellSchedule.defaultTimingForPeriod(nextCount)
        val updated = profiles.map { profile ->
            if (profile.slots.containsKey(nextCount)) {
                profile
            } else {
                profile.copy(slots = profile.slots + (nextCount to slot))
            }
        }
        return SlotUpdate(updated, nextCount)
    }

    /** Drops the last period from every profile, refusing at one. */
    fun removeLastPeriodSlot(
        profiles: List<TimingProfile>,
        currentCount: Int,
    ): SlotUpdate {
        if (currentCount <= MIN_PERIODS) {
            return SlotUpdate(profiles, currentCount, atMin = true)
        }
        val nextCount = currentCount - 1
        val updated = profiles.map { profile ->
            profile.copy(slots = profile.slots - currentCount)
        }
        return SlotUpdate(updated, nextCount)
    }

    /**
     * Rewrites start/end for every timetable period the profile defines, on all
     * six days, then publishes the timetable and runs the effects. Timetable,
     * active id and profiles commit in one store transaction.
     */
    suspend fun apply(
        profile: TimingProfile,
        allProfiles: List<TimingProfile>,
        count: Int = timetableRepository.periodCount.value,
    ): ApplyResult {
        requireValidTimes(allProfiles)
        val live = timetableRepository.timetable.value ?: return ApplyResult.NoTimetable
        val updatedDays = live.days.mapValues { (_, periods) ->
            periods.map { period ->
                val slot = profile.slots[period.periodNumber]
                    ?: if (period.periodNumber in 1..count) profile.timingFor(period.periodNumber)
                    else return@map period
                period.copy(start = slot.start, end = slot.end)
            }
        }
        val updated = live.copy(days = updatedDays)

        store.applyProfile(updated, profile.id, allProfiles, count)
        _profiles.value = allProfiles
        _activeId.value = profile.id
        timetableRepository.notifyTimetableWritten(updated)
        return ApplyResult.Applied(updated)
    }

    private fun requireValidTimes(profiles: List<TimingProfile>) {
        for (profile in profiles) {
            for ((number, slot) in profile.slots) {
                require(slot.start.minutes < slot.end.minutes) {
                    "${profile.name}: period $number must end after it starts."
                }
            }
        }
    }

    data class SlotUpdate(
        val profiles: List<TimingProfile>,
        val periodCount: Int,
        val atMax: Boolean = false,
        val atMin: Boolean = false,
    )

    sealed interface DeleteResult {
        data object Deleted : DeleteResult
        data object LastProfile : DeleteResult
        data object NotFound : DeleteResult
    }

    sealed interface ApplyResult {
        data class Applied(val timetable: Timetable) : ApplyResult
        data object NoTimetable : ApplyResult
    }

    private companion object {
        const val MIN_PERIODS = 1
        const val MAX_PERIODS = 15
    }
}
