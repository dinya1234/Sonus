package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.PurchaseRiderItemRequestDto
import sonus.android.data.remote.dto.RiderItemRequestDto
import sonus.android.data.remote.dto.RiderItemResponseDto
import sonus.android.data.remote.dto.RiderResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class RiderRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `get rider maps items and purchase details`() = runTest {
        coEvery { api.getRider("c1") } returns rider()

        val result = repository().getRider("c1")

        assertTrue(result is ApiResult.Success)
        val rider = (result as ApiResult.Success).data
        assertEquals("r1", rider.id)
        assertEquals("c1", rider.concertId)
        assertEquals("DRAFT", rider.status)
        assertEquals("u1", rider.createdBy?.id)
        assertEquals("i1", rider.items.single().id)
        assertEquals(true, rider.items.single().purchased)
        assertEquals("u2", rider.items.single().purchasedBy?.id)
        assertEquals("2026-05-20T19:00:00Z", rider.items.single().purchasedAt)
        coVerify(exactly = 1) { api.getRider("c1") }
    }

    @Test
    fun `create and update trim fields and clear blank optionals`() = runTest {
        coEvery { api.createRiderItem("c1", any()) } returns item()
        coEvery { api.updateRiderItem("c1", "i1", any()) } returns item()

        val repository = repository()
        repository.createItem("c1", "  Вода  ", "  ", 24, "  ")
        repository.updateItem("c1", "i1", " Вода ", null, 24, null)

        val created = slot<RiderItemRequestDto>()
        val updated = slot<RiderItemRequestDto>()
        coVerify(exactly = 1) { api.createRiderItem("c1", capture(created)) }
        coVerify(exactly = 1) { api.updateRiderItem("c1", "i1", capture(updated)) }
        assertEquals(RiderItemRequestDto("Вода", null, 24, null), created.captured)
        assertEquals(RiderItemRequestDto("Вода", null, 24, null), updated.captured)
    }

    @Test
    fun `delete purchase confirm and complete use documented routes`() = runTest {
        coEvery { api.deleteRiderItem("c1", "i1") } returns Response.success(Unit)
        coEvery { api.setRiderItemPurchased("c1", "i1", any()) } returns item()
        coEvery { api.confirmRider("c1") } returns rider(status = "CONFIRMED")
        coEvery { api.completeRider("c1") } returns rider(status = "COMPLETED")

        val repository = repository()
        assertTrue(repository.deleteItem("c1", "i1") is ApiResult.Success)
        assertTrue(repository.setPurchased("c1", "i1", true) is ApiResult.Success)
        val confirmed = repository.confirm("c1")
        val completed = repository.complete("c1")

        val body = slot<PurchaseRiderItemRequestDto>()
        coVerify(exactly = 1) { api.deleteRiderItem("c1", "i1") }
        coVerify(exactly = 1) { api.setRiderItemPurchased("c1", "i1", capture(body)) }
        assertEquals(PurchaseRiderItemRequestDto(true), body.captured)
        assertEquals("CONFIRMED", (confirmed as ApiResult.Success).data.status)
        assertEquals("COMPLETED", (completed as ApiResult.Success).data.status)
        coVerify(exactly = 1) { api.confirmRider("c1") }
        coVerify(exactly = 1) { api.completeRider("c1") }
    }

    @Test
    fun `rider not found keeps rfc7807 code for empty state`() = runTest {
        coEvery { api.getRider("c1") } throws HttpException(
            Response.error<Unit>(
                404,
                """
                {"type":"about:blank","title":"Not Found","status":404,
                 "detail":"Райдер не найден","code":"RIDER_NOT_FOUND"}
                """.trimIndent().toResponseBody("application/json".toMediaType()),
            ),
        )

        val result = repository().getRider("c1")

        assertTrue(result is ApiResult.Error)
        val error = (result as ApiResult.Error).error
        assertEquals(ErrorKind.NOT_FOUND, error.kind)
        assertEquals("RIDER_NOT_FOUND", error.code)
        assertEquals(UiText.Raw("Райдер не найден"), error.message)
    }

    private fun repository() = RiderRepositoryImpl(api = api, errorMapper = errorMapper)

    private fun user(id: String) = UserSummaryDto(
        id = id,
        email = "$id@example.com",
        firstName = "Иван",
        lastName = "Иванов",
    )

    private fun item() = RiderItemResponseDto(
        id = "i1",
        name = "Вода",
        quantity = 24,
        unit = "бутылка",
        purchased = true,
        purchasedBy = user("u2"),
        purchasedAt = "2026-05-20T19:00:00Z",
    )

    private fun rider(status: String = "DRAFT") = RiderResponseDto(
        id = "r1",
        concertId = "c1",
        status = status,
        createdBy = user("u1"),
        items = listOf(item()),
    )
}
