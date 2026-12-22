package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.ConcertDocumentResponseDto
import sonus.android.data.remote.dto.UpdateDocumentRequestDto
import sonus.android.domain.model.DocumentUpload
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })
    private val fileReader = mockk<AttachmentFileReader>(relaxed = true)

    private fun repository() = DocumentRepositoryImpl(api, errorMapper, fileReader)

    @Test
    fun `get documents maps backend response`() = runTest {
        coEvery { api.getDocuments("c1") } returns listOf(document())

        val result = repository().getDocuments("c1")

        assertTrue(result is ApiResult.Success)
        val documents = (result as ApiResult.Success).data
        assertEquals("d1", documents.single().id)
        assertEquals("TABLE", documents.single().kind)
        assertEquals(2, documents.single().sortOrder)
    }

    @Test
    fun `create file sends multipart with own 25 MiB limit`() = runTest {
        val title = slot<RequestBody>()
        val description = slot<RequestBody>()
        val sortOrder = slot<RequestBody>()
        val file = slot<MultipartBody.Part>()
        coEvery {
            api.createFileDocument(
                "c1",
                capture(title),
                capture(description),
                capture(sortOrder),
                capture(file),
            )
        } returns document(kind = "FILE")
        everyRead()

        val result = repository().createFile(
            concertId = "c1",
            title = " План ",
            description = " Описание ",
            sortOrder = 3,
            file = DocumentUpload(
                uri = "content://doc/1",
                fileName = "plan.pdf",
                contentType = "application/pdf",
                sizeBytes = 5,
            ),
        )

        assertTrue(result is ApiResult.Success)
        assertEquals("План", title.captured.asText())
        assertEquals("Описание", description.captured.asText())
        assertEquals("3", sortOrder.captured.asText())
        assertEquals("bytes", file.captured.body.asText())
        assertTrue(file.captured.headers!!["Content-Disposition"]!!.contains("plan.pdf"))
        verify { fileReader.read("content://doc/1", MAX_DOCUMENT_BYTES) }
    }

    @Test
    fun `file metadata update omits content field`() = runTest {
        val body = slot<UpdateDocumentRequestDto>()
        coEvery { api.updateDocument("c1", "d1", capture(body)) } returns
            document(kind = "FILE")

        val result = repository().updateDocument(
            concertId = "c1",
            documentId = "d1",
            title = " Новое название ",
            description = null,
            content = null,
            sortOrder = 4,
        )

        assertTrue(result is ApiResult.Success)
        assertEquals("Новое название", body.captured.title)
        val json = Json { encodeDefaults = false }.encodeToString(body.captured)
        assertFalse(json.contains("\"content\""))
        assertFalse(json.contains("\"description\""))
    }

    private fun everyRead() {
        io.mockk.every {
            fileReader.read("content://doc/1", MAX_DOCUMENT_BYTES)
        } returns "bytes".toByteArray()
    }

    private fun RequestBody.asText(): String {
        val buffer = Buffer()
        writeTo(buffer)
        return buffer.readUtf8()
    }

    private fun document(id: String = "d1", kind: String = "TABLE") =
        ConcertDocumentResponseDto(
            id = id,
            concertId = "c1",
            kind = kind,
            title = "Документ",
            description = null,
            content = if (kind == "TABLE") "Текст" else null,
            fileName = if (kind == "FILE") "plan.pdf" else null,
            contentType = if (kind == "FILE") "application/pdf" else null,
            sizeBytes = if (kind == "FILE") 5L else null,
            url = null,
            sortOrder = 2,
            createdAt = null,
            updatedAt = null,
        )
}
