package sonus.android.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class PageResponseDto<T>(
    val items: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 50,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)
