package com.example.jadwal.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.jadwal.boot.AppContainer
import com.example.jadwal.data.LibraryRepository
import com.example.jadwal.data.LibraryRepository.DeleteResult
import com.example.jadwal.data.LibraryRepository.ImportResult
import com.example.jadwal.data.ShareService
import com.example.jadwal.domain.SavedTimetable
import com.example.jadwal.ui.components.FeedbackKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SavedTimetablesViewModel(
    private val libraryRepository: LibraryRepository,
    private val shareService: ShareService,
) : ViewModel() {

    private val _state = MutableStateFlow(SavedTimetablesUiState())
    val state: StateFlow<SavedTimetablesUiState> = _state.asStateFlow()

    private val _effects = Channel<SavedTimetablesEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        write("Could not load saved timetables.") { libraryRepository.load() }
        viewModelScope.launch {
            libraryRepository.entries.collect { entries ->
                _state.update { it.copy(entries = entries, loading = false) }
            }
        }
        viewModelScope.launch {
            libraryRepository.activeId.collect { id ->
                _state.update { it.copy(activeId = id) }
            }
        }
    }

    fun importFile(name: String, raw: String) {
        write("Could not import the timetable.") {
            when (val result = libraryRepository.importFile(name, raw)) {
                is ImportResult.Imported -> message("Imported \"${result.entry.name}\" to library!")
                is ImportResult.Invalid -> message(result.message, FeedbackKind.Error)
            }
        }
    }

    fun saveCurrent(name: String) {
        write("Could not save the current timetable.") {
            val entry = libraryRepository.saveCurrent(name)
            if (entry == null) {
                message("No active timetable found to save.", FeedbackKind.Error)
            } else {
                message("Saved \"${entry.name}\" to library")
            }
        }
    }

    fun activate(entry: SavedTimetable) {
        if (entry.id == _state.value.activeId) return
        write("Could not activate timetable.") {
            libraryRepository.activate(entry)
            _state.update { it.copy(activeId = entry.id) }
            message("Activated \"${entry.name}\" schedule")
        }
    }

    fun rename(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        write("Could not rename the timetable.") {
            if (libraryRepository.rename(id, trimmed)) message("Renamed to \"$trimmed\"")
        }
    }

    fun duplicate(entry: SavedTimetable) {
        write("Could not duplicate the timetable.") {
            libraryRepository.duplicate(entry)
            message("Duplicated \"${entry.name}\"")
        }
    }

    fun delete(entry: SavedTimetable) {
        write("Could not delete the timetable.") {
            when (libraryRepository.delete(entry.id)) {
                DeleteResult.Deleted -> message("Deleted \"${entry.name}\"")
                DeleteResult.ActiveProtected -> message(
                    "Cannot delete the active timetable. Activate another first.",
                    FeedbackKind.Error,
                )
                DeleteResult.NotFound -> message("Timetable no longer exists.", FeedbackKind.Error)
            }
        }
    }

    fun share(entry: SavedTimetable) {
        val fileName = libraryRepository.exportFileName(entry)
        val shared = shareService.shareFile(
            fileName = fileName,
            content = entry.toFileContent(),
            title = "Share \"${entry.name}\"",
        )
        if (!shared) {
            _effects.trySend(
                SavedTimetablesEffect.Message(
                    "Unable to open system share sheet",
                    FeedbackKind.Error,
                ),
            )
        }
    }

    fun saveToDownloads(entry: SavedTimetable) {
        val fileName = libraryRepository.exportFileName(entry)
        write("Could not save the timetable file.") {
            val destination = shareService.saveToDownloads(fileName, entry.toFileContent())
            if (destination != null) message("Saved to $destination")
            else message("Could not save the timetable file.", FeedbackKind.Error)
        }
    }

    private fun message(text: String, kind: FeedbackKind = FeedbackKind.Success) {
        _effects.trySend(SavedTimetablesEffect.Message(text, kind))
    }

    private fun write(failure: String, action: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message(failure, FeedbackKind.Error)
            } finally {
                _state.update { it.copy(busy = false, loading = false) }
            }
        }
    }

    fun exportFileName(entry: SavedTimetable): String =
        libraryRepository.exportFileName(entry)

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SavedTimetablesViewModel(
                        libraryRepository = container.libraryRepository,
                        shareService = container.shareService,
                    ) as T
            }
    }
}
