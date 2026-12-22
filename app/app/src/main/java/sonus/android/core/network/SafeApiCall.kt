package sonus.android.core.network

import sonus.android.core.error.ErrorMapper
import kotlinx.coroutines.CancellationException

suspend fun <T> safeApiCall(
    errorMapper: ErrorMapper,
    block: suspend () -> T,
): ApiResult<T> = try {
    ApiResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    ApiResult.Error(errorMapper.map(e))
}
