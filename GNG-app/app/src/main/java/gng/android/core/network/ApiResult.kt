package gng.android.core.network

import gng.android.core.error.UiError

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(val error: UiError) : ApiResult<Nothing>
}
