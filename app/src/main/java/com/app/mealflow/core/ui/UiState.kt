package com.app.mealflow.core.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val error: Throwable) : UiState<Nothing>
}

/** One small ViewModel for every "load something and show it" screen: loading, success and error states for free. */
class LoadViewModel<T>(private val loader: suspend () -> T) : ViewModel() {
    private val _state = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state: StateFlow<UiState<T>> = _state.asStateFlow()

    init { load() }

    /** Keeps showing the previous data while refreshing, so lists do not flicker. */
    fun load() {
        viewModelScope.launch {
            if (_state.value is UiState.Error) _state.value = UiState.Loading
            try {
                _state.value = UiState.Success(loader())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState.Error(e)
            }
        }
    }
}

/** The key must be unique per screen (and per id for detail screens) so each gets its own state. */
@Composable
fun <T> rememberLoader(key: String, loader: suspend () -> T): LoadViewModel<T> =
    viewModel(key = key, factory = viewModelFactory { initializer { LoadViewModel(loader) } })
