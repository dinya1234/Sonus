package sonus.android.core.realtime

import sonus.android.domain.model.ChatEvent
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatEventParserTest {

    private val parser = ChatEventParser(Json { ignoreUnknownKeys = true })

    @Test
    fun `parses message created with nested message`() {
        val event = parser.parse(
            """
            {"type":"MESSAGE_CREATED","chatId":"ch1","at":"2026-11-26T10:00:00Z",
             "message":{"id":"m1","chatId":"ch1","sender":{"id":"u2","firstName":"Иван",
             "lastName":"Иванов"},"text":"Привет","createdAt":"2026-11-26T10:00:00Z"}}
            """.trimIndent(),
        )

        val created = event as ChatEvent.MessageCreated
        assertEquals("ch1", created.chatId)
        assertEquals("m1", created.message.id)
        assertEquals("Привет", created.message.text)
        assertEquals("2026-11-26T10:00:00Z", created.at)
    }

    @Test
    fun `parses message updated and deleted`() {
        val updated = parser.parse(
            """
            {"type":"MESSAGE_UPDATED","chatId":"ch1","messageId":"m1","message":
             {"id":"m1","chatId":"ch1","sender":{"id":"u2","firstName":"Иван","lastName":"И"},
             "text":"Правка","createdAt":"2026-11-26T10:00:00Z"}}
            """.trimIndent(),
        )
        val deleted = parser.parse(
            """{"type":"MESSAGE_DELETED","chatId":"ch1","messageId":"m1"}""",
        )

        assertEquals("Правка", (updated as ChatEvent.MessageUpdated).message.text)
        assertEquals("m1", (deleted as ChatEvent.MessageDeleted).messageId)
    }

    @Test
    fun `parses read event and aliases`() {
        val read = parser.parse(
            """{"type":"MESSAGE_READ","chatId":"ch1","userId":"u3","messageId":"m1"}""",
        )
        val chatRead = parser.parse(
            """{"type":"CHAT_READ","chatId":"ch1","userId":"u3"}""",
        )

        assertEquals("u3", (read as ChatEvent.MessageRead).userId)
        assertEquals("m1", read.messageId)
        assertTrue(chatRead is ChatEvent.MessageRead)
    }

    @Test
    fun `parses typing events`() {
        val started = parser.parse(
            """{"type":"TYPING_STARTED","chatId":"ch1","userId":"u2"}""",
        )
        val stopped = parser.parse(
            """{"type":"TYPING_STOPPED","chatId":"ch1","userId":"u2"}""",
        )

        assertEquals("u2", (started as ChatEvent.TypingStarted).userId)
        assertEquals("u2", (stopped as ChatEvent.TypingStopped).userId)
    }

    @Test
    fun `parses presence events`() {
        val online = parser.parse(
            """{"type":"USER_ONLINE","chatId":"ch1","userId":"u2","online":true}""",
        )
        val offline = parser.parse(
            """{"type":"USER_OFFLINE","userId":"u2","online":false,"at":"2026-11-26T10:00:00Z"}""",
        )

        assertTrue(online is ChatEvent.UserOnline)
        assertEquals("u2", (offline as ChatEvent.UserOffline).userId)
        assertNull(offline.chatId)
    }

    @Test
    fun `drops unknown type and malformed json`() {
        assertNull(parser.parse("""{"type":"SOMETHING_NEW","chatId":"ch1"}"""))
        assertNull(parser.parse("{not json"))
        assertNull(parser.parse("""{"chatId":"ch1"}"""))
    }

    @Test
    fun `drops incomplete required fields`() {
        assertNull(parser.parse("""{"type":"MESSAGE_CREATED","chatId":"ch1"}"""))
        assertNull(parser.parse("""{"type":"TYPING_STARTED","chatId":"ch1"}"""))
        assertNull(parser.parse("""{"type":"MESSAGE_DELETED","chatId":"ch1"}"""))
    }
}
