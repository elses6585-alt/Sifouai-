package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.SettingsDataStore
import com.example.data.remote.GeminiAiDataSource
import com.example.domain.model.AiModelOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppSettings
import com.example.domain.model.ChatErrorType
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.MessageRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.StreamChunk
import com.example.domain.model.ThemeMode
import com.example.domain.repository.ChatRepository
import com.example.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ChatRepositoryImpl(
    private val chatDao: ChatDao,
    private val aiDataSource: GeminiAiDataSource,
) : ChatRepository {

    override fun observeConversations(): Flow<List<Conversation>> =
        chatDao.observeConversations().map { list ->
            list.map { item ->
                Conversation(
                    id = item.id,
                    title = item.title,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt,
                    modelId = item.modelId,
                    messageCount = item.messageCount,
                    lastMessagePreview = item.lastMessagePreview.orEmpty(),
                )
            }
        }

    override fun observeMessages(conversationId: String): Flow<List<ChatMessage>> =
        chatDao.observeMessages(conversationId).map { list -> list.map { it.toDomain() } }

    override suspend fun getConversation(conversationId: String): Conversation? =
        chatDao.getConversation(conversationId)?.let {
            Conversation(
                id = it.id,
                title = it.title,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt,
                modelId = it.modelId,
            )
        }

    override suspend fun getMessages(conversationId: String): List<ChatMessage> =
        chatDao.getMessages(conversationId).map { it.toDomain() }

    override suspend fun createConversation(title: String, modelId: String): Conversation {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val entity = ConversationEntity(
            id = id,
            title = title,
            createdAt = now,
            updatedAt = now,
            modelId = modelId,
        )
        chatDao.upsertConversation(entity)
        return Conversation(
            id = id,
            title = title,
            createdAt = now,
            updatedAt = now,
            modelId = modelId,
        )
    }

    override suspend fun renameConversation(conversationId: String, newTitle: String) {
        chatDao.renameConversation(conversationId, newTitle)
    }

    override suspend fun deleteConversation(conversationId: String) {
        chatDao.deleteConversation(conversationId)
    }

    override suspend fun clearAllHistory() {
        chatDao.clearAllConversations()
    }

    override suspend fun saveMessage(message: ChatMessage) {
        chatDao.upsertMessage(message.toEntity())
    }

    override suspend fun deleteMessage(messageId: String) {
        chatDao.deleteMessage(messageId)
    }

    override suspend fun updateConversationTimestamp(conversationId: String, modelId: String) {
        chatDao.updateConversationMeta(conversationId, System.currentTimeMillis(), modelId)
    }

    override fun streamResponse(
        history: List<ChatMessage>,
        userPrompt: String,
        model: AiModelOption,
        systemInstructions: String,
    ): Flow<StreamChunk> = aiDataSource.streamChat(
        history = history,
        userPrompt = userPrompt,
        modelOption = model,
        customInstructions = systemInstructions,
    )

    private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
        id = id,
        conversationId = conversationId,
        role = runCatching { MessageRole.valueOf(role) }.getOrDefault(MessageRole.USER),
        content = content,
        timestamp = timestamp,
        status = runCatching { MessageStatus.valueOf(status) }.getOrDefault(MessageStatus.COMPLETED),
        errorType = errorType?.let { runCatching { ChatErrorType.valueOf(it) }.getOrNull() },
        errorDetail = errorDetail,
        modelId = modelId,
    )

    private fun ChatMessage.toEntity(): MessageEntity = MessageEntity(
        id = id,
        conversationId = conversationId,
        role = role.name,
        content = content,
        timestamp = timestamp,
        status = status.name,
        errorType = errorType?.name,
        errorDetail = errorDetail,
        modelId = modelId,
    )
}

class SettingsRepositoryImpl(
    private val dataStore: SettingsDataStore,
) : SettingsRepository {
    override val settings: Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun setThemeMode(mode: ThemeMode) = dataStore.updateThemeMode(mode)

    override suspend fun setLanguage(language: AppLanguage) = dataStore.updateLanguage(language)

    override suspend fun setSelectedModel(model: AiModelOption) = dataStore.updateModel(model)

    override suspend fun setCustomInstructions(instructions: String) =
        dataStore.updateCustomInstructions(instructions)
}
