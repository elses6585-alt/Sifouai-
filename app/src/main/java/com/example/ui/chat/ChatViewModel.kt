package com.example.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AiModelOption
import com.example.domain.model.AppSettings
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.StreamChunk
import com.example.domain.repository.SettingsRepository
import com.example.domain.usecase.ManageConversationsUseCase
import com.example.domain.usecase.StreamChatReplyUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val activeConversationId: String? = null,
    val activeConversationTitle: String? = null,
    val inputText: String = "",
    val isGenerating: Boolean = false,
    val streamingMessage: ChatMessage? = null,
    val settings: AppSettings = AppSettings(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val manageConversations: ManageConversationsUseCase,
    private val streamChatReply: StreamChatReplyUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val conversations: StateFlow<List<Conversation>> = manageConversations.observeConversations()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val persistedMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else manageConversations.observeMessages(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private var activeGenerationJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            conversations.collect { list ->
                val currentId = _activeConversationId.value
                if (currentId != null) {
                    val match = list.firstOrNull { it.id == currentId }
                    if (match == null && !_uiState.value.isGenerating) {
                        // Active conversation was deleted elsewhere (e.g., History or Settings Clear)
                        _activeConversationId.value = null
                        _uiState.update {
                            it.copy(activeConversationId = null, activeConversationTitle = null)
                        }
                    } else if (match != null) {
                        _uiState.update { it.copy(activeConversationTitle = match.title) }
                    }
                }
            }
        }
    }

    fun onInputTextChanged(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun startNewChat() {
        stopGeneration(persistPartial = true)
        _activeConversationId.value = null
        _uiState.update {
            it.copy(
                activeConversationId = null,
                activeConversationTitle = null,
                inputText = "",
                isGenerating = false,
                streamingMessage = null,
            )
        }
    }

    fun selectConversation(conversationId: String) {
        if (conversationId == _activeConversationId.value) return
        stopGeneration(persistPartial = true)
        _activeConversationId.value = conversationId
        val title = conversations.value.firstOrNull { it.id == conversationId }?.title
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                activeConversationTitle = title,
                streamingMessage = null,
                isGenerating = false,
            )
        }
    }

    fun selectModel(model: AiModelOption) {
        viewModelScope.launch {
            settingsRepository.setSelectedModel(model)
        }
    }

    fun sendMessage(overrideText: String? = null) {
        val rawPrompt = (overrideText ?: _uiState.value.inputText).trim()
        if (rawPrompt.isEmpty() || _uiState.value.isGenerating) return

        val settings = _uiState.value.settings
        _uiState.update { it.copy(inputText = "") }

        activeGenerationJob = viewModelScope.launch {
            var conversationId = _activeConversationId.value
            val existingHistory = if (conversationId != null) {
                manageConversations.getMessages(conversationId)
            } else {
                emptyList()
            }

            if (conversationId == null) {
                val created = manageConversations.createConversation(
                    firstPrompt = rawPrompt,
                    modelId = settings.selectedModel.modelId,
                )
                conversationId = created.id
                _activeConversationId.value = conversationId
                _uiState.update {
                    it.copy(
                        activeConversationId = conversationId,
                        activeConversationTitle = created.title,
                    )
                }
            }

            val userMessage = manageConversations.createUserMessage(conversationId, rawPrompt)
            manageConversations.saveMessage(userMessage)
            manageConversations.touchConversation(conversationId, settings.selectedModel.modelId)

            streamIntoConversation(
                conversationId = conversationId,
                history = existingHistory,
                userPrompt = rawPrompt,
                model = settings.selectedModel,
                customInstructions = settings.customInstructions,
            )
        }
    }

    fun regenerateLastAssistantMessage() {
        val conversationId = _activeConversationId.value ?: return
        if (_uiState.value.isGenerating) return

        activeGenerationJob = viewModelScope.launch {
            val allMessages = manageConversations.getMessages(conversationId)
            if (allMessages.isEmpty()) return@launch

            val lastUserIndex = allMessages.indexOfLast { it.role == MessageRole.USER }
            if (lastUserIndex == -1) return@launch

            val lastUserMsg = allMessages[lastUserIndex]
            val historyBeforeUser = allMessages.take(lastUserIndex)

            // Remove trailing assistant messages after the last user turn before regenerating
            for (i in allMessages.lastIndex downTo lastUserIndex + 1) {
                manageConversations.deleteMessage(allMessages[i].id)
            }

            val settings = _uiState.value.settings
            streamIntoConversation(
                conversationId = conversationId,
                history = historyBeforeUser,
                userPrompt = lastUserMsg.content,
                model = settings.selectedModel,
                customInstructions = settings.customInstructions,
            )
        }
    }

    fun retryMessage(failedMessage: ChatMessage) {
        if (_uiState.value.isGenerating) return
        val conversationId = failedMessage.conversationId
        activeGenerationJob = viewModelScope.launch {
            val allMessages = manageConversations.getMessages(conversationId)
            val failedIdx = allMessages.indexOfFirst { it.id == failedMessage.id }
            val priorUserIdx = if (failedIdx > 0) {
                (failedIdx - 1 downTo 0).firstOrNull { allMessages[it].role == MessageRole.USER } ?: -1
            } else {
                allMessages.indexOfLast { it.role == MessageRole.USER }
            }
            if (priorUserIdx == -1) return@launch

            val userMsg = allMessages[priorUserIdx]
            val historyBeforeUser = allMessages.take(priorUserIdx)
            manageConversations.deleteMessage(failedMessage.id)

            val settings = _uiState.value.settings
            streamIntoConversation(
                conversationId = conversationId,
                history = historyBeforeUser,
                userPrompt = userMsg.content,
                model = settings.selectedModel,
                customInstructions = settings.customInstructions,
            )
        }
    }

    fun stopGeneration(persistPartial: Boolean = true) {
        val job = activeGenerationJob ?: return
        val partial = _uiState.value.streamingMessage
        activeGenerationJob = null
        job.cancel()

        _uiState.update { it.copy(isGenerating = false, streamingMessage = null) }

        if (persistPartial && partial != null && partial.content.isNotBlank()) {
            viewModelScope.launch {
                val stoppedMessage = partial.copy(status = MessageStatus.STOPPED)
                manageConversations.saveMessage(stoppedMessage)
                manageConversations.touchConversation(
                    partial.conversationId,
                    partial.modelId ?: _uiState.value.settings.selectedModel.modelId,
                )
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            manageConversations.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            manageConversations.deleteConversation(conversationId)
        }
    }

    private suspend fun streamIntoConversation(
        conversationId: String,
        history: List<ChatMessage>,
        userPrompt: String,
        model: AiModelOption,
        customInstructions: String,
    ) {
        var placeholder = manageConversations.createAssistantPlaceholder(
            conversationId = conversationId,
            modelId = model.modelId,
        )
        _uiState.update { it.copy(isGenerating = true, streamingMessage = placeholder) }

        val buffer = StringBuilder()
        var resolvedModelId = model.modelId
        var finalized = false
        var lastEmitAtMs = 0L

        try {
            streamChatReply(
                history = history,
                userPrompt = userPrompt,
                model = model,
                systemInstructions = customInstructions,
            ).collect { chunk ->
                when (chunk) {
                    is StreamChunk.Delta -> {
                        buffer.append(chunk.text)
                        resolvedModelId = chunk.modelId
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastEmitAtMs >= 60L || lastEmitAtMs == 0L) {
                            lastEmitAtMs = now
                            placeholder = placeholder.copy(
                                content = buffer.toString(),
                                status = MessageStatus.STREAMING,
                                modelId = resolvedModelId,
                            )
                            _uiState.update { it.copy(streamingMessage = placeholder) }
                        }
                    }
                    is StreamChunk.Completed -> {
                        resolvedModelId = chunk.modelId
                        val completedMessage = placeholder.copy(
                            content = chunk.fullText,
                            status = MessageStatus.COMPLETED,
                            modelId = resolvedModelId,
                        )
                        manageConversations.saveMessage(completedMessage)
                        manageConversations.touchConversation(conversationId, resolvedModelId)
                        finalized = true
                        _uiState.update {
                            it.copy(isGenerating = false, streamingMessage = null)
                        }
                    }
                    is StreamChunk.Failed -> {
                        val errorMessage = placeholder.copy(
                            content = buffer.toString(),
                            status = MessageStatus.ERROR,
                            errorType = chunk.errorType,
                            errorDetail = chunk.technicalDetail,
                            modelId = resolvedModelId,
                        )
                        manageConversations.saveMessage(errorMessage)
                        manageConversations.touchConversation(conversationId, resolvedModelId)
                        finalized = true
                        _uiState.update {
                            it.copy(isGenerating = false, streamingMessage = null)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            val errorMessage = placeholder.copy(
                content = buffer.toString(),
                status = MessageStatus.ERROR,
                errorType = com.example.domain.model.ChatErrorType.UNKNOWN,
                errorDetail = t.localizedMessage?.take(160),
                modelId = resolvedModelId,
            )
            manageConversations.saveMessage(errorMessage)
            manageConversations.touchConversation(conversationId, resolvedModelId)
            finalized = true
            _uiState.update {
                it.copy(isGenerating = false, streamingMessage = null)
            }
        } finally {
            if (!finalized) {
                activeGenerationJob = null
                _uiState.update {
                    it.copy(isGenerating = false, streamingMessage = null)
                }
            } else {
                activeGenerationJob = null
            }
        }
    }

    companion object {
        fun factory(
            manageConversations: ManageConversationsUseCase,
            streamChatReply: StreamChatReplyUseCase,
            settingsRepository: SettingsRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ChatViewModel(manageConversations, streamChatReply, settingsRepository) as T
        }
    }
}
