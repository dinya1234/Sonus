package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.AccessListEntryResponseDto
import sonus.android.data.remote.dto.ConcertStatsResponseDto
import sonus.android.data.remote.dto.ScanTicketRequestDto
import sonus.android.data.remote.dto.TicketScanResponseDto
import sonus.android.data.remote.dto.TimingResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class ScanRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `verify ticket sends code and maps nested scanner`() = runTest {
        coEvery { api.verifyTicket("c1", any()) } returns TicketScanResponseDto(
            ticketId = "t1",
            number = "42",
            used = true,
            usedAt = "2026-05-20T19:00:00Z",
            scannedBy = scanner(),
        )

        val result = repository().verifyTicket("c1", "  QR-42  ")

        assertTrue(result is ApiResult.Success)
        val data = (result as ApiResult.Success).data
        assertEquals("t1", data.ticketId)
        assertEquals("42", data.number)
        assertEquals(true, data.used)
        assertEquals("2026-05-20T19:00:00Z", data.usedAt)
        assertEquals("u1", data.scannedBy?.id)
        assertEquals("Иван Иванов", data.scannedBy?.fullName)

        val body = slot<ScanTicketRequestDto>()
        coVerify(exactly = 1) { api.verifyTicket("c1", capture(body)) }
        assertEquals("  QR-42  ", body.captured.code)
    }

    @Test
    fun `access list uses scan endpoint and keeps checked by`() = runTest {
        coEvery { api.getScanAccessList("c1") } returns listOf(
            AccessListEntryResponseDto(
                id = "a1",
                fullName = "Гость",
                used = true,
                usedAt = "2026-05-20T18:00:00Z",
                checkedBy = scanner(),
            ),
        )

        val result = repository().getAccessList("c1")

        assertTrue(result is ApiResult.Success)
        val entry = (result as ApiResult.Success).data.single()
        assertEquals("a1", entry.id)
        assertEquals(true, entry.used)
        assertEquals("Иван Иванов", entry.checkedBy?.fullName)
        coVerify(exactly = 1) { api.getScanAccessList("c1") }
        coVerify(exactly = 0) { api.getManagerAccessList(any()) }
    }

    @Test
    fun `check entry calls scan endpoint without body and maps result`() = runTest {
        coEvery { api.checkAccessListEntry("c1", "a1") } returns AccessListEntryResponseDto(
            id = "a1",
            fullName = "Гость",
            used = true,
            usedAt = "2026-05-20T18:30:00Z",
            checkedBy = scanner(),
        )

        val result = repository().checkAccessListEntry("c1", "a1")

        assertTrue(result is ApiResult.Success)
        val entry = (result as ApiResult.Success).data
        assertEquals("a1", entry.id)
        assertEquals(true, entry.used)
        assertEquals("u1", entry.checkedBy?.id)
        coVerify(exactly = 1) { api.checkAccessListEntry("c1", "a1") }
    }

    @Test
    fun `timing and stats use scan endpoints`() = runTest {
        coEvery { api.getScanTiming("c1") } returns listOf(
            TimingResponseDto(
                id = "tm1",
                title = "Двери",
                type = "DOORS_OPEN",
                startsAt = "2026-05-20T18:00:00Z",
                sortOrder = 1,
            ),
        )
        coEvery { api.getScanStats("c1") } returns ConcertStatsResponseDto(
            concertId = "c1",
            ticketsTotal = 10,
            ticketsScanned = 4,
            ticketsRemaining = 6,
            accessListTotal = 2,
            accessListChecked = 1,
            accessListRemaining = 1,
        )

        val timing = repository().getTiming("c1")
        val stats = repository().getStats("c1")

        assertTrue(timing is ApiResult.Success)
        assertEquals("tm1", (timing as ApiResult.Success).data.single().id)
        assertEquals("DOORS_OPEN", timing.data.single().type)
        assertTrue(stats is ApiResult.Success)
        val data = (stats as ApiResult.Success).data
        assertEquals("c1", data.concertId)
        assertEquals(4, data.ticketsScanned)
        assertEquals(1, data.accessListChecked)
        coVerify(exactly = 1) { api.getScanTiming("c1") }
        coVerify(exactly = 1) { api.getScanStats("c1") }
        coVerify(exactly = 0) { api.getManagerStats(any()) }
    }

    @Test
    fun `http error becomes api error`() = runTest {
        coEvery { api.verifyTicket("c1", any()) } throws
            HttpException(retrofit2.Response.error<Unit>(409, okhttp3.ResponseBody.create(null, "")))

        val result = repository().verifyTicket("c1", "QR-42")

        assertTrue(result is ApiResult.Error)
        assertEquals(ErrorKind.CONFLICT, (result as ApiResult.Error).error.kind)
    }

    private fun repository() = ScanRepositoryImpl(api = api, errorMapper = errorMapper)

    private fun scanner() = UserSummaryDto(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Иванов",
    )
}
