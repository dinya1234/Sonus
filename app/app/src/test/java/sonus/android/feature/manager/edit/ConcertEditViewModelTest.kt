package sonus.android.feature.manager.edit

import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ManagerRepository
import sonus.android.domain.model.Concert
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConcertEditViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val manager = mockk<ManagerRepository>(relaxed = true)
    private val concerts = mockk<ConcertRepository>(relaxed = true)

    @Test
    fun `load fills form from concert`() = runTest {
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert())

        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load("c1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("c1", state.concertId)
        assertEquals("Rock", state.title)
        assertEquals("desc", state.description)
        assertEquals("Москва", state.city)
        assertEquals("Kroks", state.venue)
        assertEquals("2026-05-20T18:30:00Z", state.startsAt)
        assertNull(state.error)
    }

    @Test
    fun `invalid form blocks network call`() = runTest {
        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load(null)
        viewModel.onTitleChange("Rock")
        viewModel.onCityChange("Москва")
        viewModel.onVenueChange("Kroks")
        viewModel.onStartsAtChange("not-a-date")
        viewModel.save()
        advanceUntilIdle()

        assertNotNull(viewModel.state.value.startsAtError)
        coVerify(exactly = 0) { manager.createConcert(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { manager.updateConcert(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `create sends form and reports new id`() = runTest {
        coEvery {
            manager.createConcert(any(), any(), any(), any(), any())
        } returns ApiResult.Success(concert("new"))

        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load(null)
        viewModel.onTitleChange("Rock")
        viewModel.onDescriptionChange("desc")
        viewModel.onCityChange("Москва")
        viewModel.onVenueChange("Kroks")
        viewModel.onStartsAtChange("2026-05-20T18:30:00Z")
        viewModel.save()
        advanceUntilIdle()

        assertEquals("new", viewModel.state.value.savedConcertId)
        assertNull(viewModel.state.value.saveError)
        coVerify(exactly = 1) {
            manager.createConcert(
                "Rock",
                "desc",
                "Москва",
                "Kroks",
                "2026-05-20T18:30:00Z",
            )
        }
    }

    @Test
    fun `edit sends update with concert id`() = runTest {
        coEvery { concerts.getConcert("c1") } returns ApiResult.Success(concert("c1"))
        coEvery {
            manager.updateConcert(any(), any(), any(), any(), any(), any())
        } returns ApiResult.Success(concert("c1"))

        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.save()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            manager.updateConcert(
                "c1",
                "Rock",
                "desc",
                "Москва",
                "Kroks",
                "2026-05-20T18:30:00Z",
            )
        }
        assertEquals("c1", viewModel.state.value.savedConcertId)
    }

    @Test
    fun `server field errors highlight inputs`() = runTest {
        coEvery {
            manager.createConcert(any(), any(), any(), any(), any())
        } returns ApiResult.Error(
            UiError(
                kind = ErrorKind.VALIDATION,
                fieldErrors = mapOf("title" to UiText.Raw("Название занято")),
            ),
        )

        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load(null)
        viewModel.onTitleChange("Rock")
        viewModel.onCityChange("Москва")
        viewModel.onVenueChange("Kroks")
        viewModel.onStartsAtChange("2026-05-20T18:30:00Z")
        viewModel.save()
        advanceUntilIdle()

        assertEquals(ErrorKind.VALIDATION, viewModel.state.value.saveError?.kind)
        assertNotNull(viewModel.state.value.titleError)
    }

    @Test
    fun `load error is displayed`() = runTest {
        coEvery { concerts.getConcert("c1") } returns ApiResult.Error(UiError(ErrorKind.NOT_FOUND))

        val viewModel = ConcertEditViewModel(manager, concerts)
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.NOT_FOUND, viewModel.state.value.error?.kind)
    }

    private fun concert(id: String = "c1") = Concert(
        id = id,
        title = "Rock",
        description = "desc",
        pinnedText = "pinned",
        contacts = "contacts",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "DRAFT",
    )
}
