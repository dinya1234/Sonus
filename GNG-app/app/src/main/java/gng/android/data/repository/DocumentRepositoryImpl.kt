package gng.android.data.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.CreateTableDocumentRequestDto
import gng.android.data.remote.dto.UpdateDocumentRequestDto
import gng.android.data.remote.toDomain
import gng.android.domain.model.ConcertDocument
import gng.android.domain.model.DocumentUpload
import gng.android.domain.model.DownloadedDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
    private val fileReader: AttachmentFileReader,
) : DocumentRepository {

    override suspend fun getDocuments(concertId: String): ApiResult<List<ConcertDocument>> =
        safeApiCall(errorMapper) { api.getDocuments(concertId).map { it.toDomain() } }

    override suspend fun createTable(
        concertId: String,
        title: String,
        description: String?,
        content: String,
        sortOrder: Int,
    ): ApiResult<ConcertDocument> = safeApiCall(errorMapper) {
        api.createTableDocument(
            concertId,
            CreateTableDocumentRequestDto(
                title = title.trim(),
                description = clean(description),
                content = content,
                sortOrder = sortOrder,
            ),
        ).toDomain()
    }

    override suspend fun updateDocument(
        concertId: String,
        documentId: String,
        title: String,
        description: String?,
        content: String?,
        sortOrder: Int,
    ): ApiResult<ConcertDocument> = safeApiCall(errorMapper) {
        api.updateDocument(
            concertId,
            documentId,
            UpdateDocumentRequestDto(
                title = title.trim(),
                description = clean(description),
                content = content,
                sortOrder = sortOrder,
            ),
        ).toDomain()
    }

    override suspend fun createFile(
        concertId: String,
        title: String,
        description: String?,
        sortOrder: Int,
        file: DocumentUpload,
    ): ApiResult<ConcertDocument> = safeApiCall(errorMapper) {
        api.createFileDocument(
            concertId = concertId,
            title = textPart(title.trim()),
            description = clean(description)?.let(::textPart),
            sortOrder = textPart(sortOrder.toString()),
            file = filePart(file),
        ).toDomain()
    }

    override suspend fun updateFile(
        concertId: String,
        documentId: String,
        file: DocumentUpload,
    ): ApiResult<ConcertDocument> = safeApiCall(errorMapper) {
        api.updateDocumentFile(
            concertId = concertId,
            documentId = documentId,
            file = filePart(file),
        ).toDomain()
    }

    override suspend fun deleteDocument(
        concertId: String,
        documentId: String,
    ): ApiResult<Unit> = safeApiCall(errorMapper) {
        api.deleteDocument(concertId, documentId)
        Unit
    }

    override suspend fun downloadDocument(
        concertId: String,
        documentId: String,
        fileName: String,
        contentType: String,
    ): ApiResult<DownloadedDocument> = safeApiCall(errorMapper) {
        val body = api.getDocumentFile(concertId, documentId)
        val bytes = withContext(Dispatchers.IO) { body.bytes() }
        DownloadedDocument(
            fileName = fileName,
            contentType = body.contentType()?.toString()?.takeIf { it.isNotBlank() }
                ?: contentType,
            bytes = bytes,
        )
    }

    private suspend fun filePart(file: DocumentUpload): MultipartBody.Part {
        val bytes = withContext(Dispatchers.IO) {
            fileReader.read(file.uri, MAX_DOCUMENT_BYTES)
        }
        val mediaType = file.contentType?.toMediaTypeOrNull()
            ?: "application/octet-stream".toMediaTypeOrNull()
        return MultipartBody.Part.createFormData(
            "file",
            file.fileName,
            bytes.toRequestBody(mediaType),
        )
    }

    private fun textPart(value: String): RequestBody =
        value.toRequestBody("text/plain".toMediaTypeOrNull())

    private fun clean(value: String?): String? = value?.trim()?.ifEmpty { null }
}

@Singleton
class ContentResolverDocumentFileWriter @Inject constructor(
    @ApplicationContext private val context: Context,
) : DocumentFileWriter {

    override fun write(uri: String, bytes: ByteArray) {
        val output = context.contentResolver.openOutputStream(Uri.parse(uri))
            ?: throw IOException("Не удалось сохранить документ")
        output.use { it.write(bytes) }
    }
}
