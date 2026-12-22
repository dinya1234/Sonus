package sonus.android

import sonus.android.data.remote.dto.ConcertResponseDto
import sonus.android.data.remote.dto.ConcertSummaryDto
import sonus.android.data.remote.dto.EmploymentResponseDto
import sonus.android.data.remote.dto.PageResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import sonus.android.data.remote.toConcertPage
import sonus.android.data.remote.toDomain
import org.junit.Assert.assertEquals
import org.junit.Test

class Stage2MappersTest {

    @Test
    fun `concert dto maps all fields`() {
        val dto = ConcertResponseDto(
            id = "c1",
            title = "Rock",
            description = "desc",
            pinnedText = "pinned",
            contacts = "contacts",
            city = "Москва",
            venue = "Kroks",
            startsAt = "2026-05-20T18:30:00Z",
            status = "PUBLISHED",
        )

        val concert = dto.toDomain()

        assertEquals("c1", concert.id)
        assertEquals("Rock", concert.title)
        assertEquals("desc", concert.description)
        assertEquals("pinned", concert.pinnedText)
        assertEquals("contacts", concert.contacts)
        assertEquals("Москва", concert.city)
        assertEquals("Kroks", concert.venue)
        assertEquals("2026-05-20T18:30:00Z", concert.startsAt)
        assertEquals("PUBLISHED", concert.status)
    }

    @Test
    fun `page keeps server order and meta`() {
        val first = concertDto("c2", "Второй")
        val second = concertDto("c1", "Первый")
        val dto = PageResponseDto(
            items = listOf(first, second),
            page = 1,
            size = 2,
            totalElements = 5,
            totalPages = 3,
            hasNext = true,
            hasPrevious = true,
        )

        val page = dto.toConcertPage()

        assertEquals(listOf("c2", "c1"), page.items.map { it.id })
        assertEquals(1, page.page)
        assertEquals(2, page.size)
        assertEquals(5L, page.totalElements)
        assertEquals(3, page.totalPages)
        assertEquals(true, page.hasNext)
        assertEquals(true, page.hasPrevious)
    }

    @Test
    fun `employment uses nested concert summary`() {
        val dto = EmploymentResponseDto(
            id = "e1",
            concert = ConcertSummaryDto(
                id = "c1",
                title = "Rock",
                city = "Москва",
                venue = "Kroks",
                startsAt = "2026-05-20T18:30:00Z",
                status = "PUBLISHED",
            ),
            user = UserSummaryDto(
                id = "u1",
                email = "user@example.com",
                firstName = "Иван",
                lastName = "Иванов",
            ),
            role = "SCAN",
            status = "ACTIVE",
        )

        val employment = dto.toDomain()

        assertEquals("e1", employment.id)
        assertEquals("c1", employment.concertId)
        assertEquals("Rock", employment.concertTitle)
        assertEquals("Москва", employment.city)
        assertEquals("Kroks", employment.venue)
        assertEquals("SCAN", employment.role)
        assertEquals("ACTIVE", employment.status)
    }

    private fun concertDto(id: String, title: String) = ConcertResponseDto(
        id = id,
        title = title,
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "PUBLISHED",
    )
}
