package de.tiktak.cookbook.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.tiktak.cookbook.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val serverUrl: String = "",
    val apiKey: String = "",
    val keepScreenOn: Boolean = true,
    val saved: Boolean = false,
) {
    val canSave: Boolean get() = serverUrl.isNotBlank() && apiKey.isNotBlank()
}

class SettingsViewModel(private val settings: SettingsRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val current = settings.settings.first()
            mutableState.update {
                it.copy(serverUrl = current.serverUrl, apiKey = current.apiKey, keepScreenOn = current.keepScreenOn)
            }
        }
    }

    fun changeServerUrl(value: String) = mutableState.update { it.copy(serverUrl = value, saved = false) }

    fun changeApiKey(value: String) = mutableState.update { it.copy(apiKey = value, saved = false) }

    fun changeKeepScreenOn(value: Boolean) = mutableState.update { it.copy(keepScreenOn = value, saved = false) }

    fun save() {
        val current = state.value
        if (!current.canSave) return
        viewModelScope.launch {
            settings.saveConnection(current.serverUrl, current.apiKey)
            settings.setKeepScreenOn(current.keepScreenOn)
            mutableState.update { it.copy(saved = true) }
        }
    }
}
