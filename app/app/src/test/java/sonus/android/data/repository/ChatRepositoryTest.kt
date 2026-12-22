package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.AttachmentResponseDto
import sonus.android.data.remote.dto.ChatResponseDto
import sonus.android.data.remote.dto.CreateChatRequestDto
import sonus.android.data.remote.dto.MessageResponseDto
import sonus.android.data.remote.dto.SendMessageRequestDto
import sonus.android.data.remote.dto.TypingRequestDto
import sonus.android.data.remote.dto.UserPresenceResponseDto
import sonus.android.domain.model.AttachmentDraft
import sonus.android.domain.model.CreateChatDraft
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ChatRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })
    private val fileReader = mockk<AttachmentFileReader>(relaxed = true)

    private fun repository() = ChatRepositoryImpl(api, errorMapper, fileReader)

    @Test
    fun `create chat trims fields and never sends actor id`() = runTest {
        val body = slot<CreateChatRequestDto>()
        coEvery { api.createChat(capture(body)) } returns chat()

        val result = repository().createChat(
            CreateChatDraft(
                type = "direct",
                peerUserId = " u2 ",
                title = " Личный ",
                concertId = " ",
            ),
        )

        assertTrue(result is ApiResult.Success)
        assertEquals("DIRECT", body.captured.type)
        assertEquals("u2", body.captured.peerUserId)
        assertEquals("Личный", body.captured.title)
        assertFalse(body.captured.toString().contains("actorId"))
    }

    @Test
    fun `send text and multipart attachments use rest`() = runTest {
        val text = slot<SendMessageRequestDto>()
        val partText = slot<RequestBody>()
        val files = slot<List<MultipartBody.Part>>()
        coEvery { api.sendMessage("ch1", capture(text)) } returns message()
        every { fileReader.read("content://file/1") } returns "bytes".toByteArray()
        coEvery {
            api.sendMessageWithAttachments("ch1", capture(partText), capture(files))
        } returns message()

        val repository = repository()
        val sent = repository.sendMessage("ch1", "  Привет  ")
        val withFile = repository.sendMessageWithAttachments(
            "ch1",
            "файл",
            listOf(
                AttachmentDraft(
                    uri = "content://file/1",
                    fileName = "note.txt",
                    contentType = "text/plain",
                    sizeBytes = 5,
                ),
            ),
        )

        val textBuffer = Buffer()
        partText.captured.writeTo(textBuffer)
        val disposition = files.captured.single().headers?.get("Content-Disposition").orEmpty()

        assertEquals("Привет", text.captured.text)
        assertEquals("файл", textBuffer.readUtf8())
        assertTrue(disposition.substringBefore(";").contains("form-data"))
        assertTrue(disposition.contains("filename=\"note.txt\""))
        assertTrue(sent is ApiResult.Success)
        assertTrue(withFile is ApiResult.Success)
    }

    @Test
    fun `read typing and presence map domain models`() = runTest {
        val typing = slot<TypingRequestDto>()
        coEvery { api.markChatRead("ch1") } returns chat(unread = 0)
        coEvery { api.sendTyping("ch1", capture(typing)) } returns retrofit2.Response.success(Unit)
        coEvery { api.getChatPresence("ch1") } returns listOf(
            UserPresenceResponseDto("u2", true, null),
            UserPresenceResponseDto("u3", false, "2026-11-26T10:00:00Z"),
        )

        val repository = repository()
        val read = repository.markChatRead("ch1") as ApiResult.Success
        val presence = repository.getPresence("ch1") as ApiResult.Success

        assertTrue(repository.sendTyping("ch1", true) is ApiResult.Success)
        assertTrue(typing.captured.typing)
        assertEquals(0, read.data.unreadCount)
        assertEquals(true, presence.data.first().online)
        assertEquals("2026-11-26T10:00:00Z", presence.data[1].lastSeen)
    }

    @Test
    fun `download attachment reads response bytes`() = runTest {
        coEvery { api.downloadAttachment("ch1", "a1") } returns
            "data".toResponseBody("image/png".toMediaType())

        val result = repository().downloadAttachment("ch1", "a1", "photo.png", "image/png")
            as ApiResult.Success

        assertEquals("photo.png", result.data.fileName)
        assertTrue(result.data.contentType.startsWith("image/png"))
        assertEquals("data", String(result.data.bytes))
    }

    @Test
    fun `file read failure is mapped to api error`() = runTest {
        every { fileReader.read(any()) } throws IOException("boom")

        val result = repository().sendMessageWithAttachments(
            "ch1",
            "текст",
            listOf(AttachmentDraft("content://file/1", "big.zip")),
        )

        assertTrue(result is ApiResult.Error)
        assertEquals(ErrorKind.NETWORK, (result as ApiResult.Error).error.kind)
    }

    private fun chat(unread: Int = 2) = ChatResponseDto(
        id = "ch1",
        type = "DIRECT",
        members = listOf(sender()),
        lastMessage = message(),
        unreadCount = unread,
    )

    private fun message() = MessageResponseDto(
        id = "m1",
        chatId = "ch1",
        sender = sender(),
        text = "Привет",
        attachments = listOf(
            AttachmentResponseDto("a1", "note.txt", "text/plain", 5, "/api/v1/chats/ch1/attachments/a1"),
        ),
        createdAt = "2026-11-26T10:00:00Z",
    )

    private fun sender() = sonus.android.data.remote.dto.UserSummaryDto(
        id = "u2",
        firstName = "Иван",
        lastName = "Иванов",
    )
}
