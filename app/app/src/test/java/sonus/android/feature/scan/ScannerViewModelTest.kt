package sonus.android.feature.scan

import sonus.android.R
import sonus.android.core.auth.SessionManager
import sonus.android.core.error.ErrorKind
import sonus.android.core.error.UiError
import sonus.android.core.network.ApiResult
import sonus.android.core.ui.UiText
import sonus.android.data.repository.ProfileRepository
import sonus.android.data.repository.ScanRepository
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.Employment
import sonus.android.domain.model.TicketScanResult
import sonus.android.domain.model.TimingEntry
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val scanRepository = mockk<ScanRepository>(relaxed = true)
    private val profileRepository = mockk<ProfileRepository>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    @Test
    fun `load without rights sets forbidden and skips scan calls`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(emptyList())

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.error?.kind)
        coVerify(exactly = 0) { scanRepository.getStats(any()) }
        coVerify(exactly = 0) { scanRepository.getAccessList(any()) }
    }

    @Test
    fun `active scan employment grants access and fills data`() = runTest {
        every { sessionManager.currentUser } returns user()
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(
            listOf(employment("c1", "SCAN", "ACTIVE")),
        )
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertEquals("c1", viewModel.state.value.stats?.concertId)
        assertEquals("a1", viewModel.state.value.accessEntries.single().id)
        assertEquals("tm1", viewModel.state.value.timing.single().id)
        assertEquals(false, viewModel.state.value.isLoading)
    }

    @Test
    fun `manual verify trims code and refreshes stats`() = runTest {
        allowManager()
        stubData()
        coEvery { scanRepository.verifyTicket("c1", "QR-42") } returns
            ApiResult.Success(scanResult(used = false))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onCodeChange("  QR-42  ")
        viewModel.verify()
        advanceUntilIdle()

        assertEquals("42", viewModel.state.value.lastScan?.number)
        assertNull(viewModel.state.value.actionError)
        assertEquals(UiText.Res(R.string.scanner_ticket_accepted), viewModel.state.value.message)
        coVerify(exactly = 1) { scanRepository.verifyTicket("c1", "QR-42") }
                coVerify(exactly = 2) { scanRepository.getStats("c1") }
    }

    @Test
    fun `qr scan sets code and verifies immediately`() = runTest {
        allowManager()
        stubData()
        coEvery { scanRepository.verifyTicket("c1", "QR-77") } returns
            ApiResult.Success(scanResult(used = true))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onQrScanned("  QR-77  ")
        advanceUntilIdle()

        assertEquals("QR-77", viewModel.state.value.code)
        assertEquals("42", viewModel.state.value.lastScan?.number)
        assertEquals(UiText.Res(R.string.scanner_ticket_used), viewModel.state.value.message)
        coVerify(exactly = 1) { scanRepository.verifyTicket("c1", "QR-77") }
        coVerify(exactly = 2) { scanRepository.getStats("c1") }
    }

    @Test
    fun `blank code blocks network call`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.onCodeChange("   ")
        viewModel.verify()
        advanceUntilIdle()

        assertEquals(UiText.Res(R.string.error_field_required), viewModel.state.value.codeError)
        coVerify(exactly = 0) { scanRepository.verifyTicket(any(), any()) }
    }

    @Test
    fun `server codes are mapped to readable messages`() = runTest {
        allowManager()
        stubData()
        coEvery { scanRepository.verifyTicket("c1", "USED") } returns ApiResult.Error(
            UiError(ErrorKind.CONFLICT, code = ScannerViewModel.CODE_TICKET_ALREADY_USED),
        )
        coEvery { scanRepository.verifyTicket("c1", "CLOSED") } returns ApiResult.Error(
            UiError(ErrorKind.VALIDATION, code = ScannerViewModel.CODE_SCAN_NOT_OPEN),
        )
        coEvery { scanRepository.verifyTicket("c1", "ALIEN") } returns ApiResult.Error(
            UiError(ErrorKind.FORBIDDEN, code = ScannerViewModel.CODE_NOT_ASSIGNED),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        viewModel.onQrScanned("USED")
        advanceUntilIdle()
        assertEquals(
            UiText.Res(R.string.scanner_ticket_used),
            viewModel.state.value.actionError?.message,
        )
        assertEquals(
            ScannerViewModel.CODE_TICKET_ALREADY_USED,
            viewModel.state.value.actionError?.code,
        )

        viewModel.dismissCameraOverlay()
        viewModel.onQrScanned("CLOSED")
        advanceUntilIdle()
        assertEquals(
            UiText.Res(R.string.scanner_scan_not_open),
            viewModel.state.value.actionError?.message,
        )

        viewModel.dismissCameraOverlay()
        viewModel.onQrScanned("ALIEN")
        advanceUntilIdle()
        assertEquals(
            UiText.Res(R.string.scanner_not_assigned),
            viewModel.state.value.actionError?.message,
        )
        assertEquals(false, viewModel.state.value.isChecking)
        assertNull(viewModel.state.value.lastScan)
                coVerify(exactly = 1) { scanRepository.getStats("c1") }
    }

    @Test
    fun `check entry updates row and refreshes stats`() = runTest {
        allowManager()
        stubData()
        val checked = entry().copy(
            used = true,
            usedAt = "2026-05-20T18:30:00Z",
            checkedBy = scanner(),
        )
        coEvery { scanRepository.checkAccessListEntry("c1", "a1") } returns ApiResult.Success(checked)

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.checkEntry("a1")
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(true, state.accessEntries.single().used)
        assertEquals("u1", state.accessEntries.single().checkedBy?.id)
        assertEquals(UiText.Res(R.string.scanner_access_checked), state.message)
        assertEquals(false, state.isChecking)
        coVerify(exactly = 1) { scanRepository.checkAccessListEntry("c1", "a1") }
        coVerify(exactly = 2) { scanRepository.getStats("c1") }
    }

    @Test
    fun `check error shown without changing entry`() = runTest {
        allowManager()
        stubData()
        coEvery { scanRepository.checkAccessListEntry("c1", "a1") } returns
            ApiResult.Error(UiError(ErrorKind.FORBIDDEN))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.checkEntry("a1")
        advanceUntilIdle()

        assertEquals(ErrorKind.FORBIDDEN, viewModel.state.value.actionError?.kind)
        assertEquals(false, viewModel.state.value.accessEntries.single().used)
        assertEquals(false, viewModel.state.value.isChecking)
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

        coVerify(exactly = 2) { scanRepository.getStats("c1") }
        coVerify(exactly = 2) { scanRepository.getAccessList("c1") }
        coVerify(exactly = 2) { scanRepository.getTiming("c1") }
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `camera denial and error are shown as action errors`() = runTest {
        allowManager()
        stubData()

        val viewModel = viewModel()
        viewModel.onCameraDenied()
        assertEquals(
            UiError(
                ErrorKind.FORBIDDEN,
                message = UiText.Res(R.string.scanner_camera_denied),
            ),
            viewModel.state.value.actionError,
        )

        viewModel.onCameraError()
        assertEquals(
            UiError(
                ErrorKind.FORBIDDEN,
                message = UiText.Res(R.string.scanner_camera_unavailable),
            ),
            viewModel.state.value.actionError,
        )
    }

    private fun viewModel() = ScannerViewModel(
        scanRepository = scanRepository,
        profileRepository = profileRepository,
        sessionManager = sessionManager,
    )

    private fun allowManager() {
        every { sessionManager.currentUser } returns user(isManager = true)
        coEvery { profileRepository.getEmployments() } returns ApiResult.Success(emptyList())
    }

    private fun stubData() {
        coEvery { scanRepository.getStats("c1") } returns ApiResult.Success(stats())
        coEvery { scanRepository.getAccessList("c1") } returns ApiResult.Success(listOf(entry()))
        coEvery { scanRepository.getTiming("c1") } returns ApiResult.Success(listOf(timing()))
    }

    private fun user(
        isManager: Boolean = false,
        isAdmin: Boolean = false,
    ) = User(
        id = "u1",
        email = "ivan@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isManager = isManager,
        isAdmin = isAdmin,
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

    private fun stats() = ConcertStats(
        concertId = "c1",
        ticketsTotal = 10,
        ticketsScanned = 4,
        ticketsRemaining = 6,
        accessListTotal = 2,
        accessListChecked = 1,
        accessListRemaining = 1,
    )

    private fun entry() = AccessEntry(
        id = "a1",
        fullName = "Гость",
        note = "VIP",
    )

    private fun timing() = TimingEntry(
        id = "tm1",
        title = "Двери",
        type = "DOORS_OPEN",
        startsAt = "2026-05-20T18:00:00Z",
        sortOrder = 1,
    )

    private fun scanner() = DirectoryUser(
        id = "u1",
        fullName = "Иван Иванов",
        email = "ivan@example.com",
    )

    private fun scanResult(used: Boolean) = TicketScanResult(
        ticketId = "t1",
        number = "42",
        used = used,
        usedAt = if (used) "2026-05-20T19:00:00Z" else null,
        scannedBy = if (used) scanner() else null,
    )
}
