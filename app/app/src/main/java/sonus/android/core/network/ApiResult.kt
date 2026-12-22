package sonus.android.core.network

import sonus.android.core.error.UiError

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val error: UiError) : ApiResult<Nothing>
}
