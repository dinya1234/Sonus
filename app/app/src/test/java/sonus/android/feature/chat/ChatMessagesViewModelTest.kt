package sonus.android.feature.chat

import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.realtime.ChatEventBus
import sonus.android.core.realtime.ChatRealtimeManager
import sonus.android.data.repository.ChatRepository
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.ChatEvent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.MessagePage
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatMessagesViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<ChatRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)
    private val realtime = mockk<ChatRealtimeManager>(relaxed = true)
    private val eventBus = mockk<ChatEventBus>(relaxed = true)

    init {
        every { eventBus.events } returns MutableSharedFlow()
        every { sessionManager.currentUser } returns User("u1", "a@a.ru", "Я", "Пользователь")
        baseline()
    }

    private fun baseline() {
        coEvery { repository.getChat("ch1") } returns ApiResult.Success(chat())
        coEvery { repository.getPresence("ch1") } returns ApiResult.Success(emptyList())
        coEvery { repository.markChatRead("ch1") } returns ApiResult.Success(chat(unread = 0))
        coEvery { repository.sendTyping("ch1", any()) } returns ApiResult.Success(Unit)
    }

    private fun viewModel(): ChatMessagesViewModel =
        ChatMessagesViewModel(repository, sessionManager, realtime, eventBus)

    @Test
    fun `load reverses history for UI and keeps server order in state`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(items = listOf(message("m3"), message("m2"), message("m1")), page = 0),
        )

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()

        assertEquals(
            listOf("m3", "m2", "m1"),
            viewModel.state.value.messages.map { it.id },
        )
        assertEquals(
            listOf("m1", "m2", "m3"),
            viewModel.state.value.visibleMessages.map { it.id },
        )
        coVerify(exactly = 1) { realtime.start("ch1") }
        coVerify(atLeast = 1) { repository.markChatRead("ch1") }
    }

    @Test
    fun `load more appends older page without duplicates`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(
                items = listOf(message("m3")),
                page = 0,
                hasNext = true,
            ),
        )
        coEvery { repository.getMessages("ch1", 1, 20) } returns ApiResult.Success(
            MessagePage(items = listOf(message("m2"), message("m3")), page = 1),
        )

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        assertEquals(listOf("m3", "m2"), viewModel.state.value.messages.map { it.id })
        assertEquals(0, viewModel.state.value.chat?.unreadCount)
    }

    @Test
    fun `send message inserts newest and clears draft`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())
        coEvery { repository.sendMessage("ch1", "Привет") } returns ApiResult.Success(message("m1"))

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onDraftChange(" Привет ")
        viewModel.send()
        advanceUntilIdle()

        assertEquals(listOf("m1"), viewModel.state.value.messages.map { it.id })
        assertEquals("", viewModel.state.value.draft)
        assertNull(viewModel.state.value.sendError)
        coVerify(exactly = 1) { repository.sendMessage("ch1", "Привет") }
    }

    @Test
    fun `send with attachments uses multipart repository call`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())
        coEvery {
            repository.sendMessageWithAttachments("ch1", "файл", any())
        } returns ApiResult.Success(message("m1"))

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onDraftChange("файл")
        viewModel.addAttachments(listOf(AttachmentDraft("content://1", "a.txt")))
        viewModel.send()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.attachments.isEmpty())
        coVerify(exactly = 1) {
            repository.sendMessageWithAttachments("ch1", "файл", any())
        }
    }

    @Test
    fun `typing and presence events update state and ignore self`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onChatEvent(ChatEvent.TypingStarted("ch1", "u1"))
        viewModel.onChatEvent(ChatEvent.TypingStarted("ch1", "u2"))
        viewModel.onChatEvent(ChatEvent.UserOnline("ch1", "u2"))

        assertEquals(setOf("u2"), viewModel.state.value.typingUsers.keys)
        assertEquals(true, viewModel.state.value.presence["u2"]?.online)
        viewModel.onChatEvent(ChatEvent.TypingStopped("ch1", "u2"))
        assertTrue(viewModel.state.value.typingUsers.isEmpty())
    }

    @Test
    fun `message events apply create update and delete`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(
            MessagePage(items = listOf(message("m2")), page = 0),
        )
        coEvery { repository.updateMessage("ch1", "m1", "Правка") } returns
            ApiResult.Success(message("m1").copy(text = "Правка"))
        coEvery { repository.deleteMessage("ch1", "m1") } returns ApiResult.Success(Unit)

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onChatEvent(ChatEvent.MessageCreated("ch1", message("m1")))
        advanceUntilIdle()
        assertEquals(listOf("m1", "m2"), viewModel.state.value.messages.map { it.id })

        viewModel.startEdit(viewModel.state.value.messages.first())
        viewModel.onEditingTextChange("Правка")
        viewModel.saveEdit()
        advanceUntilIdle()
        assertEquals("Правка", viewModel.state.value.messages.first().text)

        viewModel.requestDelete(viewModel.state.value.messages.first())
        viewModel.confirmDelete()
        advanceUntilIdle()
        assertEquals(listOf("m2"), viewModel.state.value.messages.map { it.id })
    }

    @Test
    fun `draft change sends typing start and debounced stop`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onDraftChange("привет")
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.sendTyping("ch1", true) }
        coVerify(exactly = 1) { repository.sendTyping("ch1", false) }
    }

    @Test
    fun `oversized attachment is rejected with dismissible error`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.addAttachments(
            listOf(
                AttachmentDraft("content://1", "small.txt", sizeBytes = 1024),
                AttachmentDraft("content://2", "huge.zip", sizeBytes = 21L * 1024 * 1024),
            ),
        )

        assertEquals(listOf("content://1"), viewModel.state.value.attachments.map { it.uri })
        assertEquals(
            sonus.android.R.string.message_attachment_too_large,
            (viewModel.state.value.attachmentError as sonus.android.core.ui.UiText.Res).id,
        )
        viewModel.dismissAttachmentError()
        assertNull(viewModel.state.value.attachmentError)
    }

    @Test
    fun `send error is shown and can be dismissed`() = runTest {
        coEvery { repository.getMessages("ch1", 0, 20) } returns ApiResult.Success(MessagePage())
        coEvery { repository.sendMessage("ch1", "ошибка") } returns
            ApiResult.Error(UiError(ErrorKind.NETWORK))

        val viewModel = viewModel()
        viewModel.load("ch1")
        advanceUntilIdle()
        viewModel.onDraftChange("ошибка")
        viewModel.send()
        advanceUntilIdle()

        assertEquals(ErrorKind.NETWORK, viewModel.state.value.sendError?.kind)
        viewModel.dismissSendError()
        assertNull(viewModel.state.value.sendError)
    }

    private fun chat(unread: Int = 2) = ChatSummary(
        id = "ch1",
        type = "GROUP",
        title = "Группа",
        description = null,
        concert = null,
        createdBy = null,
        members = listOf(DirectoryUser("u1", "Я"), DirectoryUser("u2", "Иван")),
        lastMessage = null,
        unreadCount = unread,
    )

    private fun message(id: String) = ChatMessage(
        id = id,
        chatId = "ch1",
        sender = DirectoryUser("u2", "Иван"),
        text = "Сообщение $id",
        createdAt = "2026-11-26T10:00:00Z",
    )
}
