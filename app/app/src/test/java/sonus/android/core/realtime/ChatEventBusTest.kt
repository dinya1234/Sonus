package sonus.android.core.realtime

import sonus.android.domain.model.ChatEvent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.DirectoryUser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatEventBusTest {

    private val bus = ChatEventBus()

    @Test
    fun `websocket and push duplicates by message id are emitted once`() = runTest {
        val events = mutableListOf<ChatEvent>()
        launch { bus.events.take(1).toList(events) }
        yield()

        assertTrue(bus.publish(messageCreated("m1")))
        assertFalse(bus.publish(ChatEvent.MessageNotification("ch1", "m1")))
        advanceUntilIdle()

        assertEquals(1, events.size)
        assertTrue(events.single() is ChatEvent.MessageCreated)
    }

    @Test
    fun `different event types with same message id are not collapsed`() = runTest {
        val events = mutableListOf<ChatEvent>()
        launch { bus.events.take(2).toList(events) }
        yield()

        bus.publish(messageCreated("m1"))
        bus.publish(ChatEvent.MessageDeleted("ch1", "m1"))
        advanceUntilIdle()

        assertEquals(2, events.size)
        assertTrue(events[1] is ChatEvent.MessageDeleted)
    }

    private fun messageCreated(id: String) = ChatEvent.MessageCreated(
        chatId = "ch1",
        message = ChatMessage(
            id = id,
            chatId = "ch1",
            sender = DirectoryUser("u2", "Иван"),
            text = "Привет",
            createdAt = "2026-11-26T10:00:00Z",
        ),
    )
}
