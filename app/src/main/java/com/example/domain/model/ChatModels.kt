package com.example.domain.model

enum class MessageRole {
    USER,
    ASSISTANT
}

enum class MessageStatus {
    COMPLETED,
    STREAMING,
    ERROR,
    STOPPED
}

data class Conversation(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val modelId: String,
    val messageCount: Int = 0,
    val lastMessagePreview: String = "",
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val role: MessageRole,
    val content: String,
    val timestamp: Long,
    val status: MessageStatus = MessageStatus.COMPLETED,
    val errorType: ChatErrorType? = null,
    val errorDetail: String? = null,
    val modelId: String? = null,
)

enum class ChatErrorType {
    OFFLINE,
    TIMEOUT,
    RATE_LIMIT,
    APP_CHECK,
    FIREBASE_NOT_CONFIGURED,
    INVALID_REQUEST,
    SERVER,
    EMPTY_RESPONSE,
    UNKNOWN
}

sealed interface StreamChunk {
    data class Delta(val text: String, val modelId: String) : StreamChunk
    data class Completed(val fullText: String, val modelId: String) : StreamChunk
    data class Failed(val errorType: ChatErrorType, val technicalDetail: String? = null) : StreamChunk
}
