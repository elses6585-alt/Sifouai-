package com.example.di

import android.content.Context
import com.example.data.local.SettingsDataStore
import com.example.data.local.SifoDatabase
import com.example.data.remote.GeminiAiDataSource
import com.example.data.repository.ChatRepositoryImpl
import com.example.data.repository.SettingsRepositoryImpl
import com.example.domain.repository.ChatRepository
import com.example.domain.repository.SettingsRepository
import com.example.domain.usecase.ManageConversationsUseCase
import com.example.domain.usecase.StreamChatReplyUseCase

/**
 * Lightweight dependency injection container providing constructor-injected
 * repositories and use cases across the application lifecycle.
 */
class AppContainer(context: Context) {
    private val database: SifoDatabase by lazy { SifoDatabase.getInstance(context) }
    private val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(context) }
    private val aiDataSource: GeminiAiDataSource by lazy { GeminiAiDataSource(context) }

    val chatRepository: ChatRepository by lazy {
        ChatRepositoryImpl(
            chatDao = database.chatDao(),
            aiDataSource = aiDataSource,
        )
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(dataStore = settingsDataStore)
    }

    val manageConversationsUseCase: ManageConversationsUseCase by lazy {
        ManageConversationsUseCase(chatRepository)
    }

    val streamChatReplyUseCase: StreamChatReplyUseCase by lazy {
        StreamChatReplyUseCase(chatRepository)
    }
}
