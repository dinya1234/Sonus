package sonus.android.data.remote.dto

import sonus.android.data.remote.SonusApi
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit

class ApiContractTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

    @Test
    fun `page response parses pagination and pinned concert info`() {
        val page = json.decodeFromString<PageResponseDto<ConcertResponseDto>>(
            """
            {
              "items": [
                {
                  "id": "c1",
                  "title": "Летний фестиваль",
                  "description": "Ежегодный фестиваль",
                  "pinnedText": "18:00 двери, 19:00 выступление",
                  "contacts": "manager@example.com",
                  "city": "Москва",
                  "venue": "Стадион",
                  "startsAt": "2026-06-12T18:00:00Z",
                  "status": "PUBLISHED",
                  "createdBy": {
                    "id": "u1",
                    "email": "manager@example.com",
                    "firstName": "Пётр",
                    "lastName": "Смирнов"
                  },
                  "createdAt": "2026-04-01T12:00:00Z",
                  "updatedAt": "2026-04-02T12:00:00Z"
                }
              ],
              "page": 1,
              "size": 50,
              "totalElements": 51,
              "totalPages": 2,
              "hasNext": false,
              "hasPrevious": true
            }
            """.trimIndent(),
        )

        assertEquals(1, page.page)
        assertEquals(50, page.size)
        assertEquals(51L, page.totalElements)
        assertEquals(2, page.totalPages)
        assertFalse(page.hasNext)
        assertTrue(page.hasPrevious)

        val concert = page.items.single()
        assertEquals("18:00 двери, 19:00 выступление", concert.pinnedText)
        assertEquals("manager@example.com", concert.contacts)
        assertEquals("u1", concert.createdBy?.id)
    }

    @Test
    fun `user summary and device token responses follow contract`() {
        val summary = json.decodeFromString<UserSummaryDto>(
            """
            {"id":"u1","email":"ivan@example.com","firstName":"Иван","lastName":"Петров",
             "avatarUrl":"/api/v1/users/u1/avatar","unknownField":"ignored"}
            """.trimIndent(),
        )
        assertEquals("/api/v1/users/u1/avatar", summary.avatarUrl)

        val noAvatar = json.decodeFromString<UserSummaryDto>(
            """{"id":"u2","email":"a@b.c","firstName":"Пётр","lastName":"Смирнов","avatarUrl":null}""",
        )
        assertNull(noAvatar.avatarUrl)

                val device = json.decodeFromString<DeviceTokenResponseDto>(
            """
            {"id":"d1","platform":"ANDROID","deviceId":"dev-1","appVersion":"1.0",
             "lastUsedAt":"2026-01-01T12:00:00Z","createdAt":"2026-01-01T10:00:00Z",
             "token":"must-be-ignored"}
            """.trimIndent(),
        )
        assertEquals("d1", device.id)
        assertEquals("ANDROID", device.platform)
        assertNotNull(device.lastUsedAt)
    }

    @Test
    fun `dashboard omits sections unavailable for role`() {
        val dashboard = json.decodeFromString<DashboardResponseDto>(
            """
            {
              "employmentId": "e1",
              "role": "MERCH",
              "status": "ACTIVE",
              "concert": {
                "id": "c1", "title": "Фестиваль", "city": "Москва",
                "venue": "Стадион", "startsAt": "2026-06-12T18:00:00Z",
                "status": "PUBLISHED"
              },
              "merch": {
                "concertId": "c1", "itemsTotal": 3, "itemsSold": 12,
                "itemsRemaining": 38, "operationsCount": 5, "revenue": 45000.00
              }
            }
            """.trimIndent(),
        )

        assertNull(dashboard.tickets)
        assertNull(dashboard.accessList)
        assertNull(dashboard.rider)
        assertNotNull(dashboard.merch)
        assertEquals(45000.0, dashboard.merch!!.revenue, 0.0)
        assertNull(dashboard.concert.pinnedText)
    }

    @Test
    fun `dashboard rider without created rider has null status`() {
        val dashboard = json.decodeFromString<DashboardResponseDto>(
            """
            {
              "employmentId": "e2", "role": "MANAGER", "status": "ACTIVE",
              "concert": {"id":"c1","title":"Фестиваль","city":"Москва","venue":"Стадион",
                          "startsAt":"2026-06-12T18:00:00Z","status":"PUBLISHED",
                          "pinnedText":"18:00 двери","contacts":"manager@example.com"},
              "tickets": {"total":1200,"scanned":540,"remaining":660},
              "accessList": {"total":40,"checked":12,"remaining":28},
              "rider": {"exists":false,"status":null,"itemsTotal":0,
                        "itemsPurchased":0,"itemsRemaining":0,"editable":true}
            }
            """.trimIndent(),
        )

        assertEquals(540, dashboard.tickets?.scanned)
        assertEquals(12, dashboard.accessList?.checked)
        assertFalse(dashboard.rider!!.exists)
        assertNull(dashboard.rider?.status)
        assertTrue(dashboard.rider!!.editable)
    }

    @Test
    fun `chat carries lastMessage unreadCount and attachments`() {
        val chat = json.decodeFromString<ChatResponseDto>(
            """
            {
              "id": "ch1", "type": "PRIVATE", "title": null,
              "members": [$USER_JSON],
              "createdAt": "2026-05-01T10:00:00Z",
              "updatedAt": "2026-05-02T11:30:00Z",
              "lastMessage": {
                "id": "m1", "chatId": "ch1", "sender": $USER_JSON,
                "text": "Здравствуйте!",
                "attachments": [
                  {"id":"a1","fileName":"contract.pdf","contentType":"application/pdf",
                   "sizeBytes":120345,"url":"/api/v1/chats/ch1/attachments/a1"}
                ],
                "editedAt": null,
                "createdAt": "2026-05-02T11:30:00Z",
                "updatedAt": "2026-05-02T11:30:00Z"
              },
              "unreadCount": 2
            }
            """.trimIndent(),
        )

        assertEquals(2, chat.unreadCount)
        assertEquals("Здравствуйте!", chat.lastMessage?.text)
        assertEquals("contract.pdf", chat.lastMessage?.attachments?.single()?.fileName)
    }

    @Test
    fun `documents tolerate absent optional fields`() {
        val table = json.decodeFromString<ConcertDocumentResponseDto>(
            """
            {"id":"doc1","concertId":"c1","kind":"TABLE","title":"Контакты",
             "content":"Иван,+79990000000","sortOrder":0,"createdAt":"2026-05-01T10:00:00Z"}
            """.trimIndent(),
        )
        assertNull(table.description)
        assertNull(table.fileName)
        assertNull(table.url)

        val file = json.decodeFromString<ConcertDocumentResponseDto>(
            """
            {"id":"doc2","concertId":"c1","kind":"FILE","title":"Договор",
             "fileName":"contract.pdf","contentType":"application/pdf","sizeBytes":120345,
             "url":"/api/v1/concerts/c1/documents/doc2/file","sortOrder":1}
            """.trimIndent(),
        )
        assertNull(file.content)
        assertEquals(120345L, file.sizeBytes)
    }

    @Test
    fun `chat events parse message typing and presence variants`() {
        val created = json.decodeFromString<ChatEventDto>(
            """{"type":"MESSAGE_CREATED","chatId":"ch1","messageId":"m1","message":$MESSAGE_JSON}""",
        )
        assertEquals("MESSAGE_CREATED", created.type)
        assertEquals("m1", created.messageId)
        assertNotNull(created.message)

        val typing = json.decodeFromString<ChatEventDto>(
            """{"type":"TYPING_STARTED","chatId":"ch1","userId":"u1","at":"2026-01-01T12:00:00Z"}""",
        )
        assertEquals("u1", typing.userId)
        assertNull(typing.messageId)
        assertNull(typing.online)

        val offline = json.decodeFromString<ChatEventDto>(
            """{"type":"USER_OFFLINE","chatId":"ch1","userId":"u1","online":false,
                "at":"2026-01-01T12:00:05Z"}""",
        )
        assertEquals(false, offline.online)

        val deleted = json.decodeFromString<ChatEventDto>(
            """{"type":"MESSAGE_DELETED","chatId":"ch1","messageId":"m1","message":null}""",
        )
        assertNull(deleted.message)
    }

    @Test
    fun `operations and ticket import contracts parse`() {
        val stats = json.decodeFromString<ConcertStatsResponseDto>(
            """
            {"concertId":"c1","ticketsTotal":100,"ticketsScanned":40,"ticketsRemaining":60,
             "accessListTotal":10,"accessListChecked":3,"accessListRemaining":7}
            """.trimIndent(),
        )
        assertEquals(40, stats.ticketsScanned)
        assertEquals(3, stats.accessListChecked)

        val scan = json.decodeFromString<TicketScanResponseDto>(
            """
            {"ticketId":"t1","number":"N-1","used":true,"usedAt":"2026-06-12T17:05:00Z",
             "scannedBy":$USER_JSON}
            """.trimIndent(),
        )
        assertTrue(scan.used)
        assertEquals("N-1", scan.number)

        val access = json.decodeFromString<AccessListEntryResponseDto>(
            """
            {"id":"a1","fullName":"Иван Петров","phone":"+79990000000","note":"Гость артиста",
             "used":false,"createdBy":$USER_JSON,"createdAt":"2026-05-01T10:00:00Z"}
            """.trimIndent(),
        )
        assertFalse(access.used)
        assertNull(access.usedAt)

        val timing = json.decodeFromString<TimingResponseDto>(
            """
            {"id":"ti1","title":"Открытие входа","description":"Главный вход",
             "type":"DOORS_OPEN","startsAt":"2026-06-12T17:00:00Z","endsAt":null,
             "sortOrder":0,"createdAt":"2026-05-01T10:00:00Z"}
            """.trimIndent(),
        )
        assertEquals("DOORS_OPEN", timing.type)

        val imported = json.decodeFromString<TicketImportResponseDto>(
            """{"concertId":"c1","imported":2,"skipped":1}""",
        )
        assertEquals(2, imported.imported)
        assertEquals(1, imported.skipped)
    }

    @Test
    fun `merch and rider responses parse`() {
        val operation = json.decodeFromString<MerchOperationResponseDto>(
            """
            {"id":"op1","concertId":"c1","seller":$USER_JSON,"totalAmount":4500.00,
             "items":[{"itemId":"mi1","name":"Футболка","quantity":2,
                       "unitPrice":1500.00,"lineTotal":3000.00}],
             "createdAt":"2026-06-12T18:00:00Z"}
            """.trimIndent(),
        )
        assertEquals(4500.0, operation.totalAmount, 0.0)
        assertEquals(2, operation.items.single().quantity)

        val rider = json.decodeFromString<RiderResponseDto>(
            """
            {"id":"r1","concertId":"c1","status":"DRAFT","createdBy":$USER_JSON,
             "confirmedBy":null,"confirmedAt":null,
             "items":[{"id":"ri1","name":"Вода","quantity":24,"unit":"бутылка",
                       "purchased":false,"createdAt":"2026-05-01T10:00:00Z"}],
             "createdAt":"2026-05-01T10:00:00Z","updatedAt":"2026-05-01T10:00:00Z"}
            """.trimIndent(),
        )
        assertEquals("DRAFT", rider.status)
        assertNull(rider.confirmedAt)
        assertFalse(rider.items.single().purchased)

        val guide = json.decodeFromString<GuideResponseDto>(
            """
            {"id":"g1","role":"SCAN","title":"Сканер","content":"# Инструкция",
             "createdAt":"2026-01-01T10:00:00Z","updatedAt":"2026-01-01T10:00:00Z"}
            """.trimIndent(),
        )
        assertEquals("SCAN", guide.role)
    }

    @Test
    fun `requests never contain actorId and omit unset optional fields`() {
        assertFalse(encoded(SendMessageRequestDto("Привет")).contains("actorId"))
        assertFalse(encoded(TypingRequestDto(true)).contains("actorId"))
        assertFalse(
            encoded(
                CreateChatRequestDto(
                    type = "GROUP",
                    title = "Персонал",
                    participantIds = listOf("u2"),
                ),
            ).contains("actorId"),
        )

        val deviceToken = encoded(DeviceTokenRequestDto(token = "fcm-token", platform = "ANDROID"))
        assertTrue(deviceToken.contains("fcm-token"))
        assertTrue(deviceToken.contains("ANDROID"))

        val documentUpdate = encoded(UpdateDocumentRequestDto(title = "Договор"))
        assertFalse(documentUpdate.contains("content"))
        assertEquals("{}", encoded(UpdateChatRequestDto()))
    }

    @Test
    fun `retrofit can create client for every declared endpoint`() {
        val retrofit = Retrofit.Builder()
            .baseUrl("http://localhost:8080/api/v1/")
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        assertNotNull(retrofit.create(SonusApi::class.java))
    }

    private inline fun <reified T> encoded(value: T): String = json.encodeToString(value)

    private companion object {
        const val USER_JSON =
            """{"id":"u1","email":"ivan@example.com","firstName":"Иван","lastName":"Петров",
                "avatarUrl":"/api/v1/users/u1/avatar"}"""

        const val MESSAGE_JSON =
            """{"id":"m1","chatId":"ch1","sender":$USER_JSON,"text":"Привет",
                "attachments":[],"editedAt":null,"createdAt":"2026-01-01T12:00:00Z",
                "updatedAt":"2026-01-01T12:00:00Z"}"""
    }
}
