package sonus.android.domain

import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage
import org.junit.Assert.assertEquals
import org.junit.Test

class ConcertListReducerTest {

    @Test
    fun `first page replaces current items`() {
        val current = listOf(concert("old"))

        val result = ConcertListReducer.append(current, page(0, "new1", "new2"))

        assertEquals(listOf("new1", "new2"), result.map { it.id })
    }

    @Test
    fun `next page keeps server order and skips duplicates`() {
        val current = listOf(concert("c1"), concert("c2"))

        val result = ConcertListReducer.append(current, page(1, "c2", "c3", "c4"))

        assertEquals(listOf("c1", "c2", "c3", "c4"), result.map { it.id })
    }

    @Test
    fun `empty page keeps current list`() {
        val current = listOf(concert("c1"))

        val result = ConcertListReducer.append(current, page(2))

        assertEquals(listOf("c1"), result.map { it.id })
    }

    private fun page(number: Int, vararg ids: String) = ConcertPage(
        items = ids.map { concert(it) },
        page = number,
        size = 20,
        hasNext = false,
    )

    private fun concert(id: String) = Concert(
        id = id,
        title = id,
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        status = "PUBLISHED",
    )
}
