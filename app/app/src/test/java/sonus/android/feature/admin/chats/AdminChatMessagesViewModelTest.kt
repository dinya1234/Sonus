package sonus.android.feature.admin.chats

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.MessagePage
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminChatMessagesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<AdminRepository>(relaxed = true)

    @Test
    fun `load keeps server order newest first`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(
                items = listOf(message("m2"), message("m1")),
                page = 0,
                totalElements = 2,
                totalPages = 1,
            ),
        )

        val viewModel = AdminChatMessagesViewModel(repository)
        viewModel.load("ch1")
        advanceUntilIdle()

        assertEquals(listOf("m2", "m1"), viewModel.state.value.messages.map { it.id })
        assertNull(viewModel.state.value.error)
        coVerify(exactly = 1) { repository.getMessages("ch1", 0, 20) }
    }

    @Test
    fun `load more appends older page without duplicates`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(
                items = listOf(message("m3")),
                page = 0,
                totalElements = 2,
                totalPages = 2,
                hasNext = true,
            ),
        )
        coEvery { repository.getMessages("ch1", 1, 20) } returns ApiResult.Success(
            MessagePage(
                items = listOf(message("m2"), message("m3")),
                page = 1,
                totalElements = 2,
                totalPages = 2,
            ),
        )

        val viewModel = AdminChatMessagesViewModel(repository)
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("m3", "m2"), viewModel.state.value.messages.map { it.id })
        coVerify(exactly = 1) { repository.getMessages("ch1", 1, 20) }
    }

    @Test
    fun `search uses chat id and replaces results`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(items = listOf(message("m1")), page = 0, totalElements = 1, totalPages = 1),
        )
        coEvery { repository.searchMessages("билет", "ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(items = listOf(message("m2")), page = 0, totalElements = 1, totalPages = 1),
        )

        val viewModel = AdminChatMessagesViewModel(repository)
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onQueryChange(" билет ")
        viewModel.search()
        advanceUntilIdle()

        assertEquals(listOf("m2"), viewModel.state.value.messages.map { it.id })
        coVerify(exactly = 1) { repository.searchMessages("билет", "ch1", 0, 20) }

        viewModel.clearSearch()
        advanceUntilIdle()
        assertEquals(listOf("m1"), viewModel.state.value.messages.map { it.id })
        assertEquals("", viewModel.state.value.query)
    }

    @Test
    fun `error is shown and retry reloads messages`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returnsMany listOf(
            ApiResult.Error(UiError(ErrorKind.NETWORK)),
            ApiResult.Success(
                MessagePage(
                    items = listOf(message("m1")),
                    page = 0,
                    totalElements = 1,
                    totalPages = 1,
                ),
            ),
        )

        val viewModel = AdminChatMessagesViewModel(repository)
        viewModel.load("ch1")
        advanceUntilIdle()
        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)

        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(listOf("m1"), viewModel.state.value.messages.map { it.id })
        coVerify(exactly = 2) { repository.getMessages("ch1", 0, 20) }
    }

    private fun message(id: String) = ChatMessage(
        id = id,
        chatId = "ch1",
        sender = DirectoryUser(id = "u1", fullName = "Иван Иванов"),
        text = "Сообщение $id",
        createdAt = "2026-06-12T18:00:00Z",
    )
}
