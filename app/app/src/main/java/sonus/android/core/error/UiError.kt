package sonus.android.core.error

import androidx.annotation.StringRes
import sonus.android.R
import sonus.android.core.ui.UiText

enum class ErrorKind {
    NETWORK,
    VALIDATION,
    UNAUTHORIZED,
    BLOCKED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    TOO_MANY_REQUESTS,
    SERVER,
    UNKNOWN;

    @StringRes
    fun defaultMessageRes(): Int = when (this) {
        NETWORK -> R.string.error_network
        VALIDATION -> R.string.error_unknown
        UNAUTHORIZED -> R.string.error_unauthorized
        BLOCKED -> R.string.error_blocked
        FORBIDDEN -> R.string.error_forbidden
        NOT_FOUND -> R.string.error_not_found
        CONFLICT -> R.string.error_conflict
        TOO_MANY_REQUESTS -> R.string.error_too_many_requests
        SERVER -> R.string.error_server
        UNKNOWN -> R.string.error_unknown
    }
}

data class UiError(
    val kind: ErrorKind,
    val message: UiText? = null,
    val code: String? = null,
    val httpStatus: Int? = null,
    val fieldErrors: Map<String, UiText> = emptyMap(),
)
