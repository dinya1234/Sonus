package sonus.android

import sonus.android.data.remote.dto.BooleanFlagRequest
import sonus.android.data.remote.dto.ChatResponseDto
import sonus.android.data.remote.dto.MessagePageResponseDto
import sonus.android.data.remote.dto.UserResponseDto
import sonus.android.data.remote.toDomain
import sonus.android.data.remote.toMessagePage
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage4MappersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

    @Test
    fun `admin user flags and boolean body follow contract`() {
        val user = json.decodeFromString<UserResponseDto>(
            """
            {"id":"u1","email":"admin@example.com","firstName":"Иван","lastName":"Петров",
             "isManager":true,"isAdmin":true,"isBlocked":false,"unknown":"ignored"}
            """.trimIndent(),
        ).toDomain()

        assertTrue(user.isManager)
        assertTrue(user.isAdmin)
        assertEquals(false, user.isBlocked)
        assertEquals("""{"value":true}""", json.encodeToString(BooleanFlagRequest(true)))
    }

    @Test
    fun `chat response maps nested concert sender and last message`() {
        val chat = json.decodeFromString<ChatResponseDto>(
            """
            {
              "id":"ch1","type":"GROUP","title":"Фестиваль",
              "concert":{"id":"c1","title":"Rock","city":"Москва","venue":"Клуб",
                         "startsAt":"2026-06-12T18:00:00Z","status":"PUBLISHED"},
              "members":[{"id":"u1","firstName":"Иван","lastName":"Петров"}],
              "lastMessage":{"id":"m1","chatId":"ch1",
                             "sender":{"id":"u1","firstName":"Иван","lastName":"Петров"},
                             "text":"Привет","attachments":[],
                             "createdAt":"2026-06-12T18:00:00Z"},
              "unreadCount":2
            }
            """.trimIndent(),
        ).toDomain()

        assertEquals("Rock", chat.concert?.title)
        assertEquals("Иван Петров", chat.members.single().fullName)
        assertEquals("m1", chat.lastMessage?.id)
        assertEquals(2, chat.unreadCount)
    }

    @Test
    fun `message page keeps server order newest first`() {
        val page = json.decodeFromString<MessagePageResponseDto>(
            """
            {"items":[
              {"id":"m2","chatId":"ch1","sender":{"id":"u1","firstName":"Иван","lastName":"Петров"},
               "text":"новое","createdAt":"2026-06-12T19:00:00Z"},
              {"id":"m1","chatId":"ch1","sender":{"id":"u1","firstName":"Иван","lastName":"Петров"},
               "text":"старое","createdAt":"2026-06-12T18:00:00Z"}],
             "page":0,"size":20,"totalElements":2,"totalPages":1,"hasNext":false}
            """.trimIndent(),
        ).toMessagePage()

        assertEquals(listOf("m2", "m1"), page.items.map { it.id })
        assertEquals(2L, page.totalElements)
    }
}
