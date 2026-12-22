package sonus.android.feature.merch

import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.MerchRepository
import sonus.android.data.repository.ProfileRepository
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.Employment
import sonus.android.domain.model.MerchCartLine
import sonus.android.domain.model.MerchItem
import sonus.android.domain.model.MerchOperation
import sonus.android.domain.model.MerchOperationItem
import sonus.android.domain.model.MerchStats
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MerchViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val merchRepository = mockk<MerchRepository>(relaxed = true)
    private val profileRepository = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load without merch rights sets forbidden`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(emptyList())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.error?.kind)
        coVerify(exactly = 0) { merchRepository.getItems(any()) }
    }

    @Test
    fun `active merch role loads catalog history and stats`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(
            listOf(employment("c1", "MERCH", "ACTIVE")),
        )
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.error)
        assertTrue(state.canSell)
        assertFalse(state.canManage)
        assertEquals("m1", state.items.single().id)
        assertEquals("o1", state.operations.single().id)
        assertEquals(4, state.stats?.operationsCount)
    }

    @Test
    fun `platform manager can open manage mode`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onModeChange(MerchViewModel.MODE_MANAGE)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canManage)
        assertEquals(MerchViewModel.MODE_MANAGE, viewModel.state.value.mode)
    }

    @Test
    fun `quantity respects stock and invalidates pending sale`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onQuantityChange("m1", 10)
        viewModel.onQuantityChange("m1", 1)
        assertEquals(5, viewModel.state.value.cart["m1"])

        stubFailedSale()
        viewModel.sell()
        advanceUntilIdle()
        viewModel.onQuantityChange("m1", -1)
        assertNull(viewModel.state.value.pendingSale)
        assertEquals(4, viewModel.state.value.cart["m1"])

        viewModel.onQuantityChange("m1", -10)
        assertNull(viewModel.state.value.cart["m1"])
    }

    @Test
    fun `empty cart blocks sell`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.sell()
        advanceUntilIdle()

        assertEquals(
            UiText.Res(R.string.merch_cart_empty),
            viewModel.state.value.actionError?.message,
        )
        coVerify(exactly = 0) { merchRepository.sell(any(), any(), any()) }
    }

    @Test
    fun `successful sale clears cart prepends operation and refreshes stats`() = runTest {
        allowManager()
        stubData()
        coEvery { merchRepository.sell("c1", any(), any()) } returns ApiResult.Success(operation())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onQuantityChange("m1", 2)
        viewModel.sell()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.actionError)
        assertTrue(state.cart.isEmpty())
        assertNull(state.pendingSale)
        assertEquals("o1", state.lastOperation?.id)
        assertEquals(2, state.operations.size)
        assertEquals(UiText.Res(R.string.merch_sell_done), state.message)

        val key = slot<String>()
        val lines = slot<List<MerchCartLine>>()
        coVerify(exactly = 1) { merchRepository.sell("c1", capture(key), capture(lines)) }
        assertTrue(key.captured.isNotBlank())
        assertEquals(MerchCartLine("m1", 2), lines.captured.single())
                coVerify(exactly = 2) { merchRepository.getStats("c1") }
    }

    @Test
    fun `retry after network error reuses same key and cart`() = runTest {
        allowManager()
        stubData()
        val keys = mutableListOf<String>()
        val carts = mutableListOf<List<MerchCartLine>>()
        coEvery { merchRepository.sell("c1", any(), any()) } coAnswers {
            keys.add(secondArg())
            carts.add(thirdArg())
            ApiResult.Error(UiError(ErrorKind.NETWORK))
        }

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onQuantityChange("m1", 1)
        viewModel.sell()
        advanceUntilIdle()

        assertEquals(ErrorKind.NETWORK, viewModel.state.value.actionError?.kind)
        assertNotNull(viewModel.state.value.pendingSale)
        assertEquals(
            listOf(MerchCartLine("m1", 1)),
            viewModel.state.value.pendingSale?.lines,
        )
        coVerify(exactly = 1) { merchRepository.sell("c1", any(), any()) }

        viewModel.retrySell()
        advanceUntilIdle()

        assertEquals(2, keys.size)
        assertEquals(keys[0], keys[1])
        assertEquals(carts[0], carts[1])
        assertEquals(listOf(MerchCartLine("m1", 1)), carts[1])
                assertEquals(1, viewModel.state.value.operations.size)
    }

    @Test
    fun `server codes are mapped to readable messages`() = runTest {
        allowManager()
        stubData()
        coEvery { merchRepository.sell("c1", any(), any()) } returnsMany listOf(
            ApiResult.Error(
                UiError(ErrorKind.CONFLICT, code = MerchViewModel.CODE_OUT_OF_STOCK),
            ),
            ApiResult.Error(
                UiError(ErrorKind.CONFLICT, code = MerchViewModel.CODE_KEY_REUSED),
            ),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        viewModel.onQuantityChange("m1", 1)
        viewModel.sell()
        advanceUntilIdle()
        assertEquals(
            UiText.Res(R.string.merch_out_of_stock),
            viewModel.state.value.actionError?.message,
        )

                viewModel.onQuantityChange("m1", 1)
        viewModel.onQuantityChange("m1", -1)
        viewModel.sell()
        advanceUntilIdle()
        assertEquals(
            UiText.Res(R.string.merch_idempotency_reused),
            viewModel.state.value.actionError?.message,
        )
    }

    @Test
    fun `create item validates fields before network call`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onItemNameChange("  ")
        viewModel.onItemPriceChange("abc")
        viewModel.onItemQuantityChange("-1")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.error_field_required), viewModel.state.value.nameError)
        assertEquals(UiText.Res(R.string.merch_invalid_price), viewModel.state.value.priceError)
        assertEquals(UiText.Res(R.string.merch_invalid_quantity), viewModel.state.value.quantityError)
        coVerify(exactly = 0) { merchRepository.createItem(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `create and delete item reload catalog and stats`() = runTest {
        allowManager()
        stubData()
        coEvery {
            merchRepository.createItem("c1", "Футболка", "", 1500.0, 5, "")
        } returns ApiResult.Success(item("m2"))
        coEvery { merchRepository.deleteItem("c1", "m1") } returns ApiResult.Success(Unit)

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onItemNameChange("Футболка")
        viewModel.onItemPriceChange("1500")
        viewModel.onItemQuantityChange("5")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.merch_item_created), viewModel.state.value.message)
        assertEquals("", viewModel.state.value.itemName)
        coVerify(exactly = 1) {
            merchRepository.createItem("c1", "Футболка", "", 1500.0, 5, "")
        }
        coVerify(atLeast = 1) { merchRepository.getManagerItems("c1") }

        viewModel.deleteItem("m1")
        advanceUntilIdle()
        assertEquals(UiText.Res(R.string.merch_item_deleted), viewModel.state.value.message)
        coVerify(exactly = 1) { merchRepository.deleteItem("c1", "m1") }
    }

    @Test
    fun `update item sends manager endpoint`() = runTest {
        allowManager()
        stubData()
        coEvery {
            merchRepository.updateItem("c1", "m1", "Новое", "", 100.0, 2, "")
        } returns ApiResult.Success(item("m1", "Новое"))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.startEdit(item("m1"))
        assertEquals("m1", viewModel.state.value.editingId)
        viewModel.onItemDescriptionChange("")
        viewModel.onItemNameChange("Новое")
        viewModel.onItemPriceChange("100")
        viewModel.onItemQuantityChange("2")
        viewModel.saveItem()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.merch_item_updated), viewModel.state.value.message)
        coVerify(exactly = 1) {
            merchRepository.updateItem("c1", "m1", "Новое", "", 100.0, 2, "")
        }
    }

    @Test
    fun `manual refresh reloads all data`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 2) { merchRepository.getItems("c1") }
        coVerify(exactly = 2) { merchRepository.getOperations("c1") }
        coVerify(exactly = 2) { merchRepository.getStats("c1") }
        assertNull(viewModel.state.value.error)
    }

    private fun viewModel() = MerchViewModel(
        merchRepository = merchRepository,
        profileRepository = profileRepository,
        sessionManager = sessionManager,
    )

    private fun allowManager() {
        every { sessionManager.currentUser } returns user(isManager = true)
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(emptyList())
    }

    private fun stubData() {
        coEvery { merchRepository.getItems("c1") } returns ApiResult.Success(listOf(item("m1")))
        coEvery { merchRepository.getOperations("c1") } returns ApiResult.Success(listOf(operation()))
        coEvery { merchRepository.getStats("c1") } returns ApiResult.Success(stats())
        coEvery { merchRepository.getManagerItems("c1") } returns ApiResult.Success(listOf(item("m1")))
    }

    private fun stubFailedSale() {
        coEvery { merchRepository.sell("c1", any(), any()) } returns
            ApiResult.Error(UiError(ErrorKind.NETWORK))
    }

    private fun user(isManager: Boolean = false) = User(
        id = "u1",
        email = "user@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isManager = isManager,
    )

    private fun employment(concertId: String, role: String, status: String) = Employment(
        id = "e1",
        concertId = concertId,
        concertTitle = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        role = role,
        status = status,
    )

    private fun item(id: String = "m1", name: String = "Футболка") = MerchItem(
        id = id,
        name = name,
        price = 1500.0,
        availableQuantity = 5,
        description = "Размер M",
    )

    private fun operation() = MerchOperation(
        id = "o1",
        concertId = "c1",
        totalAmount = 3000.0,
        seller = DirectoryUser("u1", "Иван Иванов"),
        items = listOf(
            MerchOperationItem("m1", "Футболка", 2, 1500.0, 3000.0),
        ),
    )

    private fun stats() = MerchStats(
        concertId = "c1",
        itemsTotal = 3,
        itemsSold = 5,
        itemsRemaining = 2,
        operationsCount = 4,
        revenue = 7500.0,
    )
}
