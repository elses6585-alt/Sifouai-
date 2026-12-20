package com.example.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Conversation
import com.example.domain.usecase.ManageConversationsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryUiState(
    val searchQuery: String = "",
    val conversations: List<Conversation> = emptyList(),
    val totalCount: Int = 0,
)

class HistoryViewModel(
    private val manageConversations: ManageConversationsUseCase,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")

    val uiState: StateFlow<HistoryUiState> = combine(
        manageConversations.observeConversations(),
        _searchQuery,
    ) { allConversations, query ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            allConversations
        } else {
            allConversations.filter { conv ->
                conv.title.contains(trimmed, ignoreCase = true) ||
                    conv.lastMessagePreview.contains(trimmed, ignoreCase = true)
            }
        }
        HistoryUiState(
            searchQuery = query,
            conversations = filtered,
            totalCount = allConversations.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState(),
    )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            manageConversations.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            manageConversations.deleteConversation(conversationId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            manageConversations.clearAllHistory()
        }
    }

    companion object {
        fun factory(manageConversations: ManageConversationsUseCase): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HistoryViewModel(manageConversations) as T
            }
    }
}
