package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class XrnModelOption(
    val id: String,
    val displayName: String,
    val badge: String,
    val description: String,
    val usesMinimalThinking: Boolean = false
) {
    HYDROGEN(
        id = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        badge = "Default",
        description = "Flagship efficiency for reasoning, code, and multimodal chat"
    ),
    FLASH_38(
        id = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        badge = "Balanced",
        description = "Versatile everyday speed with crisp structured answers"
    ),
    FLASH_LITE(
        id = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        badge = "Ultra Fast",
        description = "Instant lightweight replies and automatic failover target",
        usesMinimalThinking = true
    );

    companion object {
        fun fromId(id: String?): XrnModelOption =
            entries.firstOrNull { it.id == id } ?: HYDROGEN
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "user",
    val preferredModel: String = XrnModelOption.HYDROGEN.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New conversation",
    val modelId: String = XrnModelOption.HYDROGEN.id,
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val modelId: String = XrnModelOption.HYDROGEN.id,
    val attachedImage: Boolean = false,
    val stopped: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = "preference",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val requestCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StreamingBubble(
    val text: String = "",
    val waitingForFirstToken: Boolean = true,
    val modelId: String = XrnModelOption.HYDROGEN.id
)

data class StarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val tag: String
)

val XrnStarterPrompts = listOf(
    StarterPrompt(
        title = "Design System Prompt",
        subtitle = "Build a sleek dark-mode component spec",
        prompt = "Design a concise Material 3 dark-mode component spec for a mobile analytics card with purple and emerald accents, including spacing tokens and a Kotlin snippet.",
        tag = "Design"
    ),
    StarterPrompt(
        title = "Debug Kotlin Coroutines",
        subtitle = "Best practices for StateFlow & cancellation",
        prompt = "Explain how to safely handle TimeoutCancellationException and CancellationException inside a Jetpack Compose ViewModel using StateFlow, with a clean table comparison.",
        tag = "Code"
    ),
    StarterPrompt(
        title = "Product Launch Plan",
        subtitle = "Turn an app idea into a 4-week roadmap",
        prompt = "Create a sharp 4-week mobile app launch checklist covering beta testing, store listing polish, privacy transparency, and post-launch feedback loops.",
        tag = "Strategy"
    ),
    StarterPrompt(
        title = "Explain Simply",
        subtitle = "Break down complex AI concepts cleanly",
        prompt = "Compare streaming LLM inference vs unary request/response in plain language using a short markdown table and one real-world analogy.",
        tag = "Learn"
    )
)
