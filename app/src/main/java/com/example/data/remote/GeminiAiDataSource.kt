package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.domain.model.AiModelOption
import com.example.domain.model.ChatErrorType
import com.example.domain.model.ChatMessage
import com.example.domain.model.MessageRole
import com.example.domain.model.MessageStatus
import com.example.domain.model.StreamChunk
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.net.UnknownHostException

private const val TAG = "GeminiAiDataSource"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_HISTORY_TURNS = 20

private const val BASE_SYSTEM_PROMPT =
    "You are sifo AI, a helpful, concise, and intelligent AI assistant. " +
        "Respond clearly using clean Markdown formatting (headings, bold text, lists, and fenced code blocks with language tags when sharing code). " +
        "Match the user's language naturally (including fluent Arabic or English). " +
        "Be accurate and avoid inventing facts."

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Streams chat completions securely via Firebase AI Logic (no API key embedded in APK).
 * Guards every Firebase access inside try/catch so missing google-services.json never crashes the app.
 * Private conversation text is never logged.
 */
class GeminiAiDataSource(private val context: Context) {

    private fun ensureFirebaseReady(): Boolean {
        return try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (t: Throwable) {
            Log.w(TAG, "FirebaseApp unavailable (${t.javaClass.simpleName}).")
            false
        }
    }

    private fun buildModel(
        modelOption: AiModelOption,
        customInstructions: String,
    ): GenerativeModel {
        val thinkingLevel = if (modelOption.supportsMinimalThinking) {
            ThinkingLevel.MINIMAL
        } else {
            ThinkingLevel.LOW
        }
        val combinedInstruction = buildString {
            append(BASE_SYSTEM_PROMPT)
            val extra = customInstructions.trim()
            if (extra.isNotEmpty()) {
                append("\n\nUser preferences:\n")
                append(extra)
            }
        }
        return Firebase.ai.generativeModel(
            modelName = modelOption.modelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = content { text(combinedInstruction) },
        )
    }

    fun streamChat(
        history: List<ChatMessage>,
        userPrompt: String,
        modelOption: AiModelOption,
        customInstructions: String,
    ): Flow<StreamChunk> = flow {
        if (!isNetworkAvailable()) {
            emit(StreamChunk.Failed(ChatErrorType.OFFLINE))
            return@flow
        }

        if (!ensureFirebaseReady()) {
            emit(
                StreamChunk.Failed(
                    errorType = ChatErrorType.FIREBASE_NOT_CONFIGURED,
                    technicalDetail = "google-services.json is missing or FirebaseApp is not initialized.",
                )
            )
            return@flow
        }

        var emittedAnyText = false
        var actualUsedModelId = modelOption.modelId

        suspend fun runStream(model: GenerativeModel, activeModelId: String, timeoutMs: Long, sdkHistory: List<Content>): String {
            actualUsedModelId = activeModelId
            val accumulated = StringBuilder()
            withTimeout(timeoutMs) {
                val chat = model.startChat(history = sdkHistory)
                chat.sendMessageStream(userPrompt).collect { response ->
                    val delta = response.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAnyText = true
                        accumulated.append(delta)
                        emit(StreamChunk.Delta(delta, activeModelId))
                    }
                }
            }
            return accumulated.toString()
        }

        try {
            val sdkHistory = toSdkHistory(history)
            val primaryModel = buildModel(modelOption, customInstructions)
            val canFallback = modelOption != AiModelOption.GEMINI_3_5_FLASH_LITE

            val finalText = try {
                runStream(primaryModel, modelOption.modelId, PRIMARY_TIMEOUT_MS, sdkHistory)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                if (!emittedAnyText && canFallback) {
                    Log.w(TAG, "Primary model (${modelOption.modelId}) timed out; failing over to flash-lite.")
                    val fallback = buildModel(AiModelOption.GEMINI_3_5_FLASH_LITE, customInstructions)
                    runStream(fallback, AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, FALLBACK_TIMEOUT_MS, sdkHistory)
                } else {
                    throw e
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!emittedAnyText && canFallback && isTransientAiFailure(e)) {
                    Log.w(TAG, "Primary model (${modelOption.modelId}) hit transient error (${e.javaClass.simpleName}); failing over.")
                    val fallback = buildModel(AiModelOption.GEMINI_3_5_FLASH_LITE, customInstructions)
                    runStream(fallback, AiModelOption.GEMINI_3_5_FLASH_LITE.modelId, FALLBACK_TIMEOUT_MS, sdkHistory)
                } else {
                    throw e
                }
            }

            if (finalText.isBlank()) {
                emit(StreamChunk.Failed(ChatErrorType.EMPTY_RESPONSE))
            } else {
                emit(StreamChunk.Completed(finalText, actualUsedModelId))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Streaming request timed out (${e.javaClass.simpleName}).")
            emit(StreamChunk.Failed(ChatErrorType.TIMEOUT))
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Streaming request failed (${t.javaClass.simpleName}).", t)
            val errorType = classifyError(t)
            val safeDetail = sanitizeTechnicalDetail(t.localizedMessage)
            emit(StreamChunk.Failed(errorType, safeDetail))
        }
    }

    private fun toSdkHistory(messages: List<ChatMessage>): List<Content> {
        val validMessages = messages
            .filter { it.status == MessageStatus.COMPLETED || it.status == MessageStatus.STOPPED }
            .filter { it.content.isNotBlank() }
            .takeLast(MAX_HISTORY_TURNS)

        val normalized = mutableListOf<ChatMessage>()
        for (msg in validMessages) {
            if (normalized.isEmpty() && msg.role != MessageRole.USER) continue
            if (normalized.isNotEmpty() && normalized.last().role == msg.role) {
                normalized[normalized.lastIndex] = msg
            } else {
                normalized.add(msg)
            }
        }
        if (normalized.isNotEmpty() && normalized.last().role == MessageRole.USER) {
            normalized.removeAt(normalized.lastIndex)
        }

        return normalized.map { msg ->
            val sdkRole = if (msg.role == MessageRole.USER) "user" else "model"
            content(sdkRole) { text(msg.content) }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun classifyError(e: Throwable): ChatErrorType {
        val msg = e.message.orEmpty().lowercase()
        return when {
            "firebaseapp is not initialized" in msg || "google-services" in msg -> ChatErrorType.FIREBASE_NOT_CONFIGURED
            e is UnknownHostException || e is IOException || !isNetworkAvailable() -> ChatErrorType.OFFLINE
            e is RequestTimeoutException || "timeout" in msg || "deadline exceeded" in msg -> ChatErrorType.TIMEOUT
            e is QuotaExceededException || "429" in msg || "quota" in msg || "rate limit" in msg || "resource_exhausted" in msg -> ChatErrorType.RATE_LIMIT
            e is InvalidAPIKeyException || "app check" in msg || "403" in msg || "unauthenticated" in msg || "attestation" in msg -> ChatErrorType.APP_CHECK
            "400" in msg || "invalid argument" in msg -> ChatErrorType.INVALID_REQUEST
            e is ServerException || "503" in msg || "500" in msg || "504" in msg -> ChatErrorType.SERVER
            else -> ChatErrorType.UNKNOWN
        }
    }

    private fun sanitizeTechnicalDetail(message: String?): String? {
        if (message.isNullOrBlank()) return null
        return message.replace(Regex("AIza[0-9A-Za-z_-]+"), "[REDACTED]")
            .take(180)
            .trim()
    }

    private fun isNetworkAvailable(): Boolean {
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Throwable) {
            true
        }
    }
}
