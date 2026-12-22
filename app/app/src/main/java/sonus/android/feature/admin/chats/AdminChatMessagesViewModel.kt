package sonus.android.feature.admin.chats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.ChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class AdminChatMessagesUiState(
    val messages: List<ChatMessage> = emptyList(),
    val query: String = "",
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
        get() = hasNext && !isLoadingMore && !isRefreshing && !isLoading && error == null
}

@HiltViewModel
class AdminChatMessagesViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AdminChatMessagesUiState())
    val state: StateFlow<AdminChatMessagesUiState> = _state.asStateFlow()

    private val loadMutex = Mutex()
    private var chatId: String = ""
    private var generation = 0

    fun load(chatId: String) {
        this.chatId = chatId
        generation++
        _state.update { it.copy(query = "") }
        load(Mode.INITIAL, generation)
    }

    fun refresh() = load(Mode.REFRESH, generation)

    fun retry() = load(if (_state.value.messages.isEmpty()) Mode.INITIAL else Mode.REFRESH, generation)

    fun retryMore() = load(Mode.MORE, generation)

    fun loadMore() {
        if (_state.value.canLoadMore) load(Mode.MORE, generation)
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isBlank() || chatId.isBlank()) return
        generation++
        load(Mode.SEARCH, generation)
    }

    fun clearSearch() {
        generation++
        _state.update { it.copy(query = "") }
        load(Mode.INITIAL, generation)
    }

    private fun load(mode: Mode, requestGeneration: Int) {
        if (chatId.isBlank()) return
        viewModelScope.launch {
            loadMutex.withLock {
                _state.update { current ->
                    when (mode) {
                        Mode.INITIAL -> current.copy(isLoading = true, error = null)
                        Mode.REFRESH, Mode.SEARCH -> current.copy(
                            isRefreshing = true,
                            error = null,
                        )
                        Mode.MORE -> current.copy(isLoadingMore = true, loadMoreError = null)
                    }
                }
                val page = if (mode == Mode.MORE) _state.value.page + 1 else 0
                val query = _state.value.query.trim()
                val result = if (mode == Mode.SEARCH) {
                    repository.searchMessages(query, chatId, page, PAGE_SIZE)
                } else {
                    repository.getMessages(chatId, page, PAGE_SIZE)
                }
                if (requestGeneration != generation) return@launch
                _state.update { current ->
                    when (result) {
                        is ApiResult.Success -> {
                            val messages = if (mode == Mode.MORE) {
                                (current.messages + result.data.items).distinctBy { it.id }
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

                        is ApiResult.Error -> when (mode) {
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

    private enum class Mode { INITIAL, REFRESH, SEARCH, MORE }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
