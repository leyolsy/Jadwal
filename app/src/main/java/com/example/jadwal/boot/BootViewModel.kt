package com.example.jadwal.boot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Holds the splash until the stores have been read on IO. A failure is a visible
 * state with a retry, never a crash and never a blocking read on the main thread.
 */
class BootViewModel(
    private val loader: suspend () -> BootSnapshot,
    private val onReady: (Boolean) -> Unit = {},
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _state = MutableStateFlow<BootState>(BootState.Loading)
    val state: StateFlow<BootState> = _state.asStateFlow()

    init {
        start()
    }

    fun retry() {
        if (_state.value is BootState.Failed) start()
    }

    private fun start() {
        _state.value = BootState.Loading
        viewModelScope.launch {
            try {
                val snapshot = withContext(ioDispatcher) { loader() }
                _state.value = BootState.Ready(snapshot.settings, snapshot.startOnHome)
                onReady(snapshot.startOnHome)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (throwable: Throwable) {
                _state.value = BootState.Failed(
                    throwable.message?.takeIf { it.isNotBlank() } ?: FALLBACK_ERROR,
                )
            }
        }
    }

    companion object {
        private const val FALLBACK_ERROR = "Could not start Jadwal"

        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    BootViewModel(container::loadBoot, container::onReady) as T
            }
    }
}
