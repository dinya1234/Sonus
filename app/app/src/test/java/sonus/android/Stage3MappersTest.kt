package sonus.android

import sonus.android.data.remote.displayName
import sonus.android.data.remote.dto.AccessListEntryResponseDto
import sonus.android.data.remote.dto.ConcertStatsResponseDto
import sonus.android.data.remote.dto.ConcertSummaryDto
import sonus.android.data.remote.dto.EmploymentResponseDto
import sonus.android.data.remote.dto.MerchItemResponseDto
import sonus.android.data.remote.dto.MerchOperationItemDto
import sonus.android.data.remote.dto.MerchOperationResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import sonus.android.data.remote.dto.TicketImportResponseDto
import sonus.android.data.remote.dto.TicketScanResponseDto
import sonus.android.data.remote.dto.TimingResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import sonus.android.data.remote.toDirectoryUser
import sonus.android.data.remote.toDomain
import sonus.android.data.remote.toStaffMember
import org.junit.Assert.assertEquals
import org.junit.Test

class Stage3MappersTest {

    @Test
    fun `staff member maps nested user`() {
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
            user = user(),
            role = "MANAGER",
            status = "ACTIVE",
        )

        val staff = dto.toStaffMember()

        assertEquals("e1", staff.id)
        assertEquals("u1", staff.userId)
        assertEquals("Иван Иванов", staff.userName)
        assertEquals("user@example.com", staff.email)
        assertEquals("MANAGER", staff.role)
        assertEquals("ACTIVE", staff.status)
    }

    @Test
    fun `directory user falls back to email when name blank`() {
        val blankName = UserSummaryDto(id = "u2", email = "two@example.com", firstName = "", lastName = "")

        assertEquals("two@example.com", blankName.displayName)
        assertEquals("two@example.com", blankName.toDirectoryUser().fullName)
        assertEquals("Иван Иванов", user().toDirectoryUser().fullName)
    }

    @Test
    fun `access entry keeps used marker`() {
        val dto = AccessListEntryResponseDto(
            id = "a1",
            fullName = "Гость",
            phone = "+7 900",
            note = "VIP",
            used = true,
            usedAt = "2026-05-20T18:00:00Z",
            checkedBy = user(),
        )

        val entry = dto.toDomain()

        assertEquals("a1", entry.id)
        assertEquals("Гость", entry.fullName)
        assertEquals("+7 900", entry.phone)
        assertEquals("VIP", entry.note)
        assertEquals(true, entry.used)
        assertEquals("2026-05-20T18:00:00Z", entry.usedAt)
        assertEquals("Иван Иванов", entry.checkedBy?.fullName)
    }

    @Test
    fun `ticket scan maps nested scanner`() {
        val result = TicketScanResponseDto(
            ticketId = "t1",
            number = "42",
            used = true,
            usedAt = "2026-05-20T19:00:00Z",
            scannedBy = user(),
        ).toDomain()

        assertEquals("t1", result.ticketId)
        assertEquals("42", result.number)
        assertEquals(true, result.used)
        assertEquals("2026-05-20T19:00:00Z", result.usedAt)
        assertEquals("u1", result.scannedBy?.id)
        assertEquals("Иван Иванов", result.scannedBy?.fullName)
    }

    @Test
    fun `timing keeps all fields`() {
        val dto = TimingResponseDto(
            id = "t1",
            title = "Двери",
            description = "Открытие",
            type = "DOORS_OPEN",
            startsAt = "2026-05-20T18:00:00Z",
            endsAt = "2026-05-20T18:30:00Z",
            sortOrder = 3,
        )

        val entry = dto.toDomain()

        assertEquals("t1", entry.id)
        assertEquals("Двери", entry.title)
        assertEquals("Открытие", entry.description)
        assertEquals("DOORS_OPEN", entry.type)
        assertEquals("2026-05-20T18:00:00Z", entry.startsAt)
        assertEquals("2026-05-20T18:30:00Z", entry.endsAt)
        assertEquals(3, entry.sortOrder)
    }

    @Test
    fun `stats and import result map counters`() {
        val stats = ConcertStatsResponseDto(
            concertId = "c1",
            ticketsTotal = 10,
            ticketsScanned = 4,
            ticketsRemaining = 6,
            accessListTotal = 5,
            accessListChecked = 2,
            accessListRemaining = 3,
        ).toDomain()
        val import = TicketImportResponseDto("c1", imported = 8, skipped = 2).toDomain()

        assertEquals("c1", stats.concertId)
        assertEquals(4, stats.ticketsScanned)
        assertEquals(3, stats.accessListRemaining)
        assertEquals(8, import.imported)
        assertEquals(2, import.skipped)
    }

    @Test
    fun `merch item operation and stats map all fields`() {
        val item = MerchItemResponseDto(
            id = "m1",
            name = "Футболка",
            description = "Размер M",
            price = 1500.0,
            availableQuantity = 7,
            imageUrl = "https://example.com/tshirt.png",
        ).toDomain()
        val operation = MerchOperationResponseDto(
            id = "o1",
            concertId = "c1",
            seller = user(),
            totalAmount = 3000.0,
            items = listOf(
                MerchOperationItemDto(
                    itemId = "m1",
                    name = "Футболка",
                    quantity = 2,
                    unitPrice = 1500.0,
                    lineTotal = 3000.0,
                ),
            ),
            createdAt = "2026-05-20T19:00:00Z",
        ).toDomain()
        val stats = MerchStatsResponseDto(
            concertId = "c1",
            itemsTotal = 3,
            itemsSold = 5,
            itemsRemaining = 2,
            operationsCount = 4,
            revenue = 7500.0,
        ).toDomain()

        assertEquals("m1", item.id)
        assertEquals(1500.0, item.price, 0.0)
        assertEquals(7, item.availableQuantity)
        assertEquals("Размер M", item.description)
        assertEquals("o1", operation.id)
        assertEquals(3000.0, operation.totalAmount, 0.0)
        assertEquals("u1", operation.seller?.id)
        assertEquals("Футболка", operation.items.single().name)
        assertEquals(3000.0, operation.items.single().lineTotal, 0.0)
        assertEquals("c1", stats.concertId)
        assertEquals(5, stats.itemsSold)
        assertEquals(4, stats.operationsCount)
        assertEquals(7500.0, stats.revenue, 0.0)
    }

    private fun user() = UserSummaryDto(
        id = "u1",
        email = "user@example.com",
        firstName = "Иван",
        lastName = "Иванов",
    )
}
