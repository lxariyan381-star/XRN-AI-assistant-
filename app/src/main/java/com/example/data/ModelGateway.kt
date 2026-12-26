package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ChatMessage
import com.example.model.MemoryItem
import com.example.model.XrnModelOption
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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
import kotlinx.coroutines.withTimeout

private const val TAG = "ModelGateway"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

data class StreamResult(
    val text: String,
    val modelUsed: String,
    val usedFallback: Boolean
)

/**
 * Centralized AI Model Gateway routing all Gemini chat and multimodal traffic
 * through Firebase AI Logic with explicit thinkingConfig and split-timeout failover.
 */
class ModelGateway {

    private val hydrogenModel by lazy {
        createModel(XrnModelOption.HYDROGEN)
    }

    private val flash38Model by lazy {
        createModel(XrnModelOption.FLASH_38)
    }

    private val fallbackLiteModel by lazy {
        createModel(XrnModelOption.FLASH_LITE)
    }

    private fun buildSystemInstruction(): Content = content("system") {
        text(
            """
            You are XRN AI — Your Intelligent AI Companion.
            Be sharp, accurate, well-structured, and helpful.
            Use clean Markdown formatting when appropriate: headings, bullet lists, inline code,
            fenced code blocks with language labels (e.g., ```kotlin), and concise Markdown tables.
            Keep answers grounded and transparent about limits; never claim offline AI generation works.
            """.trimIndent()
        )
    }

    private fun createModel(option: XrnModelOption): GenerativeModel {
        // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400; use LOW safely.
        val level = if (option.usesMinimalThinking) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        return Firebase.ai.generativeModel(
            modelName = option.id,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = buildSystemInstruction()
        )
    }

    private fun modelFor(option: XrnModelOption): GenerativeModel = when (option) {
        XrnModelOption.HYDROGEN -> hydrogenModel
        XrnModelOption.FLASH_38 -> flash38Model
        XrnModelOption.FLASH_LITE -> fallbackLiteModel
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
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

    /**
     * Streams a multi-turn response using the selected Gemini model, automatically
     * falling back to gemini-3.5-flash-lite strictly on transient timeouts/429/503/504.
     */
    suspend fun streamChat(
        selectedModel: XrnModelOption,
        historyMessages: List<ChatMessage>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        activeMemories: List<MemoryItem>,
        onFirstModelSelected: (String) -> Unit,
        onChunk: (accumulatedText: String) -> Unit
    ): StreamResult {
        val baseHistory = buildHistoryContent(historyMessages, activeMemories)
        val turnContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(userPrompt.ifBlank { "Please analyze the attached image." })
        }

        val primary = modelFor(selectedModel)
        val fallback = fallbackLiteModel

        if (selectedModel == XrnModelOption.FLASH_LITE) {
            onFirstModelSelected(selectedModel.id)
            val text = withTimeout(FALLBACK_TIMEOUT_MS) {
                executeStream(fallback, baseHistory, turnContent, onChunk)
            }
            return StreamResult(text = text, modelUsed = selectedModel.id, usedFallback = false)
        }

        try {
            onFirstModelSelected(selectedModel.id)
            val text = withTimeout(PRIMARY_TIMEOUT_MS) {
                executeStream(primary, baseHistory, turnContent, onChunk)
            }
            return StreamResult(text = text, modelUsed = selectedModel.id, usedFallback = false)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ${selectedModel.id} timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model ${selectedModel.id} hit transient failure; falling back", e)
        }

        currentCoroutineContext().ensureActive()
        onFirstModelSelected(XrnModelOption.FLASH_LITE.id)
        val text = withTimeout(FALLBACK_TIMEOUT_MS) {
            executeStream(fallback, baseHistory, turnContent, onChunk)
        }
        return StreamResult(
            text = text,
            modelUsed = XrnModelOption.FLASH_LITE.id,
            usedFallback = true
        )
    }

    private suspend fun executeStream(
        model: GenerativeModel,
        history: List<Content>,
        turnContent: Content,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val chat = model.startChat(history = history)
        val buffer = StringBuilder()
        chat.sendMessageStream(turnContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        return buffer.toString()
    }

    private fun buildHistoryContent(
        messages: List<ChatMessage>,
        activeMemories: List<MemoryItem>
    ): List<Content> {
        val out = mutableListOf<Content>()
        if (activeMemories.isNotEmpty()) {
            val memorySummary = activeMemories.joinToString("\n") { "- ${it.title}: ${it.content}" }
            out.add(
                content("user") {
                    text("Approved user context memories to respect:\n$memorySummary")
                }
            )
            out.add(
                content("model") {
                    text("Understood. I will incorporate your approved context preferences naturally.")
                }
            )
        }
        // Keep last 16 turns to preserve responsiveness and free-tier token budget
        messages.takeLast(16).forEach { msg ->
            if (msg.content.isNotBlank()) {
                val role = if (msg.role == "model") "model" else "user"
                out.add(content(role) { text(msg.content) })
            }
        }
        return out
    }
}
