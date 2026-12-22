package sonus.android.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.realtime.ChatEventBus
import sonus.android.core.realtime.ChatRealtimeManager
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ChatRepository
import sonus.android.data.repository.MAX_ATTACHMENT_BYTES
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.ChatAttachment
import sonus.android.domain.model.ChatEvent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.DownloadedAttachment
import sonus.android.domain.model.UserPresence
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class ChatMessagesUiState(
    val chat: ChatSummary? = null,

    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val page: Int = 0,
    val totalElements: Long = 0,
    val hasNext: Boolean = false,
    val error: UiError? = null,
    val loadMoreError: UiError? = null,
    val draft: String = "",
    val attachments: List<AttachmentDraft> = emptyList(),
    val editingId: String? = null,
    val editingText: String = "",
    val pendingDelete: ChatMessage? = null,
    val pendingOpenAttachment: DownloadedAttachment? = null,
    val isSending: Boolean = false,
    val sendError: UiError? = null,
    val attachmentError: UiText? = null,
    val typingUsers: Map<String, Long> = emptyMap(),
    val presence: Map<String, UserPresence> = emptyMap(),
    val readBy: Set<String> = emptySet(),
    val currentUserId: String? = null,
) {

    val visibleMessages: List<ChatMessage>
        get() = messages.asReversed()

    val canLoadMore: Boolean
        get() = hasNext && !isLoadingMore && !isRefreshing && !isLoading && error == null
}

@HiltViewModel
class ChatMessagesViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val sessionManager: SessionManager,
    private val realtime: ChatRealtimeManager,
    private val eventBus: ChatEventBus,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatMessagesUiState())
    val state: StateFlow<ChatMessagesUiState> = _state.asStateFlow()

    private val loadMutex = Mutex()
    private var chatId: String = ""
    private var generation = 0
    private var typingSent = false
    private var typingStopJob: Job? = null
    private val typingTimeouts = mutableMapOf<String, Job>()

    init {
        viewModelScope.launch {
            eventBus.events.collect { event ->
                if (event.chatId == chatId || event.chatId == null) {
                    onChatEvent(event)
                }
            }
        }
    }

    fun load(chatId: String) {
        if (chatId.isBlank()) return
        this.chatId = chatId
        generation++
        _state.update {
            it.copy(
                currentUserId = sessionManager.currentUser?.id,
                draft = "",
                attachments = emptyList(),
                typingUsers = emptyMap(),
                presence = emptyMap(),
                readBy = emptySet(),
            )
        }
        realtime.start(chatId)
        load(Mode.INITIAL, generation)
    }

    fun refresh() = load(Mode.REFRESH, generation)

    fun retry() = load(
        if (_state.value.messages.isEmpty()) Mode.INITIAL else Mode.REFRESH,
        generation,
    )

    fun retryMore() = load(Mode.MORE, generation)

    fun loadMore() {
        if (_state.value.canLoadMore) load(Mode.MORE, generation)
    }

    fun onChatEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.MessageCreated -> if (event.chatId == chatId) {
                _state.update { current ->
                    current.copy(
                        messages = insertIfAbsent(current.messages, event.message),
                        chat = current.chat?.copy(
                            lastMessage = event.message,
                            updatedAt = event.at ?: current.chat.updatedAt,
                        ),
                        typingUsers = current.typingUsers - event.message.sender.id,
                    )
                }
                markRead()
            }

            is ChatEvent.MessageUpdated -> if (event.chatId == chatId) {
                _state.update { current ->
                    current.copy(
                        messages = current.messages.map { message ->
                            if (message.id == event.message.id) event.message else message
                        },
                    )
                }
            }

            is ChatEvent.MessageDeleted -> if (event.chatId == chatId) {
                _state.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == event.messageId },
                        pendingDelete = current.pendingDelete?.takeIf { it.id != event.messageId },
                    )
                }
            }

            is ChatEvent.MessageRead -> if (event.chatId == chatId &&
                event.userId != _state.value.currentUserId
            ) {
                _state.update { it.copy(readBy = it.readBy + event.userId) }
            }

            is ChatEvent.TypingStarted -> if (event.chatId == chatId &&
                event.userId != _state.value.currentUserId
            ) {
                _state.update { it.copy(typingUsers = it.typingUsers + (event.userId to now())) }
                scheduleTypingTimeout(event.userId)
            }

            is ChatEvent.TypingStopped -> if (event.chatId == chatId) {
                clearTyping(event.userId)
            }

            is ChatEvent.UserOnline -> _state.update {
                val userId = event.userId
                val previous = it.presence[userId]
                it.copy(
                    presence = it.presence + (
                        userId to UserPresence(userId, true, previous?.lastSeen)
                        ),
                )
            }

            is ChatEvent.UserOffline -> _state.update {
                val userId = event.userId
                it.copy(
                    presence = it.presence + (
                        userId to UserPresence(userId, false, event.at ?: it.presence[userId]?.lastSeen)
                        ),
                )
            }

            is ChatEvent.MessageNotification -> if (event.chatId == chatId) refresh()
        }
    }

    private fun insertIfAbsent(messages: List<ChatMessage>, message: ChatMessage): List<ChatMessage> =
        if (messages.any { it.id == message.id }) {
            messages.map { if (it.id == message.id) message else it }
        } else {
            listOf(message) + messages
        }

    private fun now(): Long = System.currentTimeMillis()

    private fun scheduleTypingTimeout(userId: String) {
        typingTimeouts[userId]?.cancel()
        typingTimeouts[userId] = viewModelScope.launch {
            delay(TYPING_TTL_MS)
            clearTyping(userId)
        }
    }

    private fun clearTyping(userId: String) {
        typingTimeouts.remove(userId)?.cancel()
        _state.update { it.copy(typingUsers = it.typingUsers - userId) }
    }

    private fun load(mode: Mode, requestGeneration: Int) {
        if (chatId.isBlank()) return
        viewModelScope.launch {
            loadMutex.withLock {
                _state.update { current ->
                    when (mode) {
                        Mode.INITIAL -> current.copy(isLoading = true, error = null)
                        Mode.REFRESH -> current.copy(isRefreshing = true, error = null)
                        Mode.MORE -> current.copy(isLoadingMore = true, loadMoreError = null)
                    }
                }
                val page = if (mode == Mode.MORE) _state.value.page + 1 else 0
                val result = repository.getMessages(chatId, page, PAGE_SIZE)
                if (requestGeneration != generation) return@launch
                when (result) {
                    is ApiResult.Success -> {
                        _state.update { current ->
                            val messages = if (mode == Mode.MORE) {
                                combineOlder(current.messages, result.data.items)
                            } else {
                                result.data.items
                            }
                            current.copy(
                                messages = messages,
                                page = result.data.page,
                                totalElements = result.data.totalElements,
                                hasNext = result.data.hasNext,
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                error = null,
                                loadMoreError = null,
                            )
                        }
                        if (mode != Mode.MORE) loadChatDetails(chatId, requestGeneration)
                    }

                    is ApiResult.Error -> _state.update { current ->
                        when (mode) {
                            Mode.MORE -> current.copy(
                                isLoadingMore = false,
                                loadMoreError = result.error,
                            )

                            else -> current.copy(
                                isLoading = false,
                                isRefreshing = false,
                                error = result.error,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun combineOlder(
        current: List<ChatMessage>,
        older: List<ChatMessage>,
    ): List<ChatMessage> = (current + older).distinctBy { it.id }

    private suspend fun loadChatDetails(chatId: String, requestGeneration: Int) {
        when (val result = repository.getChat(chatId)) {
            is ApiResult.Success -> if (requestGeneration == generation) {
                _state.update { it.copy(chat = result.data) }
            }

            is ApiResult.Error -> Unit
        }
        when (val result = repository.getPresence(chatId)) {
            is ApiResult.Success -> if (requestGeneration == generation) {
                _state.update { it.copy(presence = result.data.associateBy { user -> user.userId }) }
            }

            is ApiResult.Error -> Unit
        }
        markRead()
    }

    fun markRead() {
        val id = chatId
        if (id.isBlank()) return
        viewModelScope.launch {
            when (val result = repository.markChatRead(id)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        chat = current.chat?.copy(unreadCount = 0) ?: result.data,
                    )
                }

                is ApiResult.Error -> Unit
            }
        }
    }

    fun onDraftChange(value: String) {
        _state.update { it.copy(draft = value, sendError = null) }
        val chat = chatId
        if (chat.isBlank()) return
        if (value.isBlank()) {
            stopTyping()
            return
        }
        val now = now()
        if (!typingSent || now - lastTypingSentAt >= TYPING_THROTTLE_MS) {
            typingSent = true
            lastTypingSentAt = now
            sendTyping(true)
        }
        typingStopJob?.cancel()
        typingStopJob = viewModelScope.launch {
            delay(TYPING_STOP_DELAY_MS)
            stopTyping()
        }
    }

    private var lastTypingSentAt: Long = 0L

    private fun stopTyping() {
        typingStopJob?.cancel()
        typingStopJob = null
        if (!typingSent) return
        typingSent = false
        sendTyping(false)
    }

    private fun sendTyping(typing: Boolean) {
        val id = chatId
        if (id.isBlank()) return
        viewModelScope.launch { repository.sendTyping(id, typing) }
    }

    fun addAttachments(files: List<AttachmentDraft>) {
        if (files.isEmpty()) return
        val tooLarge = files.any { it.sizeBytes > MAX_ATTACHMENT_BYTES }
        _state.update { current ->
            val existing = current.attachments.map { it.uri }.toSet()
            current.copy(
                attachments = current.attachments + files.filter {
                    it.uri !in existing && it.sizeBytes <= MAX_ATTACHMENT_BYTES
                },
                sendError = null,
                attachmentError = if (tooLarge) {
                    UiText.Res(R.string.message_attachment_too_large)
                } else {
                    null
                },
            )
        }
    }

    fun dismissAttachmentError() {
        _state.update { it.copy(attachmentError = null) }
    }

    fun removeAttachment(uri: String) {
        _state.update { it.copy(attachments = it.attachments.filterNot { file -> file.uri == uri }) }
    }

    fun send() {
        val current = _state.value
        val text = current.draft.trim()
        val files = current.attachments
        if (chatId.isBlank() || (text.isBlank() && files.isEmpty()) || current.isSending) return
        viewModelScope.launch {
            _state.update { it.copy(isSending = true, sendError = null) }
            val result = if (files.isEmpty()) {
                repository.sendMessage(chatId, text)
            } else {
                repository.sendMessageWithAttachments(chatId, text, files)
            }
            when (result) {
                is ApiResult.Success -> {
                    _state.update { state ->
                        state.copy(
                            messages = insertIfAbsent(state.messages, result.data),
                            draft = "",
                            attachments = emptyList(),
                            isSending = false,
                            chat = state.chat?.copy(lastMessage = result.data),
                        )
                    }
                    sendTyping(false)
                    typingSent = false
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSending = false, sendError = result.error)
                }
            }
        }
    }

    fun dismissSendError() {
        _state.update { it.copy(sendError = null) }
    }

    fun startEdit(message: ChatMessage) {
        _state.update { it.copy(editingId = message.id, editingText = message.text) }
    }

    fun onEditingTextChange(value: String) {
        _state.update { it.copy(editingText = value) }
    }

    fun cancelEdit() {
        _state.update { it.copy(editingId = null, editingText = "") }
    }

    fun saveEdit() {
        val messageId = _state.value.editingId ?: return
        val text = _state.value.editingText.trim()
        if (text.isBlank()) return
        viewModelScope.launch {
            when (val result = repository.updateMessage(chatId, messageId, text)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        messages = current.messages.map { message ->
                            if (message.id == result.data.id) result.data else message
                        },
                        editingId = null,
                        editingText = "",
                    )
                }

                is ApiResult.Error -> _state.update { it.copy(sendError = result.error) }
            }
        }
    }

    fun requestDelete(message: ChatMessage) {
        _state.update { it.copy(pendingDelete = message) }
    }

    fun dismissDelete() {
        _state.update { it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val messageId = _state.value.pendingDelete?.id ?: return
        viewModelScope.launch {
            when (val result = repository.deleteMessage(chatId, messageId)) {
                is ApiResult.Success -> _state.update { current ->
                    current.copy(
                        messages = current.messages.filterNot { it.id == messageId },
                        pendingDelete = null,
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(pendingDelete = null, sendError = result.error)
                }
            }
        }
    }

    fun downloadAttachment(attachment: ChatAttachment) {
        if (chatId.isBlank()) return
        viewModelScope.launch {
            when (val result = repository.downloadAttachment(
                chatId,
                attachment.id,
                attachment.fileName,
                attachment.contentType,
            )) {
                is ApiResult.Success -> _state.update {
                    it.copy(pendingOpenAttachment = result.data, sendError = null)
                }

                is ApiResult.Error -> _state.update { it.copy(sendError = result.error) }
            }
        }
    }

    fun onAttachmentOpened() {
        _state.update { it.copy(pendingOpenAttachment = null) }
    }

    override fun onCleared() {
        stopTyping()
        realtime.stop()
        super.onCleared()
    }

    private enum class Mode { INITIAL, REFRESH, MORE }

    private companion object {
        const val PAGE_SIZE = 20
        const val TYPING_TTL_MS = 5_000L
        const val TYPING_THROTTLE_MS = 3_000L
        const val TYPING_STOP_DELAY_MS = 1_500L
    }
}
