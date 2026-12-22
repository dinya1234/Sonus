package sonus.android.feature.concerts.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ConcertRepository
import sonus.android.domain.ConcertListReducer
import sonus.android.domain.model.Concert
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject

data class ConcertListUiState(
    val concerts: List<Concert> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: UiError? = null,
    val loadMoreError: UiError? = null,
    val page: Int = 0,
    val totalElements: Long = 0,
    val hasNext: Boolean = false,
) {
    val canLoadMore: Boolean
        get() = hasNext && !isLoadingMore && !isRefreshing && error == null
}

@HiltViewModel
class ConcertListViewModel @Inject constructor(
    private val repository: ConcertRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ConcertListUiState())
    val state: StateFlow<ConcertListUiState> = _state.asStateFlow()

    private val loadMutex = Mutex()
    private var screenShownOnce = false

    init {
        load(Mode.INITIAL)
    }

    fun onScreenShown() {
        if (!screenShownOnce) {
            screenShownOnce = true
            return
        }
        refresh()
    }

    fun refresh() {
        load(Mode.REFRESH)
    }

    fun retry() {
        load(if (_state.value.concerts.isEmpty()) Mode.INITIAL else Mode.REFRESH)
    }

    fun loadMore() {
        if (_state.value.canLoadMore) load(Mode.MORE)
    }

    private fun load(mode: Mode) {
        viewModelScope.launch {
            if (!loadMutex.tryLock()) return@launch
            try {
                _state.update { current ->
                    when (mode) {
                        Mode.INITIAL -> current.copy(isLoading = true, error = null)
                        Mode.REFRESH -> current.copy(isRefreshing = true, error = null)
                        Mode.MORE -> current.copy(isLoadingMore = true, loadMoreError = null)
                    }
                }
                val page = if (mode == Mode.MORE) _state.value.page + 1 else 0
                when (val result = repository.getConcerts(page, PAGE_SIZE)) {
                    is ApiResult.Success -> _state.update { current ->
                        val items = if (mode == Mode.MORE) {
                            ConcertListReducer.append(current.concerts, result.data)
                        } else {
                            result.data.items
                        }
                        current.copy(
                            concerts = items,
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
            } finally {
                loadMutex.unlock()
            }
        }
    }

    private enum class Mode { INITIAL, REFRESH, MORE }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
