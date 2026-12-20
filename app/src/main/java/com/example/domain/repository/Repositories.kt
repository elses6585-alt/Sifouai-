package com.example.domain.repository

import com.example.domain.model.AiModelOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppSettings
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.StreamChunk
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun observeConversations(): Flow<List<Conversation>>
    fun observeMessages(conversationId: String): Flow<List<ChatMessage>>
    suspend fun getConversation(conversationId: String): Conversation?
    suspend fun getMessages(conversationId: String): List<ChatMessage>
    suspend fun createConversation(title: String, modelId: String): Conversation
    suspend fun renameConversation(conversationId: String, newTitle: String)
    suspend fun deleteConversation(conversationId: String)
    suspend fun clearAllHistory()
    suspend fun saveMessage(message: ChatMessage)
    suspend fun deleteMessage(messageId: String)
    suspend fun updateConversationTimestamp(conversationId: String, modelId: String)
    fun streamResponse(
        history: List<ChatMessage>,
        userPrompt: String,
        model: AiModelOption,
        systemInstructions: String,
    ): Flow<StreamChunk>
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setSelectedModel(model: AiModelOption)
    suspend fun setCustomInstructions(instructions: String)
}
