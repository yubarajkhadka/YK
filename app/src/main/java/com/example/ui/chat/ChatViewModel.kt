package com.example.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.ChatRepository
import com.example.data.ChatUser
import com.example.data.Conversation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ChatUiState<out T> {
    data object Loading : ChatUiState<Nothing>
    data class Success<T>(val data: T) : ChatUiState<T>
    data class Error(val message: String) : ChatUiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: ChatRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserPhotoUrl: String
) : ViewModel() {

    private val _activeConversation = MutableStateFlow<Conversation?>(null)
    val activeConversation: StateFlow<Conversation?> = _activeConversation.asStateFlow()

    private val _showPeoplePicker = MutableStateFlow(false)
    val showPeoplePicker: StateFlow<Boolean> = _showPeoplePicker.asStateFlow()

    private val _messageDraft = MutableStateFlow("")
    val messageDraft: StateFlow<String> = _messageDraft.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedback = _feedback.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.upsertCurrentUserProfile(currentUserName, currentUserPhotoUrl)
        }
    }

    val conversations: StateFlow<ChatUiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .map<List<Conversation>, ChatUiState<List<Conversation>>> { ChatUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(ChatUiState.Error(root.message ?: "Failed to load conversations"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = ChatUiState.Loading
            )

    val directoryUsers: StateFlow<ChatUiState<List<ChatUser>>> =
        repository.observeDirectoryUsers(currentUserId)
            .map<List<ChatUser>, ChatUiState<List<ChatUser>>> { ChatUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(ChatUiState.Error(root.message ?: "Failed to load users"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = ChatUiState.Loading
            )

    val activeMessages: StateFlow<ChatUiState<List<ChatMessage>>> =
        _activeConversation
            .flatMapLatest { conv ->
                if (conv == null) {
                    flowOf(ChatUiState.Success(emptyList()))
                } else {
                    repository.observeMessages(conv.id, currentUserId)
                        .map<List<ChatMessage>, ChatUiState<List<ChatMessage>>> { ChatUiState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val root = firestoreError ?: error
                            emit(ChatUiState.Error(root.message ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = ChatUiState.Loading
            )

    fun openConversation(conversation: Conversation) {
        _activeConversation.value = conversation
        _showPeoplePicker.value = false
    }

    fun closeConversation() {
        _activeConversation.value = null
        _messageDraft.value = ""
    }

    fun openPeoplePicker() {
        _showPeoplePicker.value = true
    }

    fun closePeoplePicker() {
        _showPeoplePicker.value = false
    }

    fun startChatWith(user: ChatUser) {
        viewModelScope.launch {
            val result = repository.ensureConversation(user, currentUserName)
            result.onSuccess { conv ->
                _activeConversation.value = conv
                _showPeoplePicker.value = false
            }.onFailure {
                _feedback.tryEmit("Could not start chat: ${it.localizedMessage ?: "error"}")
            }
        }
    }

    fun updateMessageDraft(text: String) {
        _messageDraft.value = text
    }

    fun sendCurrentMessage() {
        val conv = _activeConversation.value ?: return
        val text = _messageDraft.value.trim()
        if (text.isEmpty() || _isSending.value) return
        _isSending.value = true
        viewModelScope.launch {
            val result = repository.sendMessage(
                conversationId = conv.id,
                participantUids = conv.participantUids,
                senderName = currentUserName,
                text = text
            )
            _isSending.value = false
            result.onSuccess {
                _messageDraft.value = ""
            }.onFailure {
                _feedback.tryEmit("Message not sent: ${it.localizedMessage ?: "try again"}")
            }
        }
    }

    fun deleteMessage(message: ChatMessage) {
        val conv = _activeConversation.value ?: return
        if (message.senderId != currentUserId) return
        viewModelScope.launch {
            val result = repository.deleteMessage(conv.id, message.id)
            result.onFailure {
                _feedback.tryEmit("Could not delete message")
            }
        }
    }
}
