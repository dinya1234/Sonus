package sonus.android.data.repository

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.MerchItemResponseDto
import sonus.android.data.remote.dto.MerchOperationResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import sonus.android.data.remote.dto.SellMerchRequestDto
import sonus.android.domain.model.MerchCartLine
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

class MerchRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `read endpoints use public concert routes and map domain`() = runTest {
        coEvery { api.getMerchItems("c1") } returns listOf(item())
        coEvery { api.getMerchOperations("c1") } returns listOf(operation())
        coEvery { api.getMerchStats("c1") } returns stats()

        val repository = repository()
        val items = repository.getItems("c1")
        val operations = repository.getOperations("c1")
        val stats = repository.getStats("c1")

        assertTrue(items is ApiResult.Success)
        assertEquals("m1", (items as ApiResult.Success).data.single().id)
        assertEquals(1500.0, items.data.single().price, 0.0)
        assertTrue(operations is ApiResult.Success)
        assertEquals("o1", (operations as ApiResult.Success).data.single().id)
        assertEquals("u1", operations.data.single().seller?.id)
        assertTrue(stats is ApiResult.Success)
        assertEquals(4, (stats as ApiResult.Success).data.operationsCount)
        coVerify(exactly = 1) { api.getMerchItems("c1") }
        coVerify(exactly = 1) { api.getMerchOperations("c1") }
        coVerify(exactly = 1) { api.getMerchStats("c1") }
    }

    @Test
    fun `sell passes idempotency key and cart lines`() = runTest {
        coEvery { api.sellMerch("c1", "key-1", any()) } returns operation()

        val result = repository().sell(
            concertId = "c1",
            idempotencyKey = "key-1",
            lines = listOf(MerchCartLine("m1", 2)),
        )

        assertTrue(result is ApiResult.Success)
        assertEquals("o1", (result as ApiResult.Success).data.id)
        val body = slot<SellMerchRequestDto>()
        coVerify(exactly = 1) { api.sellMerch("c1", "key-1", capture(body)) }
        assertEquals(1, body.captured.items.size)
        assertEquals("m1", body.captured.items.single().itemId)
        assertEquals(2, body.captured.items.single().quantity)
    }

    @Test
    fun `manager CRUD uses manager routes and trims fields`() = runTest {
        coEvery { api.getManagerMerchItems("c1") } returns listOf(item())
        coEvery { api.createMerchItem("c1", any()) } returns item()
        coEvery { api.updateMerchItem("c1", "m1", any()) } returns item()
        coEvery { api.deleteMerchItem("c1", "m1") } returns retrofit2.Response.success(Unit)

        val repository = repository()
        repository.getManagerItems("c1")
        repository.createItem("c1", "  Футболка  ", "  ", 1500.0, 5, "  ")
        repository.updateItem("c1", "m1", "Футболка", null, 1500.0, 5, null)
        repository.deleteItem("c1", "m1")

        coVerify(exactly = 1) { api.getManagerMerchItems("c1") }
        coVerify(exactly = 1) {
            api.createMerchItem(
                "c1",
                sonus.android.data.remote.dto.MerchItemRequestDto(
                    name = "Футболка",
                    description = null,
                    price = 1500.0,
                    availableQuantity = 5,
                    imageUrl = null,
                ),
            )
        }
        coVerify(exactly = 1) { api.updateMerchItem("c1", "m1", any()) }
        coVerify(exactly = 1) { api.deleteMerchItem("c1", "m1") }
    }

    @Test
    fun `http error becomes api error`() = runTest {
        coEvery { api.sellMerch("c1", "key-1", any()) } throws
            HttpException(retrofit2.Response.error<Unit>(409, "".toResponseBody(null)))

        val result = repository().sell("c1", "key-1", listOf(MerchCartLine("m1", 1)))

        assertTrue(result is ApiResult.Error)
        assertEquals(ErrorKind.CONFLICT, (result as ApiResult.Error).error.kind)
    }

    private fun repository() = MerchRepositoryImpl(api = api, errorMapper = errorMapper)

    private fun item() = MerchItemResponseDto(
        id = "m1",
        name = "Футболка",
        description = "Размер M",
        price = 1500.0,
        availableQuantity = 5,
    )

    private fun operation() = MerchOperationResponseDto(
        id = "o1",
        concertId = "c1",
        seller = sonus.android.data.remote.dto.UserSummaryDto(
            id = "u1",
            email = "seller@example.com",
            firstName = "Иван",
            lastName = "Иванов",
        ),
        totalAmount = 3000.0,
        items = listOf(
            sonus.android.data.remote.dto.MerchOperationItemDto(
                itemId = "m1",
                name = "Футболка",
                quantity = 2,
                unitPrice = 1500.0,
                lineTotal = 3000.0,
            ),
        ),
    )

    private fun stats() = MerchStatsResponseDto(
        concertId = "c1",
        itemsTotal = 3,
        itemsSold = 5,
        itemsRemaining = 2,
        operationsCount = 4,
        revenue = 7500.0,
    )
}
