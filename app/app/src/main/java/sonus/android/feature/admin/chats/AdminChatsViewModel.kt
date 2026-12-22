package sonus.android.feature.admin.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.MessagePage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

enum class AdminChatSearchMode { CHATS, MESSAGES }

data class AdminChatsUiState(
    val mode: AdminChatSearchMode = AdminChatSearchMode.CHATS,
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
) {
    val canLoadMore: Boolean
        get() = hasNext && !isLoadingMore && !isRefreshing && error == null &&
            (mode == AdminChatSearchMode.CHATS || query.isNotBlank())
}

@HiltViewModel
class AdminChatsViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminChatsUiState())
    val state: StateFlow<AdminChatsUiState> = _state.asStateFlow()

    private val loadMutex = Mutex()
    private var generation = 0

    init {
        load(AdminChatSearchMode.CHATS, LoadMode.INITIAL, generation)
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun selectMode(mode: AdminChatSearchMode) {
        if (_state.value.mode == mode) return
        _state.update { it.copy(mode = mode) }
        search(mode)
    }

    fun search(mode: AdminChatSearchMode = _state.value.mode) {
        generation++
        _state.update { it.copy(mode = mode) }
        load(mode, LoadMode.INITIAL, generation)
    }

    fun refresh() = load(_state.value.mode, LoadMode.REFRESH, generation)

    fun retry() = load(
        _state.value.mode,
        if (hasItems()) LoadMode.REFRESH else LoadMode.INITIAL,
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
                mode = AdminChatSearchMode.CHATS,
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
        load(AdminChatSearchMode.CHATS, LoadMode.INITIAL, generation)
    }

    private fun hasItems(): Boolean = with(_state.value) {
        when (mode) {
            AdminChatSearchMode.CHATS -> chats.isNotEmpty()
            AdminChatSearchMode.MESSAGES -> messages.isNotEmpty()
        }
    }

    private fun load(
        searchMode: AdminChatSearchMode,
        loadMode: LoadMode,
        requestGeneration: Int,
    ) {
        viewModelScope.launch {
            loadMutex.withLock {
                val query = _state.value.query.trim()
                if (searchMode == AdminChatSearchMode.MESSAGES && query.isBlank()) {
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
                val result: ApiResult<SearchResult> = when (searchMode) {
                    AdminChatSearchMode.CHATS -> if (query.isBlank()) {
                        repository.getChats(page, PAGE_SIZE).mapData { it.toChatsResult() }
                    } else {
                        repository.searchChats(query, page, PAGE_SIZE)
                            .mapData { it.toChatsResult() }
                    }

                    AdminChatSearchMode.MESSAGES -> repository.searchMessages(
                        query = query,
                        chatId = null,
                        page = page,
                        size = PAGE_SIZE,
                    ).mapData { it.toMessagesResult() }
                }
                if (requestGeneration != generation) return@launch
                applyResult(searchMode, loadMode, result)
            }
        }
    }

    private fun applyResult(
        searchMode: AdminChatSearchMode,
        loadMode: LoadMode,
        result: ApiResult<SearchResult>,
    ) {
        _state.update { current ->
            when (result) {
                is ApiResult.Success -> {
                    val data = result.data
                    val chats = if (searchMode == AdminChatSearchMode.CHATS &&
                        data is SearchResult.Chats
                    ) {
                        if (loadMode == LoadMode.MORE) {
                            (current.chats + data.items).distinctBy { it.id }
                        } else {
                            data.items
                        }
                    } else {
                        emptyList()
                    }
                    val messages = if (searchMode == AdminChatSearchMode.MESSAGES &&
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
