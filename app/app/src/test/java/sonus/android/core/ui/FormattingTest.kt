package sonus.android.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset

class FormattingTest {

    @Test
    fun `avatar relative path is resolved against origin`() {
        val resolver = AvatarUrlResolver("http://10.0.2.2:8080/api/v1/")

        assertEquals(
            "http://10.0.2.2:8080/api/v1/users/u1/avatar",
            resolver.resolve("/api/v1/users/u1/avatar"),
        )
    }

    @Test
    fun `avatar absolute url kept and blank value ignored`() {
        val resolver = AvatarUrlResolver("http://10.0.2.2:8080/api/v1/")

        assertEquals("https://cdn.example.com/a.png", resolver.resolve("https://cdn.example.com/a.png"))
        assertEquals(null, resolver.resolve(null))
        assertEquals(null, resolver.resolve("   "))
    }

    @Test
    fun `iso date formatted in russian`() {
        assertEquals(
            "20 мая 2026, 18:30",
            ConcertFormatter.formatDateTime("2026-05-20T18:30:00Z", ZoneOffset.UTC),
        )
    }

    @Test
    fun `unknown date format stays untouched`() {
        assertEquals("september", ConcertFormatter.formatDateTime("september", ZoneOffset.UTC))
    }
}
