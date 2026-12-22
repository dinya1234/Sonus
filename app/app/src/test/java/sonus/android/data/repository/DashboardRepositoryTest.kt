package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.DashboardAccessListDto
import sonus.android.data.remote.dto.DashboardConcertDto
import sonus.android.data.remote.dto.DashboardResponseDto
import sonus.android.data.remote.dto.DashboardRiderDto
import sonus.android.data.remote.dto.DashboardTicketsDto
import sonus.android.data.remote.dto.GuideResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException

class DashboardRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `dashboard maps role sections and concert fields`() = runTest {
        coEvery { api.getEmploymentDashboard("e1") } returns DashboardResponseDto(
            employmentId = "e1",
            role = "MERCH",
            status = "ACTIVE",
            concert = DashboardConcertDto(
                id = "c1",
                title = "Rock",
                city = "Москва",
                venue = "Kroks",
                startsAt = "2026-05-20T18:30:00Z",
                status = "PUBLISHED",
                pinnedText = "Вход с 18:00",
                contacts = "+7 900 000-00-00",
            ),
            tickets = null,
            accessList = null,
            merch = MerchStatsResponseDto(
                concertId = "c1",
                itemsTotal = 3,
                itemsSold = 5,
                revenue = 7500.0,
            ),
            rider = DashboardRiderDto(
                exists = true,
                status = "CONFIRMED",
                itemsTotal = 4,
                itemsPurchased = 2,
                itemsRemaining = 2,
                editable = false,
            ),
        )

        val result = repository().getDashboard("e1")

        assertTrue(result is ApiResult.Success)
        val dashboard = (result as ApiResult.Success).data
        assertEquals("e1", dashboard.employmentId)
        assertEquals("MERCH", dashboard.role)
        assertEquals("Вход с 18:00", dashboard.concert.pinnedText)
        assertNull(dashboard.tickets)
        assertEquals(5, dashboard.merch?.itemsSold)
        assertEquals(2, dashboard.rider?.itemsPurchased)
        assertEquals(false, dashboard.rider?.editable)
        coVerify(exactly = 1) { api.getEmploymentDashboard("e1") }
    }

    @Test
    fun `tickets and access counts keep total done and remaining`() = runTest {
        coEvery { api.getEmploymentDashboard("e1") } returns DashboardResponseDto(
            employmentId = "e1",
            role = "SCAN",
            status = "ACTIVE",
            concert = concert(),
            tickets = DashboardTicketsDto(total = 100, scanned = 40, remaining = 60),
            accessList = DashboardAccessListDto(
                total = 10,
                checked = 3,
                remaining = 7,
            ),
        )

        val dashboard = (repository().getDashboard("e1") as ApiResult.Success).data

        assertEquals(100, dashboard.tickets?.total)
        assertEquals(40, dashboard.tickets?.done)
        assertEquals(60, dashboard.tickets?.remaining)
        assertEquals(3, dashboard.accessList?.done)
        assertEquals(7, dashboard.accessList?.remaining)
    }

    @Test
    fun `guide maps content and timestamps`() = runTest {
        coEvery { api.getEmploymentGuide("e1") } returns GuideResponseDto(
            id = "g1",
            role = "SCAN",
            title = "Инструкция сканера",
            content = "Проверять билеты",
            updatedAt = "2026-05-20T19:00:00Z",
        )

        val result = repository().getGuide("e1")

        assertTrue(result is ApiResult.Success)
        val guide = (result as ApiResult.Success).data
        assertEquals("g1", guide.id)
        assertEquals("SCAN", guide.role)
        assertEquals("Проверять билеты", guide.content)
        assertEquals("2026-05-20T19:00:00Z", guide.updatedAt)
        coVerify(exactly = 1) { api.getEmploymentGuide("e1") }
    }

    @Test
    fun `http error becomes api error`() = runTest {
        coEvery { api.getEmploymentDashboard("e1") } throws HttpException(
            retrofit2.Response.error<Unit>(404, "".toResponseBody(null)),
        )

        val result = repository().getDashboard("e1")

        assertTrue(result is ApiResult.Error)
        assertEquals(ErrorKind.NOT_FOUND, (result as ApiResult.Error).error.kind)
    }

    private fun repository() = DashboardRepositoryImpl(api = api, errorMapper = errorMapper)

    private fun concert() = DashboardConcertDto(
        id = "c1",
        title = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "PUBLISHED",
    )
}
