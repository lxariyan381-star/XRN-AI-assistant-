package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ThemePreferences
import com.example.core.friendlyFirestoreMessage
import com.example.data.ModelGateway
import com.example.data.XrnRepository
import com.example.model.ChatMessage
import com.example.model.Conversation
import com.example.model.MemoryItem
import com.example.model.StreamingBubble
import com.example.model.UiState
import com.example.model.UsageRecord
import com.example.model.UserProfile
import com.example.model.XrnModelOption
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: XrnRepository,
    private val gateway: ModelGateway,
    private val preferences: ThemePreferences
) : ViewModel() {

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _selectedModel = MutableStateFlow(XrnModelOption.HYDROGEN)
    val selectedModel: StateFlow<XrnModelOption> = _selectedModel.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _streamingBubble = MutableStateFlow<StreamingBubble?>(null)
    val streamingBubble: StateFlow<StreamingBubble?> = _streamingBubble.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<Bitmap?>(null)
    val pendingAttachment: StateFlow<Bitmap?> = _pendingAttachment.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private var activeStreamJob: Job? = null
    private var lastFailedPrompt: String? = null

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations()
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = repository.observeMemories()
        .map<List<MemoryItem>, UiState<List<MemoryItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val usageState: StateFlow<UiState<List<UsageRecord>>> = repository.observeUsageRecords()
        .map<List<UsageRecord>, UiState<List<UsageRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            preferences.preferredModelId.collect { savedId ->
                _selectedModel.value = XrnModelOption.fromId(savedId)
            }
        }
        viewModelScope.launch {
            repository.ensureUserProfile(_selectedModel.value.id)
                .onSuccess { userProfile ->
                    _profile.value = userProfile
                    _selectedModel.value = XrnModelOption.fromId(userProfile.preferredModel)
                }
                .onFailure { e ->
                    Log.w(TAG, "Profile sync warning: ${e.message}")
                }
        }
    }

    fun selectModel(option: XrnModelOption) {
        _selectedModel.value = option
        viewModelScope.launch {
            preferences.setPreferredModel(option.id)
            repository.updatePreferredModel(option.id)
            val convId = _activeConversationId.value
            if (!convId.isNullOrBlank()) {
                repository.updateConversationModel(convId, option.id)
            }
        }
    }

    fun startNewChat() {
        stopGeneration(persistPartial = false)
        _activeConversationId.value = null
        _chatError.value = null
        _statusBanner.value = null
        _pendingAttachment.value = null
    }

    fun openConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        stopGeneration(persistPartial = false)
        _activeConversationId.value = conversationId
        _chatError.value = null
        _statusBanner.value = null
        val list = (conversationsState.value as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == conversationId }?.let { conv ->
            _selectedModel.value = XrnModelOption.fromId(conv.modelId)
        }
    }

    fun updateSearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun attachBitmap(bitmap: Bitmap?) {
        _pendingAttachment.value = bitmap
    }

    fun clearError() {
        _chatError.value = null
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun sendMessage(rawText: String) {
        if (activeStreamJob?.isActive == true) return
        val attachment = _pendingAttachment.value
        val text = rawText.trim()
        if (text.isEmpty() && attachment == null) return

        _chatError.value = null
        _statusBanner.value = null
        lastFailedPrompt = text.ifBlank { "Please analyze the attached image." }
        _pendingAttachment.value = null

        val currentModel = _selectedModel.value
        val historySnapshot = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val activeMemories = ((memoriesState.value as? UiState.Success)?.data.orEmpty())
            .filter { it.active }

        activeStreamJob = viewModelScope.launch {
            var convId = _activeConversationId.value
            try {
                if (convId.isNullOrBlank()) {
                    val autoTitle = buildTitleFromPrompt(text, attachment != null)
                    convId = repository.createConversation(autoTitle, currentModel.id)
                        .getOrElse { err ->
                            _chatError.value = friendlyFirestoreMessage(err)
                            return@launch
                        }
                    _activeConversationId.value = convId
                }

                val promptToPersist = text.ifBlank { "Analyze the attached image." }
                repository.appendMessage(
                    conversationId = convId,
                    role = "user",
                    content = promptToPersist,
                    modelId = currentModel.id,
                    attachedImage = attachment != null
                ).onFailure { err ->
                    _chatError.value = friendlyFirestoreMessage(err)
                    return@launch
                }

                _streamingBubble.value = StreamingBubble(
                    text = "",
                    waitingForFirstToken = true,
                    modelId = currentModel.id
                )

                val result = gateway.streamChat(
                    selectedModel = currentModel,
                    historyMessages = historySnapshot,
                    userPrompt = promptToPersist,
                    attachedBitmap = attachment,
                    activeMemories = activeMemories,
                    onFirstModelSelected = { modelId ->
                        _streamingBubble.value = _streamingBubble.value?.copy(modelId = modelId)
                    },
                    onChunk = { accumulated ->
                        _streamingBubble.value = _streamingBubble.value?.copy(
                            text = accumulated,
                            waitingForFirstToken = false
                        )
                    }
                )

                if (result.text.isNotBlank()) {
                    repository.appendMessage(
                        conversationId = convId,
                        role = "model",
                        content = result.text,
                        modelId = result.modelUsed,
                        stopped = false
                    )
                    repository.incrementDailyUsage()
                    if (result.usedFallback) {
                        _statusBanner.value = "Switched to Gemini 3.5 Flash-Lite for uninterrupted speed."
                    }
                    lastFailedPrompt = null
                } else {
                    _chatError.value = "Model returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Streaming timed out after fallback attempt", e)
                _chatError.value = "Generation timed out. Please retry with a shorter prompt."
            } catch (e: CancellationException) {
                val partial = _streamingBubble.value?.text.orEmpty()
                val activeId = convId ?: _activeConversationId.value
                if (partial.isNotBlank() && !activeId.isNullOrBlank()) {
                    viewModelScope.launch {
                        repository.appendMessage(
                            conversationId = activeId,
                            role = "model",
                            content = partial,
                            modelId = _streamingBubble.value?.modelId ?: currentModel.id,
                            stopped = true
                        )
                    }
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat streaming failed", e)
                _chatError.value = e.localizedMessage
                    ?: "Unable to reach Gemini right now. Check connection and try again."
            } finally {
                _streamingBubble.value = null
            }
        }
    }

    fun stopGeneration(persistPartial: Boolean = true) {
        if (!persistPartial) {
            _streamingBubble.value = null
        }
        activeStreamJob?.cancel()
        activeStreamJob = null
    }

    fun regenerateLastResponse() {
        val messages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val lastUserMsg = messages.lastOrNull { it.role == "user" }
        val prompt = lastUserMsg?.content ?: lastFailedPrompt ?: return
        sendMessage(prompt)
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            repository.renameConversation(conversationId, newTitle)
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            repository.deleteConversation(conversationId)
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun addMemory(title: String, content: String, category: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(title, content, category)
                .onSuccess { _statusBanner.value = "Memory saved to your private profile." }
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun toggleMemory(memoryId: String, active: Boolean) {
        viewModelScope.launch {
            repository.toggleMemoryActive(memoryId, active)
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun submitFeedback(category: String, message: String, onComplete: () -> Unit) {
        if (message.isBlank()) return
        viewModelScope.launch {
            repository.submitFeedback(category, message)
                .onSuccess {
                    _statusBanner.value = "Feedback submitted. Thank you!"
                    onComplete()
                }
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun deleteAllUserData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.deleteUserAccountData()
                .onSuccess {
                    _activeConversationId.value = null
                    onComplete()
                }
                .onFailure { _chatError.value = friendlyFirestoreMessage(it) }
        }
    }

    private fun buildTitleFromPrompt(prompt: String, hasImage: Boolean): String {
        val cleaned = prompt.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return if (hasImage) "Image analysis" else "New conversation"
        return if (cleaned.length <= 44) cleaned else cleaned.take(41).trimEnd() + "..."
    }
}
