package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ConcertDocumentResponseDto(
    val id: String,
    val concertId: String,
    val kind: String,
    val title: String,
    val description: String? = null,
    val content: String? = null,
    val fileName: String? = null,
    val contentType: String? = null,
    val sizeBytes: Long? = null,
    val url: String? = null,
    val sortOrder: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class CreateTableDocumentRequestDto(
    val title: String,
    val description: String? = null,
    val content: String,
    val sortOrder: Int = 0,
)

@Serializable
data class UpdateDocumentRequestDto(
    val title: String,
    val description: String? = null,
    val content: String? = null,
    val sortOrder: Int = 0,
)
