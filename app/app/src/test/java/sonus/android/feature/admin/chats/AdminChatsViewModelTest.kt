package sonus.android.feature.admin.chats

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.AdminRepository
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminChatsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<AdminRepository>(relaxed = true)

    @Test
    fun `initial state loads chat list`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1")), page = 0, totalElements = 1, totalPages = 1),
        )

        val viewModel = AdminChatsViewModel(repository)
        advanceUntilIdle()

        assertEquals(listOf("ch1"), viewModel.state.value.chats.map { it.id })
        assertEquals(AdminChatSearchMode.CHATS, viewModel.state.value.mode)
        assertNull(viewModel.state.value.error)
        coVerify(exactly = 1) { repository.getChats(0, 20) }
    }

    @Test
    fun `chat search appends next page without duplicates`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(ChatPage())
        coEvery { repository.searchChats("rock", 0, 20) } returns ApiResult.Success(
            ChatPage(
                items = listOf(chat("ch1")),
                page = 0,
                totalElements = 2,
                totalPages = 2,
                hasNext = true,
            ),
        )
        coEvery { repository.searchChats("rock", 1, 20) } returns ApiResult.Success(
            ChatPage(
                items = listOf(chat("ch2"), chat("ch1")),
                page = 1,
                totalElements = 2,
                totalPages = 2,
            ),
        )

        val viewModel = AdminChatsViewModel(repository)
        advanceUntilIdle()
        viewModel.onQueryChange(" rock ")
        viewModel.search(AdminChatSearchMode.CHATS)
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(
            listOf("ch1", "ch2"),
            viewModel.state.value.chats.map { it.id },
        )
        coVerify(exactly = 1) { repository.searchChats("rock", 0, 20) }
        coVerify(exactly = 1) { repository.searchChats("rock", 1, 20) }
    }

    @Test
    fun `message mode searches globally and blank query clears results`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(ChatPage())
        coEvery { repository.searchMessages("билет", null, 0, 20) } returns ApiResult.Success(
            MessagePage(
                items = listOf(message("m1")),
                page = 0,
                totalElements = 1,
                totalPages = 1,
            ),
        )

        val viewModel = AdminChatsViewModel(repository)
        advanceUntilIdle()
        viewModel.onQueryChange("билет")
        viewModel.selectMode(AdminChatSearchMode.MESSAGES)
        advanceUntilIdle()

        assertEquals(AdminChatSearchMode.MESSAGES, viewModel.state.value.mode)
        assertEquals(listOf("m1"), viewModel.state.value.messages.map { it.id })
        assertTrue(viewModel.state.value.chats.isEmpty())
        coVerify(exactly = 1) { repository.searchMessages("билет", null, 0, 20) }

        viewModel.onQueryChange(" ")
        viewModel.search(AdminChatSearchMode.MESSAGES)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.messages.isEmpty())
    }

    @Test
    fun `clear search returns to chats and error is shown`() = runTest {
        coEvery { repository.getChats(0, 20) } returnsMany listOf(
            ApiResult.Error(UiError(ErrorKind.NETWORK)),
            ApiResult.Success(ChatPage()),
        )

        val viewModel = AdminChatsViewModel(repository)
        advanceUntilIdle()
        assertEquals(ErrorKind.NETWORK, viewModel.state.value.error?.kind)

        viewModel.clearSearch()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(AdminChatSearchMode.CHATS, viewModel.state.value.mode)
        assertFalse(viewModel.state.value.isLoading)
        coVerify(exactly = 2) { repository.getChats(0, 20) }
    }

    private fun chat(id: String) = ChatSummary(
        id = id,
        type = "GROUP",
        title = "Чат $id",
        description = null,
        concert = null,
        createdBy = null,
        lastMessage = null,
    )

    private fun message(id: String) = ChatMessage(
        id = id,
        chatId = "ch1",
        sender = DirectoryUser(id = "u1", fullName = "Иван Иванов"),
        text = "Где билеты?",
        createdAt = "2026-06-12T18:00:00Z",
    )
}
