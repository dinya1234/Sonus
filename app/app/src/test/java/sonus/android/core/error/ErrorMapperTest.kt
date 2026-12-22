package sonus.android.core.error

import sonus.android.core.ui.UiText
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ErrorMapperTest {

    private val mapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `validation error exposes detail and field errors`() {
        val error = mapper.map(
            httpException(
                status = 400,
                body = """
                    {
                      "type": "about:blank",
                      "title": "Bad Request",
                      "status": 400,
                      "detail": "email: must be a well-formed email address",
                      "code": "VALIDATION_ERROR",
                      "errors": { "email": "must be a well-formed email address" }
                    }
                """.trimIndent(),
            ),
        )

        assertEquals(ErrorKind.VALIDATION, error.kind)
        assertEquals("VALIDATION_ERROR", error.code)
        assertEquals(400, error.httpStatus)
        assertEquals(
            "email: must be a well-formed email address",
            (error.message as UiText.Raw).value,
        )
        assertEquals(
            "must be a well-formed email address",
            (error.fieldErrors["email"] as UiText.Raw).value,
        )
    }

    @Test
    fun `user blocked code maps to blocked kind`() {
        val error = mapper.map(
            httpException(
                status = 403,
                body = """
                    {
                      "title": "Forbidden",
                      "status": 403,
                      "detail": "User is blocked",
                      "code": "USER_BLOCKED"
                    }
                """.trimIndent(),
            ),
        )

        assertEquals(ErrorKind.BLOCKED, error.kind)
        assertEquals("USER_BLOCKED", error.code)
        assertEquals("User is blocked", (error.message as UiText.Raw).value)
    }

    @Test
    fun `unauthorized maps to unauthorized kind`() {
        val error = mapper.map(
            httpException(
                status = 401,
                body = """{"status":401,"detail":"Bad credentials","code":"INVALID_CREDENTIALS"}""",
            ),
        )

        assertEquals(ErrorKind.UNAUTHORIZED, error.kind)
        assertEquals("INVALID_CREDENTIALS", error.code)
        assertEquals(401, error.httpStatus)
    }

    @Test
    fun `conflict maps to conflict kind`() {
        val error = mapper.map(
            httpException(
                status = 409,
                body = """{"status":409,"detail":"Email already exists","code":"EMAIL_ALREADY_EXISTS"}""",
            ),
        )

        assertEquals(ErrorKind.CONFLICT, error.kind)
        assertEquals("EMAIL_ALREADY_EXISTS", error.code)
    }

    @Test
    fun `server error maps to server kind`() {
        val error = mapper.map(
            httpException(
                status = 500,
                body = """{"status":500,"detail":"Internal error","code":"INTERNAL_ERROR"}""",
            ),
        )

        assertEquals(ErrorKind.SERVER, error.kind)
        assertEquals(500, error.httpStatus)
    }

    @Test
    fun `malformed problem body falls back to status based kind`() {
        val error = mapper.map(httpException(status = 404, body = "not-a-json"))

        assertEquals(ErrorKind.NOT_FOUND, error.kind)
        assertNull(error.code)
    }

    @Test
    fun `io exception maps to network kind`() {
        val error = mapper.map(IOException("no connection"))

        assertEquals(ErrorKind.NETWORK, error.kind)
        assertNull(error.httpStatus)
        assertTrue(error.fieldErrors.isEmpty())
        assertNotNull(error.kind.defaultMessageRes())
    }

    private fun httpException(status: Int, body: String): HttpException =
        HttpException(
            Response.error<Unit>(
                status,
                body.toResponseBody("application/problem+json".toMediaType()),
            ),
        )
}
