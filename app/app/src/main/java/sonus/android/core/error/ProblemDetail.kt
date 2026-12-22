package sonus.android.core.error

import kotlinx.serialization.Serializable

@Serializable
data class ProblemDetail(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    val instance: String? = null,
    val code: String? = null,
    val errors: Map<String, String>? = null,
)
