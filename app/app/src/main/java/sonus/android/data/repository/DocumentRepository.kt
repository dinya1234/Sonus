package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.ConcertDocument
import sonus.android.domain.model.DocumentUpload
import sonus.android.domain.model.DownloadedDocument

const val MAX_DOCUMENT_BYTES = 25L * 1024 * 1024

interface DocumentRepository {

    suspend fun getDocuments(concertId: String): ApiResult<List<ConcertDocument>>

    suspend fun createTable(
        concertId: String,
        title: String,
        description: String?,
        content: String,
        sortOrder: Int,
    ): ApiResult<ConcertDocument>

    suspend fun updateDocument(
        concertId: String,
        documentId: String,
        title: String,
        description: String?,
        content: String?,
        sortOrder: Int,
    ): ApiResult<ConcertDocument>

    suspend fun createFile(
        concertId: String,
        title: String,
        description: String?,
        sortOrder: Int,
        file: DocumentUpload,
    ): ApiResult<ConcertDocument>

    suspend fun updateFile(
        concertId: String,
        documentId: String,
        file: DocumentUpload,
    ): ApiResult<ConcertDocument>

    suspend fun deleteDocument(concertId: String, documentId: String): ApiResult<Unit>

    suspend fun downloadDocument(
        concertId: String,
        documentId: String,
        fileName: String,
        contentType: String,
    ): ApiResult<DownloadedDocument>
}

interface DocumentFileWriter {
    fun write(uri: String, bytes: ByteArray)
}
