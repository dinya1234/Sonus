package sonus.android.feature.chat

import sonus.android.core.auth.SessionManager
import sonus.android.core.network.ApiResult
import sonus.android.core.realtime.ChatEventBus
import sonus.android.data.repository.ChatRepository
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.CreateChatDraft
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ChatRepository>(relaxed = true)
    private val managerRepository = mockk<ManagerRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val eventBus = mockk<ChatEventBus>(relaxed = true)

    init {
        every { eventBus.events } returns MutableSharedFlow()
        every { sessionManager.currentUser } returns User("u1", "a@a.ru", "Я", "Пользователь")
    }

    private fun viewModel(): ChatListViewModel =
        ChatListViewModel(repository, managerRepository, sessionManager, eventBus)

    @Test
    fun `initial load shows chats`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1"), chat("ch2")), page = 0, totalElements = 2),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("ch1", "ch2"), viewModel.state.value.chats.map { it.id })
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `load more appends older chats without duplicates`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1")), page = 0, hasNext = true),
        )
        coEvery { repository.getChats(1, 20) } returns ApiResult.Success(
            ChatPage(
                items = listOf(chat("ch1"), chat("ch2")),
                page = 1,
                hasNext = false,
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("ch1", "ch2"), viewModel.state.value.chats.map { it.id })
        coVerify(exactly = 1) { repository.getChats(1, 20) }
    }

    @Test
    fun `search uses trimmed query and clear resets list`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1")), page = 0),
        )
        coEvery { repository.searchChats("rock", 0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch2")), page = 0),
        )

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onQueryChange(" rock ")
        viewModel.search()
        advanceUntilIdle()

        assertEquals(listOf("ch2"), viewModel.state.value.chats.map { it.id })
        coVerify(exactly = 1) { repository.searchChats("rock", 0, 20) }

        viewModel.clearSearch()
        advanceUntilIdle()
        assertEquals(listOf("ch1"), viewModel.state.value.chats.map { it.id })
    }

    @Test
    fun `create direct chat opens it after success`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(ChatPage())
        coEvery { repository.createChat(any()) } returns ApiResult.Success(chat("ch3"))

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.showCreateDialog()
        viewModel.onPeerQueryChange("Иван")
        viewModel.selectPeer(DirectoryUser("u2", "Иван"))
        viewModel.createChat()
        advanceUntilIdle()

        assertEquals("ch3", viewModel.state.value.pendingOpenChatId)
        assertEquals(false, viewModel.state.value.showCreateDialog)
        val draft = slot<CreateChatDraft>()
        coVerify { repository.createChat(capture(draft)) }
        assertEquals("PRIVATE", draft.captured.type)
        assertEquals("u2", draft.captured.peerUserId)
    }

    @Test
    fun `message created event updates last message and unread`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1")), page = 0),
        )

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onChatEvent(
            sonus.android.domain.model.ChatEvent.MessageCreated(
                chatId = "ch1",
                message = message("m2"),
                at = "2026-11-26T12:00:00Z",
            ),
        )

        val updated = viewModel.state.value.chats.single()
        assertEquals("m2", updated.lastMessage?.id)
        assertEquals(3, updated.unreadCount)
    }

    @Test
    fun `delete removes chat from list`() = runTest {
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(chat("ch1"), chat("ch2")), page = 0),
        )
        coEvery { repository.deleteChat("ch1") } returns ApiResult.Success(Unit)

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.requestDelete(viewModel.state.value.chats.first())
        viewModel.confirmDelete()
        advanceUntilIdle()

        assertEquals(listOf("ch2"), viewModel.state.value.chats.map { it.id })
        assertNull(viewModel.state.value.pendingDelete)
        coVerify(exactly = 1) { repository.deleteChat("ch1") }
    }

    @Test
    fun `participants update sends full membership list`() = runTest {
        val original = chat("ch1")
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(original), page = 0),
        )
        val third = DirectoryUser("u3", "Пётр")
        coEvery { managerRepository.searchUsers("Пётр") } returns
            ApiResult.Success(listOf(third))
        coEvery {
            repository.updateChat(
                "ch1",
                null,
                null,
                listOf("u1", "u2", "u3"),
            )
        } returns ApiResult.Success(original.copy(members = original.members + third))

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.requestParticipants(original)
        viewModel.onManageParticipantQueryChange("Пётр")
        viewModel.searchManageUsers()
        advanceUntilIdle()
        viewModel.toggleManageParticipant(third)
        viewModel.confirmParticipants()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repository.updateChat("ch1", null, null, listOf("u1", "u2", "u3"))
        }
        assertEquals(3, viewModel.state.value.chats.single().members.size)
        assertNull(viewModel.state.value.pendingParticipants)
    }

    @Test
    fun `participant removal is saved as new full list`() = runTest {
        val original = chat("ch1")
        coEvery { repository.getChats(0, 20) } returns ApiResult.Success(
            ChatPage(items = listOf(original), page = 0),
        )
        coEvery {
            repository.updateChat("ch1", null, null, listOf("u1"))
        } returns ApiResult.Success(original.copy(members = listOf(DirectoryUser("u1", "Я"))))

        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.requestParticipants(original)
        viewModel.toggleManageParticipant(DirectoryUser("u2", "Иван"))
        viewModel.confirmParticipants()
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.updateChat("ch1", null, null, listOf("u1")) }
        assertEquals(1, viewModel.state.value.chats.single().members.size)
    }

    private fun chat(id: String) = ChatSummary(
        id = id,
        type = "GROUP",
        title = "Чат $id",
        description = null,
        concert = null,
        createdBy = null,
        members = listOf(DirectoryUser("u1", "Я"), DirectoryUser("u2", "Иван")),
        lastMessage = null,
        unreadCount = 2,
    )

    private fun message(id: String) = ChatMessage(
        id = id,
        chatId = "ch1",
        sender = DirectoryUser("u2", "Иван"),
        text = "Новое сообщение",
        createdAt = "2026-11-26T12:00:00Z",
    )
}
