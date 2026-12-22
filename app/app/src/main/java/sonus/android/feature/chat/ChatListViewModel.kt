package sonus.android.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.realtime.ChatEventBus
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ChatRepository
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.ChatEvent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.CreateChatDraft
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.MessagePage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

enum class ChatSearchMode { CHATS, MESSAGES }

data class ChatListUiState(
    val mode: ChatSearchMode = ChatSearchMode.CHATS,
    val query: String = "",
    val chats: List<ChatSummary> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val page: Int = 0,
    val totalElements: Long = 0,
    val hasNext: Boolean = false,
    val error: UiError? = null,
    val loadMoreError: UiError? = null,
    val notice: UiText? = null,
    val pendingOpenChatId: String? = null,
    val pendingDelete: ChatSummary? = null,
    val pendingRename: ChatSummary? = null,
    val renameText: String = "",
    val showCreateDialog: Boolean = false,
    val canCreateGroup: Boolean = false,
    val canManageChats: Boolean = false,
    val createType: String = "DIRECT",
    val createTitle: String = "",
    val createDescription: String = "",
    val createConcertId: String = "",
    val peerQuery: String = "",
    val selectedPeer: DirectoryUser? = null,
    val participants: List<DirectoryUser> = emptyList(),
    val userSearchResults: List<DirectoryUser> = emptyList(),
    val isSearchingUsers: Boolean = false,
    val userSearchError: UiError? = null,
    val createError: UiError? = null,
    val isCreating: Boolean = false,
    val pendingParticipants: ChatSummary? = null,
    val manageParticipants: List<DirectoryUser> = emptyList(),
    val manageQuery: String = "",
    val manageSearchResults: List<DirectoryUser> = emptyList(),
    val manageSearchPerformed: Boolean = false,
    val isSearchingManageUsers: Boolean = false,
    val manageUserSearchError: UiError? = null,
    val manageError: UiError? = null,
    val isSavingParticipants: Boolean = false,
) {
    val canLoadMore: Boolean
        get() = hasNext && !isLoadingMore && !isRefreshing && !isLoading && error == null &&
            (mode == ChatSearchMode.CHATS || query.isNotBlank())

    val canSaveParticipants: Boolean
        get() = pendingParticipants != null && manageParticipants.isNotEmpty() &&
            !isSavingParticipants

    val hasItems: Boolean
        get() = when (mode) {
            ChatSearchMode.CHATS -> chats.isNotEmpty()
            ChatSearchMode.MESSAGES -> messages.isNotEmpty()
        }
}

@HiltViewModel
class ChatListViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val managerRepository: ManagerRepository,
    private val sessionManager: SessionManager,
    private val eventBus: ChatEventBus,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatListUiState())
    val state: StateFlow<ChatListUiState> = _state.asStateFlow()

    private val loadMutex = Mutex()
    private var generation = 0

    init {
        val user = sessionManager.currentUser
        val canManage = user?.isAdmin == true || user?.isManager == true
        _state.update { it.copy(canCreateGroup = canManage, canManageChats = canManage) }
        load(ChatSearchMode.CHATS, LoadMode.INITIAL, generation)
        collectEvents()
    }

    private fun collectEvents() {
        viewModelScope.launch {
            eventBus.events.collect { onChatEvent(it) }
        }
    }

    fun onChatEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.MessageCreated -> updateChat(event.chatId) { chat ->
                chat.copy(
                    lastMessage = event.message,
                    unreadCount = if (event.message.sender.id == currentUserId()) {
                        chat.unreadCount
                    } else {
                        chat.unreadCount + 1
                    },
                    updatedAt = event.at ?: chat.updatedAt,
                )
            }

            is ChatEvent.MessageUpdated -> updateChat(event.chatId) { chat ->
                if (chat.lastMessage?.id == event.message.id) {
                    chat.copy(lastMessage = event.message)
                } else {
                    chat
                }
            }

            is ChatEvent.MessageDeleted -> updateChat(event.chatId) { chat ->
                if (chat.lastMessage?.id == event.messageId) {
                    chat.copy(lastMessage = null)
                } else {
                    chat
                }
            }

            is ChatEvent.MessageRead -> if (event.userId == currentUserId()) {
                updateChat(event.chatId) { chat -> chat.copy(unreadCount = 0) }
            }

            is ChatEvent.MessageNotification -> refresh()
            else -> Unit
        }
    }

    private fun currentUserId(): String? = sessionManager.currentUser?.id

    private fun updateChat(chatId: String, transform: (ChatSummary) -> ChatSummary) {
        _state.update { current ->
            var found = false
            val chats = current.chats.map { chat ->
                if (chat.id == chatId) {
                    found = true
                    transform(chat)
                } else {
                    chat
                }
            }
            if (found) current.copy(chats = chats) else current
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun selectMode(mode: ChatSearchMode) {
        if (_state.value.mode == mode) return
        _state.update { it.copy(mode = mode) }
        search(mode)
    }

    fun search(mode: ChatSearchMode = _state.value.mode) {
        generation++
        _state.update { it.copy(mode = mode) }
        load(mode, LoadMode.INITIAL, generation)
    }

    fun refresh() = load(_state.value.mode, LoadMode.REFRESH, generation)

    fun retry() = load(
        _state.value.mode,
        if (_state.value.hasItems) LoadMode.REFRESH else LoadMode.INITIAL,
        generation,
    )

    fun retryMore() = load(_state.value.mode, LoadMode.MORE, generation)

    fun loadMore() {
        if (_state.value.canLoadMore) load(_state.value.mode, LoadMode.MORE, generation)
    }

    fun clearSearch() {
        generation++
        _state.update {
            it.copy(
                mode = ChatSearchMode.CHATS,
                query = "",
                chats = emptyList(),
                messages = emptyList(),
                page = 0,
                totalElements = 0,
                hasNext = false,
                error = null,
                loadMoreError = null,
            )
        }
        load(ChatSearchMode.CHATS, LoadMode.INITIAL, generation)
    }

    fun onChatOpened() {
        _state.update { it.copy(pendingOpenChatId = null) }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    private fun load(mode: ChatSearchMode, loadMode: LoadMode, requestGeneration: Int) {
        viewModelScope.launch {
            loadMutex.withLock {
                val query = _state.value.query.trim()
                if (mode == ChatSearchMode.MESSAGES && query.isBlank()) {
                    _state.update { current ->
                        current.copy(
                            messages = emptyList(),
                            page = 0,
                            totalElements = 0,
                            hasNext = false,
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            error = null,
                            loadMoreError = null,
                        )
                    }
                    return@launch
                }
                _state.update { current ->
                    when (loadMode) {
                        LoadMode.INITIAL -> current.copy(isLoading = true, error = null)
                        LoadMode.REFRESH -> current.copy(isRefreshing = true, error = null)
                        LoadMode.MORE -> current.copy(isLoadingMore = true, loadMoreError = null)
                    }
                }
                val page = if (loadMode == LoadMode.MORE) _state.value.page + 1 else 0
                val result: ApiResult<SearchResult> = when (mode) {
                    ChatSearchMode.CHATS -> if (query.isBlank()) {
                        repository.getChats(page, PAGE_SIZE).mapData { it.toChatsResult() }
                    } else {
                        repository.searchChats(query, page, PAGE_SIZE).mapData { it.toChatsResult() }
                    }

                    ChatSearchMode.MESSAGES -> repository.searchMessages(
                        query = query,
                        chatId = null,
                        page = page,
                        size = PAGE_SIZE,
                    ).mapData { it.toMessagesResult() }
                }
                if (requestGeneration != generation) return@launch
                applyResult(mode, loadMode, result)
            }
        }
    }

    private fun applyResult(mode: ChatSearchMode, loadMode: LoadMode, result: ApiResult<SearchResult>) {
        _state.update { current ->
            when (result) {
                is ApiResult.Success -> {
                    val data = result.data
                    val chats = if (mode == ChatSearchMode.CHATS && data is SearchResult.Chats) {
                        if (loadMode == LoadMode.MORE) {
                            (current.chats + data.items).distinctBy { it.id }
                        } else {
                            data.items
                        }
                    } else {
                        emptyList()
                    }
                    val messages = if (mode == ChatSearchMode.MESSAGES &&
                        data is SearchResult.Messages
                    ) {
                        if (loadMode == LoadMode.MORE) {
                            (current.messages + data.items).distinctBy { it.id }
                        } else {
                            data.items
                        }
                    } else {
                        emptyList()
                    }
                    current.copy(
                        chats = chats,
                        messages = messages,
                        page = data.page,
                        totalElements = data.totalElements,
                        hasNext = data.hasNext,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        error = null,
                        loadMoreError = null,
                    )
                }

                is ApiResult.Error -> when (loadMode) {
                    LoadMode.MORE -> current.copy(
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

    fun showCreateDialog() {
        _state.update {
            it.copy(
                showCreateDialog = true,
                createType = "DIRECT",
                createTitle = "",
                createDescription = "",
                createConcertId = "",
                peerQuery = "",
                selectedPeer = null,
                participants = emptyList(),
                userSearchResults = emptyList(),
                createError = null,
            )
        }
    }

    fun hideCreateDialog() {
        _state.update { it.copy(showCreateDialog = false, isCreating = false) }
    }

    fun setCreateType(type: String) {
        if (type == "GROUP" && !_state.value.canCreateGroup) {
            _state.update {
                it.copy(
                    createError = UiError(
                        ErrorKind.FORBIDDEN,
                        message = UiText.Res(R.string.chat_group_restricted),
                    ),
                )
            }
            return
        }
        _state.update { it.copy(createType = type, createError = null) }
    }

    fun onCreateTitleChange(value: String) = _state.update { it.copy(createTitle = value) }

    fun onCreateDescriptionChange(value: String) =
        _state.update { it.copy(createDescription = value) }

    fun onCreateConcertIdChange(value: String) =
        _state.update { it.copy(createConcertId = value) }

    fun onPeerQueryChange(value: String) = _state.update { it.copy(peerQuery = value) }

    fun searchUsers() {
        val query = _state.value.peerQuery.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isSearchingUsers = true, userSearchError = null) }
            when (val result = managerRepository.searchUsers(query)) {
                is ApiResult.Success -> _state.update {
                    it.copy(userSearchResults = result.data, isSearchingUsers = false)
                }

                is ApiResult.Error -> _state.update {
                    it.copy(
                        userSearchResults = emptyList(),
                        isSearchingUsers = false,
                        userSearchError = result.error,
                    )
                }
            }
        }
    }

    fun selectPeer(user: DirectoryUser) {
        _state.update {
            it.copy(
                selectedPeer = user,
                peerQuery = user.fullName,
                userSearchResults = emptyList(),
                createError = null,
            )
        }
    }

    fun toggleParticipant(user: DirectoryUser) {
        _state.update { current ->
            val participants = if (current.participants.any { it.id == user.id }) {
                current.participants.filterNot { it.id == user.id }
            } else {
                current.participants + user
            }
            current.copy(participants = participants, createError = null)
        }
    }

    fun createChat() {
        val state = _state.value
        val draft = when (state.createType) {
            "GROUP" -> {
                if (!state.canCreateGroup) {
                    _state.update {
                        it.copy(
                            createError = UiError(
                                ErrorKind.FORBIDDEN,
                                message = UiText.Res(R.string.chat_group_restricted),
                            ),
                        )
                    }
                    return
                }
                if (state.createTitle.isBlank()) {
                    _state.update {
                        it.copy(
                            createError = UiError(
                                ErrorKind.VALIDATION,
                                message = UiText.Res(R.string.chat_create_validation_title),
                            ),
                        )
                    }
                    return
                }
                if (state.participants.isEmpty()) {
                    _state.update {
                        it.copy(
                            createError = UiError(
                                ErrorKind.VALIDATION,
                                message = UiText.Res(R.string.chat_create_validation_participants),
                            ),
                        )
                    }
                    return
                }
                CreateChatDraft(
                    type = "GROUP",
                    title = state.createTitle,
                    description = state.createDescription,
                    concertId = state.createConcertId,
                    participantIds = state.participants.map { it.id },
                )
            }

            else -> {
                val peer = state.selectedPeer
                if (peer == null) {
                    _state.update {
                        it.copy(
                            createError = UiError(
                                ErrorKind.VALIDATION,
                                message = UiText.Res(R.string.chat_create_validation_peer),
                            ),
                        )
                    }
                    return
                }
                CreateChatDraft(
                    type = "PRIVATE",
                    peerUserId = peer.id,
                    title = state.createTitle.takeIf { it.isNotBlank() },
                    description = state.createDescription.takeIf { it.isNotBlank() },
                    concertId = state.createConcertId.takeIf { it.isNotBlank() },
                )
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(isCreating = true, createError = null) }
            when (val result = repository.createChat(draft)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            isCreating = false,
                            showCreateDialog = false,
                            pendingOpenChatId = result.data.id,
                        )
                    }
                    refresh()
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isCreating = false, createError = result.error)
                }
            }
        }
    }

    fun requestDelete(chat: ChatSummary) {
        _state.update { it.copy(pendingDelete = chat) }
    }

    fun dismissDelete() {
        _state.update { it.copy(pendingDelete = null) }
    }

    fun confirmDelete() {
        val chatId = _state.value.pendingDelete?.id ?: return
        viewModelScope.launch {
            when (val result = repository.deleteChat(chatId)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            chats = it.chats.filterNot { chat -> chat.id == chatId },
                            pendingDelete = null,
                            notice = UiText.Res(R.string.chat_deleted),
                        )
                    }
                }

                is ApiResult.Error -> _state.update {
                    it.copy(pendingDelete = null, error = result.error)
                }
            }
        }
    }

    fun requestRename(chat: ChatSummary) {
        _state.update { it.copy(pendingRename = chat, renameText = chat.title.orEmpty()) }
    }

    fun dismissRename() {
        _state.update { it.copy(pendingRename = null) }
    }

    fun onRenameTextChange(value: String) {
        _state.update { it.copy(renameText = value) }
    }

    fun confirmRename() {
        val chatId = _state.value.pendingRename?.id ?: return
        val title = _state.value.renameText.trim()
        if (title.isBlank()) return
        viewModelScope.launch {
            when (val result = repository.updateChat(chatId, title, null, null)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            chats = it.chats.map { chat ->
                                if (chat.id == chatId) result.data else chat
                            },
                            pendingRename = null,
                            notice = UiText.Res(R.string.chat_saved),
                        )
                    }
                }

                is ApiResult.Error -> _state.update {
                    it.copy(pendingRename = null, error = result.error)
                }
            }
        }
    }

    fun requestParticipants(chat: ChatSummary) {
        _state.update {
            it.copy(
                pendingParticipants = chat,
                manageParticipants = chat.members,
                manageQuery = "",
                manageSearchResults = emptyList(),
                manageSearchPerformed = false,
                isSearchingManageUsers = false,
                manageUserSearchError = null,
                manageError = null,
            )
        }
    }

    fun dismissParticipants() {
        _state.update {
            it.copy(
                pendingParticipants = null,
                manageParticipants = emptyList(),
                manageQuery = "",
                manageSearchResults = emptyList(),
                manageSearchPerformed = false,
                isSearchingManageUsers = false,
                manageUserSearchError = null,
                manageError = null,
                isSavingParticipants = false,
            )
        }
    }

    fun onManageParticipantQueryChange(value: String) {
        _state.update { it.copy(manageQuery = value, manageUserSearchError = null) }
    }

    fun searchManageUsers() {
        val query = _state.value.manageQuery.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isSearchingManageUsers = true,
                    manageSearchPerformed = true,
                    manageUserSearchError = null,
                )
            }
            when (val result = managerRepository.searchUsers(query)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        manageSearchResults = result.data,
                        isSearchingManageUsers = false,
                    )
                }

                is ApiResult.Error -> _state.update {
                    it.copy(
                        manageSearchResults = emptyList(),
                        isSearchingManageUsers = false,
                        manageUserSearchError = result.error,
                    )
                }
            }
        }
    }

    fun toggleManageParticipant(user: DirectoryUser) {
        _state.update { current ->
            val participants = if (current.manageParticipants.any { it.id == user.id }) {
                current.manageParticipants.filterNot { it.id == user.id }
            } else {
                current.manageParticipants + user
            }
            current.copy(manageParticipants = participants, manageError = null)
        }
    }

    fun confirmParticipants() {
        val chatId = _state.value.pendingParticipants?.id ?: return
        if (_state.value.isSavingParticipants) return
        val participantIds = _state.value.manageParticipants.map { it.id }
        if (participantIds.isEmpty()) {
            _state.update {
                it.copy(
                    manageError = UiError(
                        ErrorKind.VALIDATION,
                        message = UiText.Res(R.string.chat_create_validation_participants),
                    ),
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSavingParticipants = true, manageError = null) }
            when (val result = repository.updateChat(chatId, null, null, participantIds)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            chats = it.chats.map { chat ->
                                if (chat.id == chatId) result.data else chat
                            },
                            pendingParticipants = null,
                            manageParticipants = emptyList(),
                            manageQuery = "",
                            manageSearchResults = emptyList(),
                            manageSearchPerformed = false,
                            isSavingParticipants = false,
                            notice = UiText.Res(R.string.chat_participants_saved),
                        )
                    }
                }

                is ApiResult.Error -> _state.update {
                    it.copy(isSavingParticipants = false, manageError = result.error)
                }
            }
        }
    }

    private sealed interface SearchResult {
        val page: Int
        val totalElements: Long
        val hasNext: Boolean

        data class Chats(
            val items: List<ChatSummary>,
            override val page: Int,
            override val totalElements: Long,
            override val hasNext: Boolean,
        ) : SearchResult

        data class Messages(
            val items: List<ChatMessage>,
            override val page: Int,
            override val totalElements: Long,
            override val hasNext: Boolean,
        ) : SearchResult
    }

    private fun ChatPage.toChatsResult() = SearchResult.Chats(
        items = items,
        page = page,
        totalElements = totalElements,
        hasNext = hasNext,
    )

    private fun MessagePage.toMessagesResult() = SearchResult.Messages(
        items = items,
        page = page,
        totalElements = totalElements,
        hasNext = hasNext,
    )

    private fun <T, R> ApiResult<T>.mapData(transform: (T) -> R): ApiResult<R> = when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(data))
        is ApiResult.Error -> ApiResult.Error(error)
    }

    private enum class LoadMode { INITIAL, REFRESH, MORE }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
