package sonus.android.core.error

import sonus.android.core.ui.UiText
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ErrorMapper @Inject constructor(
    private val json: Json,
) {

    fun map(throwable: Throwable): UiError = when (throwable) {
        is HttpException -> fromHttp(throwable)
        is IOException -> UiError(ErrorKind.NETWORK)
        is SerializationException -> UiError(ErrorKind.UNKNOWN, code = "SERIALIZATION_ERROR")
        else -> UiError(ErrorKind.UNKNOWN)
    }

    private fun fromHttp(exception: HttpException): UiError {
        val status = exception.code()
        val problem = parseProblem(exception)
        val kind = when {
            problem?.code == CODE_USER_BLOCKED -> ErrorKind.BLOCKED
            status == 400 -> ErrorKind.VALIDATION
            status == 401 -> ErrorKind.UNAUTHORIZED
            status == 403 -> ErrorKind.FORBIDDEN
            status == 404 -> ErrorKind.NOT_FOUND
            status == 409 -> ErrorKind.CONFLICT
            status == 429 -> ErrorKind.TOO_MANY_REQUESTS
            status in 500..599 -> ErrorKind.SERVER
            else -> ErrorKind.UNKNOWN
        }
        val message = problem?.detail?.takeIf { it.isNotBlank() }
            ?: problem?.title?.takeIf { it.isNotBlank() }

        return UiError(
            kind = kind,
            message = message?.let { UiText.Raw(it) },
            code = problem?.code,
            httpStatus = status,
            fieldErrors = problem?.errors.orEmpty()
                .mapValues { (_, value) -> UiText.Raw(value) },
        )
    }

    private fun parseProblem(exception: HttpException): ProblemDetail? {
        val body = exception.response()?.errorBody()?.string() ?: return null
        return runCatching { json.decodeFromString<ProblemDetail>(body) }.getOrNull()
    }

    companion object {
        const val CODE_USER_BLOCKED = "USER_BLOCKED"
    }
}
