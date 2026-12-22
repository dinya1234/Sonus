package sonus.android.feature.documents

import sonus.android.core.auth.SessionManager
import sonus.android.core.network.ApiResult
import sonus.android.data.repository.DocumentFileWriter
import sonus.android.data.repository.DocumentRepository
import sonus.android.domain.model.ConcertDocument
import sonus.android.domain.model.DocumentUpload
import sonus.android.domain.model.DownloadedDocument
import sonus.android.domain.model.User
import sonus.android.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<DocumentRepository>(relaxed = true)
    private val fileWriter = mockk<DocumentFileWriter>(relaxed = true)
    private val sessionManager = mockk<SessionManager>(relaxed = true)

    init {
        every { sessionManager.currentUser } returns User(
            id = "u1",
            email = "manager@sonus.ru",
            firstName = "Иван",
            lastName = "Менеджер",
            isManager = true,
        )
    }

    private fun viewModel() = DocumentsViewModel(repository, fileWriter, sessionManager)

    @Test
    fun `load shows documents for manager`() = runTest {
        coEvery { repository.getDocuments("c1") } returns
            ApiResult.Success(listOf(document(kind = "TABLE")))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()

        assertTrue(viewModel.state.value.canEdit)
        assertEquals("d1", viewModel.state.value.documents.single().id)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `create table sends content and reloads list`() = runTest {
        coEvery { repository.getDocuments("c1") } returns
            ApiResult.Success(listOf(document(kind = "TABLE")))
        coEvery {
            repository.createTable("c1", "Новая", "Описание", "Текст", 5)
        } returns ApiResult.Success(document(title = "Новая", sortOrder = 5))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.showTableForm()
        viewModel.onTitleChange(" Новая ")
        viewModel.onDescriptionChange("Описание")
        viewModel.onContentChange("Текст")
        viewModel.onSortOrderChange("5")
        viewModel.save()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repository.createTable("c1", "Новая", "Описание", "Текст", 5)
        }
        assertEquals(false, viewModel.state.value.showForm)
        assertNull(viewModel.state.value.formError)
        coVerify(exactly = 2) { repository.getDocuments("c1") }
    }

    @Test
    fun `file edit updates metadata without content then uploads new file`() = runTest {
        val file = DocumentUpload(
            uri = "content://doc/2",
            fileName = "new.pdf",
            contentType = "application/pdf",
            sizeBytes = 10,
        )
        coEvery { repository.getDocuments("c1") } returns
            ApiResult.Success(listOf(document(kind = "FILE")))
        coEvery {
            repository.updateDocument("c1", "d1", "Обновлено", null, null, 2)
        } returns ApiResult.Success(document(kind = "FILE", title = "Обновлено"))
        coEvery { repository.updateFile("c1", "d1", file) } returns
            ApiResult.Success(document(kind = "FILE", title = "Обновлено"))

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.edit(viewModel.state.value.documents.single())
        viewModel.onTitleChange("Обновлено")
        viewModel.onFileSelected(file)
        viewModel.save()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            repository.updateDocument("c1", "d1", "Обновлено", null, null, 2)
        }
        coVerify(exactly = 1) { repository.updateFile("c1", "d1", file) }
        assertEquals(false, viewModel.state.value.showForm)
    }

    @Test
    fun `download writes bytes to selected uri`() = runTest {
        val bytes = "pdf".toByteArray()
        coEvery { repository.getDocuments("c1") } returns
            ApiResult.Success(listOf(document(kind = "FILE")))
        coEvery {
            repository.downloadDocument(
                "c1",
                "d1",
                "plan.pdf",
                "application/pdf",
            )
        } returns ApiResult.Success(
            DownloadedDocument("plan.pdf", "application/pdf", bytes),
        )

        val viewModel = viewModel()
        viewModel.load("c1")
        advanceUntilIdle()
        viewModel.download(viewModel.state.value.documents.single(), "content://target")
        advanceUntilIdle()

        val written = slot<ByteArray>()
        verify { fileWriter.write("content://target", capture(written)) }
        assertArrayEquals(bytes, written.captured)
        assertNull(viewModel.state.value.actionError)
    }

    private fun document(
        id: String = "d1",
        kind: String = "TABLE",
        title: String = "Документ",
        sortOrder: Int = 2,
    ) = ConcertDocument(
        id = id,
        concertId = "c1",
        kind = kind,
        title = title,
        description = null,
        content = if (kind == "TABLE") "Текст" else null,
        fileName = if (kind == "FILE") "plan.pdf" else null,
        contentType = if (kind == "FILE") "application/pdf" else null,
        sizeBytes = if (kind == "FILE") 5L else null,
        sortOrder = sortOrder,
    )
}
