package com.example.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AiModelOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode
import com.example.domain.repository.SettingsRepository
import com.example.domain.usecase.ManageConversationsUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val conversationCount: Int = 0,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val manageConversations: ManageConversationsUseCase,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        manageConversations.observeConversations(),
    ) { settings, conversations ->
        SettingsUiState(
            settings = settings,
            conversationCount = conversations.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setSelectedModel(model: AiModelOption) {
        viewModelScope.launch { settingsRepository.setSelectedModel(model) }
    }

    fun setCustomInstructions(instructions: String) {
        viewModelScope.launch { settingsRepository.setCustomInstructions(instructions) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { manageConversations.clearAllHistory() }
    }

    companion object {
        fun factory(
            settingsRepository: SettingsRepository,
            manageConversations: ManageConversationsUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(settingsRepository, manageConversations) as T
        }
    }
}
