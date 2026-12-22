package sonus.android.feature.concerts.list

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.ConcertRepository
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage
import sonus.android.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConcertListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial load fills list and requests first page`() = runTest {
        val repository = FakeConcertRepository()
        repository.responses.addLast(ApiResult.Success(page(0, "c1", "c2", hasNext = true)))

        val viewModel = ConcertListViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("c1", "c2"), state.concerts.map { it.id })
        assertEquals(listOf(0), repository.calls)
        assertEquals(20, repository.lastSize)
        assertTrue(state.hasNext)
        assertTrue(state.canLoadMore)
        assertFalse(state.isLoading)
        assertNull(state.error)
    }

    @Test
    fun `retry after error replaces state`() = runTest {
        val repository = FakeConcertRepository()
        repository.responses.addLast(ApiResult.Error(UiError(ErrorKind.NETWORK)))
        repository.responses.addLast(ApiResult.Success(page(0, "c1")))

        val viewModel = ConcertListViewModel(repository)
        advanceUntilIdle()
        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)
        assertTrue(viewModel.state.value.concerts.isEmpty())

        viewModel.retry()
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertEquals(listOf("c1"), viewModel.state.value.concerts.map { it.id })
        assertEquals(listOf(0, 0), repository.calls)
    }

    @Test
    fun `load more appends without duplicates and stops at last page`() = runTest {
        val repository = FakeConcertRepository()
        repository.responses.addLast(ApiResult.Success(page(0, "c1", "c2", hasNext = true)))
        repository.responses.addLast(ApiResult.Success(page(1, "c2", "c3")))

        val viewModel = ConcertListViewModel(repository)
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("c1", "c2", "c3"), viewModel.state.value.concerts.map { it.id })
        assertEquals(listOf(0, 1), repository.calls)
        assertFalse(viewModel.state.value.hasNext)
        assertFalse(viewModel.state.value.canLoadMore)
    }

    @Test
    fun `refresh replaces stale items`() = runTest {
        val repository = FakeConcertRepository()
        repository.responses.addLast(ApiResult.Success(page(0, "old")))
        repository.responses.addLast(ApiResult.Success(page(0, "fresh")))

        val viewModel = ConcertListViewModel(repository)
        advanceUntilIdle()
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf("fresh"), viewModel.state.value.concerts.map { it.id })
        assertFalse(viewModel.state.value.isRefreshing)
        assertEquals(listOf(0, 0), repository.calls)
    }

    private fun page(
        number: Int,
        vararg ids: String,
        hasNext: Boolean = false,
    ) = ConcertPage(
        items = ids.map { concert(it) },
        page = number,
        size = 20,
        totalElements = ids.size.toLong(),
        hasNext = hasNext,
    )

    private fun concert(id: String) = Concert(
        id = id,
        title = id,
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "PUBLISHED",
    )

    private class FakeConcertRepository : ConcertRepository {
        val responses = ArrayDeque<ApiResult<ConcertPage>>()
        val calls = mutableListOf<Int>()
        var lastSize: Int = 0
            private set

        override suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage> {
            calls += page
            lastSize = size
            return responses.removeFirst()
        }

        override suspend fun getConcert(concertId: String): ApiResult<Concert> =
            ApiResult.Error(UiError(ErrorKind.NOT_FOUND))
    }
}
