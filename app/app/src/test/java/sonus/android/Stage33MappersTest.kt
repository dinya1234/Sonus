package sonus.android

import sonus.android.data.remote.dto.DashboardAccessListDto
import sonus.android.data.remote.dto.DashboardConcertDto
import sonus.android.data.remote.dto.DashboardResponseDto
import sonus.android.data.remote.dto.DashboardRiderDto
import sonus.android.data.remote.dto.DashboardTicketsDto
import sonus.android.data.remote.dto.GuideResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import sonus.android.data.remote.dto.PurchaseRiderItemRequestDto
import sonus.android.data.remote.dto.RiderItemRequestDto
import sonus.android.data.remote.dto.RiderItemResponseDto
import sonus.android.data.remote.dto.RiderResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import sonus.android.data.remote.toDomain
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage33MappersTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = false
    }

    @Test
    fun `dashboard maps concert role counters and missing sections`() {
        val dashboard = dashboard().toDomain()

        assertEquals("e1", dashboard.employmentId)
        assertEquals("MANAGER", dashboard.role)
        assertEquals("ACTIVE", dashboard.status)
        assertEquals("c1", dashboard.concert.id)
        assertEquals("Вход с 18:00", dashboard.concert.pinnedText)
        assertEquals("manager@example.com", dashboard.concert.contacts)
        assertEquals(100, dashboard.tickets?.total)
        assertEquals(40, dashboard.tickets?.done)
        assertEquals(60, dashboard.tickets?.remaining)
        assertEquals(3, dashboard.accessList?.done)
        assertEquals(7, dashboard.accessList?.remaining)
        assertEquals(5, dashboard.merch?.itemsSold)
        assertEquals(7500.0, dashboard.merch?.revenue ?: 0.0, 0.0)
        assertEquals(true, dashboard.rider?.exists)
        assertEquals("CONFIRMED", dashboard.rider?.status)
        assertEquals(2, dashboard.rider?.itemsPurchased)
        assertEquals(false, dashboard.rider?.editable)

        val withoutSections = dashboard().copy(tickets = null, accessList = null, rider = null).toDomain()
        assertNull(withoutSections.tickets)
        assertNull(withoutSections.accessList)
        assertNull(withoutSections.rider)
    }

    @Test
    fun `guide maps content and timestamps`() {
        val guide = GuideResponseDto(
            id = "g1",
            role = "SCAN",
            title = "Сканер",
            content = "# Инструкция",
            createdAt = "2026-01-01T10:00:00Z",
            updatedAt = "2026-01-02T11:00:00Z",
        ).toDomain()

        assertEquals("g1", guide.id)
        assertEquals("SCAN", guide.role)
        assertEquals("# Инструкция", guide.content)
        assertEquals("2026-01-01T10:00:00Z", guide.createdAt)
        assertEquals("2026-01-02T11:00:00Z", guide.updatedAt)
    }

    @Test
    fun `rider maps nested purchase user and item fields`() {
        val rider = rider().toDomain()

        assertEquals("r1", rider.id)
        assertEquals("c1", rider.concertId)
        assertEquals("DRAFT", rider.status)
        assertEquals("u1", rider.createdBy?.id)
        assertEquals("Иван Иванов", rider.confirmedBy?.fullName)
        assertEquals("i1", rider.items.single().id)
        assertEquals("бутылка", rider.items.single().unit)
        assertEquals(true, rider.items.single().purchased)
        assertEquals("u2", rider.items.single().purchasedBy?.id)
        assertEquals("2026-05-20T19:00:00Z", rider.items.single().purchasedAt)
    }

    @Test
    fun `rider requests omit unset optional fields`() {
        val create = json.encodeToString(
            RiderItemRequestDto(name = "Вода", description = null, quantity = 2, unit = null),
        )
        val purchase = json.encodeToString(PurchaseRiderItemRequestDto(true))

        assertTrue(create.contains("\"name\":\"Вода\""))
        assertFalse(create.contains("description"))
        assertFalse(create.contains("unit"))
        assertTrue(purchase.contains("\"purchased\":true"))
    }

    private fun concert() = DashboardConcertDto(
        id = "c1",
        title = "Фестиваль",
        city = "Москва",
        venue = "Стадион",
        startsAt = "2026-06-12T18:00:00Z",
        status = "PUBLISHED",
        pinnedText = "Вход с 18:00",
        contacts = "manager@example.com",
    )

    private fun dashboard() = DashboardResponseDto(
        employmentId = "e1",
        role = "MANAGER",
        status = "ACTIVE",
        concert = concert(),
        tickets = DashboardTicketsDto(total = 100, scanned = 40, remaining = 60),
        accessList = DashboardAccessListDto(total = 10, checked = 3, remaining = 7),
        merch = MerchStatsResponseDto(
            concertId = "c1",
            itemsTotal = 3,
            itemsSold = 5,
            itemsRemaining = 2,
            operationsCount = 4,
            revenue = 7500.0,
        ),
        rider = DashboardRiderDto(
            exists = true,
            status = "CONFIRMED",
            itemsTotal = 4,
            itemsPurchased = 2,
            itemsRemaining = 2,
            editable = false,
        ),
    )

    private fun user(id: String) = UserSummaryDto(
        id = id,
        email = "$id@example.com",
        firstName = "Иван",
        lastName = "Иванов",
    )

    private fun rider() = RiderResponseDto(
        id = "r1",
        concertId = "c1",
        status = "DRAFT",
        createdBy = user("u1"),
        confirmedBy = user("u2"),
        confirmedAt = null,
        items = listOf(
            RiderItemResponseDto(
                id = "i1",
                name = "Вода",
                quantity = 24,
                unit = "бутылка",
                purchased = true,
                purchasedBy = user("u2"),
                purchasedAt = "2026-05-20T19:00:00Z",
            ),
        ),
    )
}
