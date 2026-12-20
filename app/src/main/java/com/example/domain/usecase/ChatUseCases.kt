package com.example.domain.usecase

import com.example.domain.model.AiModelOption
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.StreamChunk
import com.example.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ManageConversationsUseCase(private val chatRepository: ChatRepository) {
    fun observeConversations(): Flow<List<Conversation>> = chatRepository.observeConversations()

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        chatRepository.observeMessages(conversationId)

    suspend fun getConversation(conversationId: String): Conversation? =
        chatRepository.getConversation(conversationId)

    suspend fun getMessages(conversationId: String): List<ChatMessage> =
        chatRepository.getMessages(conversationId)

    suspend fun createConversation(firstPrompt: String, modelId: String): Conversation {
        val cleanTitle = deriveConversationTitle(firstPrompt)
        return chatRepository.createConversation(cleanTitle, modelId)
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            chatRepository.renameConversation(conversationId, trimmed)
        }
    }

    suspend fun deleteConversation(conversationId: String) =
        chatRepository.deleteConversation(conversationId)

    suspend fun clearAllHistory() = chatRepository.clearAllHistory()

    suspend fun saveMessage(message: ChatMessage) = chatRepository.saveMessage(message)

    suspend fun deleteMessage(messageId: String) = chatRepository.deleteMessage(messageId)

    suspend fun touchConversation(conversationId: String, modelId: String) =
        chatRepository.updateConversationTimestamp(conversationId, modelId)

    fun createUserMessage(conversationId: String, text: String): ChatMessage = ChatMessage(
        id = UUID.randomUUID().toString(),
        conversationId = conversationId,
        role = MessageRole.USER,
        content = text.trim(),
        timestamp = System.currentTimeMillis(),
        status = MessageStatus.COMPLETED,
    )

    fun createAssistantPlaceholder(conversationId: String, modelId: String): ChatMessage = ChatMessage(
        id = UUID.randomUUID().toString(),
        conversationId = conversationId,
        role = MessageRole.ASSISTANT,
        content = "",
        timestamp = System.currentTimeMillis(),
        status = MessageStatus.STREAMING,
        modelId = modelId,
    )

    private fun deriveConversationTitle(prompt: String): String {
        val singleLine = prompt.trim().replace(Regex("\\s+"), " ")
        if (singleLine.length <= 42) return singleLine
        val cut = singleLine.take(42)
        val lastSpace = cut.lastIndexOf(' ')
        return (if (lastSpace > 18) cut.take(lastSpace) else cut).trimEnd() + "…"
    }
}

class StreamChatReplyUseCase(private val chatRepository: ChatRepository) {
    operator fun invoke(
        history: List<ChatMessage>,
        userPrompt: String,
        model: AiModelOption,
        systemInstructions: String,
    ): Flow<StreamChunk> = chatRepository.streamResponse(
        history = history,
        userPrompt = userPrompt,
        model = model,
        systemInstructions = systemInstructions,
    )
}
