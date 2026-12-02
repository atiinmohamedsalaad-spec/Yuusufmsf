package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UserProfile
import com.example.data.remote.MissingOpenAiKeyException
import com.example.data.remote.OpenAiRepository
import com.example.localization.AppLanguage
import com.example.localization.LanguagePreferences
import com.example.util.EncodedImageResult
import com.example.util.ImageEncoder
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ChatComposerState(
    val inputText: String = "",
    val pendingImageUri: Uri? = null,
    val encodedImage: EncodedImageResult? = null,
    val isEncodingImage: Boolean = false,
    val isTyping: Boolean = false,
    val selectedLanguage: AppLanguage = AppLanguage.ENGLISH,
    val selectedModel: String = "gpt-4o-mini",
    val isApiKeyConfigured: Boolean = true,
    val errorBanner: String? = null,
    val isMissingApiKeyError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class YuusufViewModel(
    private val chatRepository: ChatRepository,
    private val openAiRepository: OpenAiRepository,
    private val languagePreferences: LanguagePreferences,
    private val currentUser: FirebaseUser
) : ViewModel() {

    private val currentUserId: String = currentUser.uid

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _composerState = MutableStateFlow(
        ChatComposerState(isApiKeyConfigured = openAiRepository.isApiKeyConfigured())
    )
    val composerState: StateFlow<ChatComposerState> = _composerState.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = chatRepository.observeUserProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Failed to observe user profile", firestoreError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing conversations", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load conversation history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(currentUserId, convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", root)
                        emit(UiState.Error(root.localizedMessage ?: "Failed to load messages"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    init {
        viewModelScope.launch {
            languagePreferences.languageFlow.collect { savedLang ->
                _composerState.update { it.copy(selectedLanguage = savedLang) }
                chatRepository.ensureUserProfile(currentUser, savedLang)
            }
        }
        viewModelScope.launch {
            userProfile.collect { profile ->
                if (profile != null) {
                    val lang = AppLanguage.fromCode(profile.preferredLanguage)
                    _composerState.update {
                        it.copy(
                            selectedLanguage = lang,
                            selectedModel = profile.preferredModel.ifBlank { "gpt-4o-mini" }
                        )
                    }
                }
            }
        }
    }

    fun onInputChanged(newText: String) {
        _composerState.update { it.copy(inputText = newText, errorBanner = null) }
    }

    fun onImageSelected(context: Context, uri: Uri) {
        _composerState.update {
            it.copy(
                pendingImageUri = uri,
                isEncodingImage = true,
                errorBanner = null
            )
        }
        viewModelScope.launch {
            val encoded = ImageEncoder.encodeFromUri(context, uri)
            if (encoded != null) {
                _composerState.update {
                    it.copy(encodedImage = encoded, isEncodingImage = false)
                }
            } else {
                _composerState.update {
                    it.copy(
                        pendingImageUri = null,
                        encodedImage = null,
                        isEncodingImage = false,
                        errorBanner = "Could not process the selected photo."
                    )
                }
            }
        }
    }

    fun clearPendingImage() {
        _composerState.update {
            it.copy(pendingImageUri = null, encodedImage = null, isEncodingImage = false)
        }
    }

    fun dismissError() {
        _composerState.update { it.copy(errorBanner = null, isMissingApiKeyError = false) }
    }

    fun startNewChat() {
        _activeConversationId.value = null
        _composerState.update {
            it.copy(
                inputText = "",
                pendingImageUri = null,
                encodedImage = null,
                errorBanner = null
            )
        }
    }

    fun selectConversation(conversationId: String) {
        _activeConversationId.value = conversationId
        _composerState.update { it.copy(errorBanner = null) }
    }

    fun toggleLanguage(language: AppLanguage) {
        _composerState.update { it.copy(selectedLanguage = language) }
        viewModelScope.launch {
            languagePreferences.setLanguage(language)
            val currentName = userProfile.value?.displayName
                ?: currentUser.displayName
                ?: "Yuusuf User"
            chatRepository.updateUserProfile(
                userId = currentUserId,
                displayName = currentName,
                language = language,
                model = _composerState.value.selectedModel
            )
        }
    }

    fun updateProfileSettings(
        displayName: String,
        language: AppLanguage,
        model: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        _composerState.update {
            it.copy(selectedLanguage = language, selectedModel = model)
        }
        viewModelScope.launch {
            languagePreferences.setLanguage(language)
            val res = chatRepository.updateUserProfile(
                userId = currentUserId,
                displayName = displayName,
                language = language,
                model = model
            )
            onComplete(res.isSuccess)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            val res = chatRepository.deleteConversation(currentUserId, conversationId)
            if (res.isSuccess && _activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            } else if (res.isFailure) {
                _composerState.update {
                    it.copy(errorBanner = res.exceptionOrNull()?.localizedMessage ?: "Failed to delete chat")
                }
            }
        }
    }

    fun sendQuickPrompt(promptText: String) {
        _composerState.update { it.copy(inputText = promptText) }
        sendMessage()
    }

    fun sendMessage() {
        val state = _composerState.value
        val trimmedText = state.inputText.trim()
        val imageResult = state.encodedImage
        if ((trimmedText.isEmpty() && imageResult == null) || state.isTyping || state.isEncodingImage) {
            return
        }

        val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val activeConvId = _activeConversationId.value
        val activeConvCount = if (activeConvId != null) {
            (conversationsState.value as? UiState.Success)?.data
                ?.firstOrNull { it.id == activeConvId }
                ?.messageCount
                ?: currentMessages.size.toLong()
        } else {
            0L
        }

        val language = state.selectedLanguage
        val model = state.selectedModel
        val displayPrompt = trimmedText.ifEmpty {
            if (language == AppLanguage.SOMALI) {
                "Fadlan si faahfaahsan u falanqee sawirkan."
            } else {
                "Please analyze this image in detail."
            }
        }

        // Clear composer immediately and activate typing indicator
        _composerState.update {
            it.copy(
                inputText = "",
                pendingImageUri = null,
                encodedImage = null,
                isTyping = true,
                errorBanner = null,
                isMissingApiKeyError = false
            )
        }

        viewModelScope.launch {
            val saveUserResult = chatRepository.saveUserMessage(
                userId = currentUserId,
                existingConversationId = activeConvId,
                content = displayPrompt,
                hasImage = imageResult != null,
                imagePreviewBase64 = imageResult?.firestorePreviewBase64,
                language = language,
                currentMessageCount = activeConvCount
            )

            if (saveUserResult.isFailure) {
                _composerState.update {
                    it.copy(
                        isTyping = false,
                        errorBanner = saveUserResult.exceptionOrNull()?.localizedMessage
                            ?: "Could not save message."
                    )
                }
                return@launch
            }

            val resolvedConvId = saveUserResult.getOrThrow()
            _activeConversationId.value = resolvedConvId
            val updatedCountAfterUser = activeConvCount + 1L

            val aiResult = openAiRepository.generateReply(
                history = currentMessages,
                userPrompt = displayPrompt,
                imageDataUrl = imageResult?.openAiDataUrl,
                language = language,
                model = model
            )

            if (aiResult.isSuccess) {
                val replyText = aiResult.getOrThrow()
                val saveAiResult = chatRepository.saveAssistantMessage(
                    userId = currentUserId,
                    conversationId = resolvedConvId,
                    content = replyText,
                    modelUsed = model,
                    language = language,
                    currentMessageCount = updatedCountAfterUser
                )
                _composerState.update {
                    it.copy(
                        isTyping = false,
                        errorBanner = saveAiResult.exceptionOrNull()?.localizedMessage
                    )
                }
            } else {
                val err = aiResult.exceptionOrNull()
                val isMissingKey = err is MissingOpenAiKeyException
                _composerState.update {
                    it.copy(
                        isTyping = false,
                        isMissingApiKeyError = isMissingKey,
                        errorBanner = if (isMissingKey) null else (err?.localizedMessage ?: "OpenAI request failed.")
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "YuusufVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
