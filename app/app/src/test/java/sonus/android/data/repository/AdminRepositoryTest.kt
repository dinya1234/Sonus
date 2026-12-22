package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.BooleanFlagRequest
import sonus.android.data.remote.dto.ChatResponseDto
import sonus.android.data.remote.dto.ConcertResponseDto
import sonus.android.data.remote.dto.MessagePageResponseDto
import sonus.android.data.remote.dto.MessageResponseDto
import sonus.android.data.remote.dto.PageResponseDto
import sonus.android.data.remote.dto.UserResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class AdminRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `users flags use boolean flag body and map domain`() = runTest {
        coEvery { api.getAdminUsers() } returns listOf(user())
        coEvery { api.setManager("u1", any()) } returns user(isManager = true)
        coEvery { api.setBlocked("u1", any()) } returns user(isBlocked = true)

        val repository = repository()
        val users = repository.getUsers() as ApiResult.Success
        val manager = repository.setManager("u1", true) as ApiResult.Success
        val blocked = repository.setBlocked("u1", true) as ApiResult.Success

        assertEquals("u1", users.data.single().id)
        assertTrue(manager.data.isManager)
        assertTrue(blocked.data.isBlocked)
        val managerBody = slot<BooleanFlagRequest>()
        val blockBody = slot<BooleanFlagRequest>()
        coVerify(exactly = 1) { api.setManager("u1", capture(managerBody)) }
        coVerify(exactly = 1) { api.setBlocked("u1", capture(blockBody)) }
        assertTrue(managerBody.captured.value)
        assertTrue(blockBody.captured.value)
    }

    @Test
    fun `admin concerts page and delete use admin routes`() = runTest {
        coEvery { api.getAdminConcerts(page = 1, size = 20) } returns pageOfConcerts()
        coEvery { api.deleteConcert("c1") } returns retrofit2.Response.success(Unit)

        val repository = repository()
        val result = repository.getConcerts(1, 20) as ApiResult.Success
        repository.deleteConcert("c1")

        assertEquals(1, result.data.page)
        assertEquals(2L, result.data.totalElements)
        assertEquals("c1", result.data.items.first().id)
        assertTrue(repository.deleteConcert("c1") is ApiResult.Success)
        coVerify(exactly = 2) { api.deleteConcert("c1") }
    }

    @Test
    fun `admin chats and message search map domain and pass filters`() = runTest {
        coEvery { api.getAdminChats(page = 0, size = 20) } returns pageOfChats()
        coEvery { api.searchAdminChats("rock", 0, 20) } returns pageOfChats()
        coEvery { api.searchAdminMessages("билет", null, 0, 20) } returns messagePage()
        coEvery { api.getAdminMessages("ch1", 0, 20) } returns messagePage()

        val repository = repository()
        val chats = repository.getChats(0, 20) as ApiResult.Success
        val foundChats = repository.searchChats(" rock ", 0, 20) as ApiResult.Success
        val foundMessages = repository.searchMessages(" билет ", null, 0, 20) as ApiResult.Success
        val messages = repository.getMessages("ch1", 0, 20) as ApiResult.Success

        assertEquals("ch1", chats.data.items.single().id)
        assertEquals("Rock", foundChats.data.items.single().concert?.title)
        assertEquals("Привет", foundMessages.data.items.single().text)
        assertEquals("u1", messages.data.items.single().sender.id)
        coVerify(exactly = 1) { api.searchAdminChats("rock", 0, 20) }
        coVerify(exactly = 1) { api.searchAdminMessages("билет", null, 0, 20) }
        coVerify(exactly = 1) { api.getAdminMessages("ch1", 0, 20) }
    }

    @Test
    fun `http error is mapped to api error`() = runTest {
        coEvery { api.getAdminUsers() } throws HttpException(
            retrofit2.Response.error<Unit>(403, "".toResponseBody(null)),
        )

        val result = repository().getUsers()

        assertTrue(result is ApiResult.Error)
        assertEquals(ErrorKind.FORBIDDEN, (result as ApiResult.Error).error.kind)
    }

    private fun repository() = AdminRepositoryImpl(api = api, errorMapper = errorMapper)

    private fun user(
        isManager: Boolean = false,
        isBlocked: Boolean = false,
    ) = UserResponseDto(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Петров",
        isManager = isManager,
        isBlocked = isBlocked,
    )

    private fun concert() = ConcertResponseDto(
        id = "c1",
        title = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-06-12T18:00:00Z",
        status = "PUBLISHED",
    )

    private fun pageOfConcerts() = PageResponseDto(
        items = listOf(concert(), concert().copy(id = "c2")),
        page = 1,
        size = 20,
        totalElements = 2,
        totalPages = 1,
        hasNext = false,
        hasPrevious = true,
    )

    private fun sender() = UserSummaryDto(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Петров",
    )

    private fun message() = MessageResponseDto(
        id = "m1",
        chatId = "ch1",
        sender = sender(),
        text = "Привет",
        createdAt = "2026-06-12T18:00:00Z",
    )

    private fun chat() = ChatResponseDto(
        id = "ch1",
        type = "GROUP",
        title = "Группа",
        concert = sonus.android.data.remote.dto.ConcertSummaryDto(
            id = "c1",
            title = "Rock",
            city = "Москва",
            venue = "Kroks",
            startsAt = "2026-06-12T18:00:00Z",
            status = "PUBLISHED",
        ),
        members = listOf(sender()),
        lastMessage = message(),
        unreadCount = 2,
    )

    private fun pageOfChats() = PageResponseDto(
        items = listOf(chat()),
        page = 0,
        size = 20,
        totalElements = 1,
        totalPages = 1,
    )

    private fun messagePage() = MessagePageResponseDto(
        items = listOf(message()),
        page = 0,
        size = 20,
        totalElements = 1,
        totalPages = 1,
    )
}
