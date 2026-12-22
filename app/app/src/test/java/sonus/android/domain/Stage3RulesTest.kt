package sonus.android.domain

import sonus.android.domain.model.Employment
import sonus.android.domain.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage3RulesTest {

    @Test
    fun `platform flags grant access`() {
        assertTrue(ConcertRules.canManageConcert(user(isManager = true), emptyList(), "c1"))
        assertTrue(ConcertRules.canManageConcert(user(isAdmin = true), emptyList(), "c1"))
        assertTrue(ConcertRules.canCreateConcert(user(isManager = true)))
        assertTrue(ConcertRules.canCreateConcert(user(isAdmin = true)))
        assertFalse(ConcertRules.canCreateConcert(user()))
    }

    @Test
    fun `concert role grants access only when active`() {
        val activeManager = employment("c1", "MANAGER", "ACTIVE")
        val cancelledAdmin = employment("c1", "CONCERT_ADMIN", "CANCELLED")
        val otherConcert = employment("c2", "MANAGER", "ACTIVE")

        assertTrue(ConcertRules.canManageConcert(user(), listOf(activeManager), "c1"))
        assertFalse(ConcertRules.canManageConcert(user(), listOf(cancelledAdmin), "c1"))
        assertFalse(ConcertRules.canManageConcert(user(), listOf(otherConcert), "c1"))
        assertFalse(ConcertRules.canManageConcert(user(), listOf(employment("c1", "SCAN", "ACTIVE")), "c1"))
    }

    @Test
    fun `only admin can assign manager role`() {
        assertTrue(ConcertRules.canAssignManager(user(isAdmin = true)))
        assertFalse(ConcertRules.canAssignManager(user(isManager = true)))

        assertEquals(
            listOf("SCAN", "MERCH", "PHOTOGRAPHER", "CONCERT_ADMIN", "MANAGER"),
            ConcertRules.selectableRoles(user(isAdmin = true)),
        )
        assertEquals(
            listOf("SCAN", "MERCH", "PHOTOGRAPHER", "CONCERT_ADMIN"),
            ConcertRules.selectableRoles(user(isManager = true)),
        )
        assertEquals(
            listOf("SCAN", "MERCH", "PHOTOGRAPHER", "CONCERT_ADMIN"),
            ConcertRules.selectableRoles(user(isManager = true)),
        )
        assertFalse(ConcertRules.canChangeStaffRole(user(isManager = true), "MANAGER", "SCAN"))
        assertFalse(ConcertRules.canRemoveStaff(user(isManager = true), "MANAGER"))
        assertTrue(ConcertRules.canChangeStaffRole(user(isManager = true), "SCAN", "CONCERT_ADMIN"))
        assertTrue(ConcertRules.canChangeStaffRole(user(isAdmin = true), "MANAGER", "SCAN"))
        assertTrue(ConcertRules.canRemoveStaff(user(isAdmin = true), "MANAGER"))
    }

    @Test
    fun `scan access requires active scan role or platform flag`() {
        assertTrue(
            ConcertRules.canScanConcert(
                user(),
                listOf(employment("c1", "SCAN", "ACTIVE")),
                "c1",
            ),
        )
        assertTrue(ConcertRules.canScanConcert(user(isManager = true), emptyList(), "c1"))
        assertTrue(ConcertRules.canScanConcert(user(isAdmin = true), emptyList(), "c1"))
        assertFalse(
            ConcertRules.canScanConcert(
                user(),
                listOf(employment("c1", "SCAN", "CANCELLED")),
                "c1",
            ),
        )
        assertFalse(
            ConcertRules.canScanConcert(
                user(),
                listOf(employment("c2", "SCAN", "ACTIVE")),
                "c1",
            ),
        )
        assertFalse(
            ConcertRules.canScanConcert(
                user(),
                listOf(employment("c1", "MERCH", "ACTIVE")),
                "c1",
            ),
        )
    }

    @Test
    fun `merch sale requires active merch role or platform flag`() {
        assertTrue(
            ConcertRules.canMerchConcert(
                user(),
                listOf(employment("c1", "MERCH", "ACTIVE")),
                "c1",
            ),
        )
        assertTrue(
            ConcertRules.canMerchConcert(
                user(),
                listOf(employment("c1", "CONCERT_ADMIN", "ACTIVE")),
                "c1",
            ),
        )
        assertTrue(ConcertRules.canMerchConcert(user(isManager = true), emptyList(), "c1"))
        assertTrue(ConcertRules.canMerchConcert(user(isAdmin = true), emptyList(), "c1"))
        assertFalse(
            ConcertRules.canMerchConcert(
                user(),
                listOf(employment("c1", "MERCH", "CANCELLED")),
                "c1",
            ),
        )
        assertFalse(
            ConcertRules.canMerchConcert(
                user(),
                listOf(employment("c2", "MERCH", "ACTIVE")),
                "c1",
            ),
        )
        assertFalse(
            ConcertRules.canMerchConcert(
                user(),
                listOf(employment("c1", "SCAN", "ACTIVE")),
                "c1",
            ),
        )
    }

    @Test
    fun `status transitions follow backend rules`() {
        assertEquals(
            listOf("PUBLISHED", "CANCELLED"),
            ConcertRules.allowedStatusTransitions("DRAFT"),
        )
        assertEquals(
            listOf("COMPLETED", "CANCELLED"),
            ConcertRules.allowedStatusTransitions("PUBLISHED"),
        )
        assertTrue(ConcertRules.allowedStatusTransitions("CANCELLED").isEmpty())
        assertTrue(ConcertRules.allowedStatusTransitions("COMPLETED").isEmpty())
        assertTrue(ConcertRules.allowedStatusTransitions("UNKNOWN").isEmpty())
    }

    private fun user(
        isManager: Boolean = false,
        isAdmin: Boolean = false,
    ) = User(
        id = "u1",
        email = "user@example.com",
        firstName = "Иван",
        lastName = "Иванов",
        isManager = isManager,
        isAdmin = isAdmin,
    )

    private fun employment(concertId: String, role: String, status: String) = Employment(
        id = "e1",
        concertId = concertId,
        concertTitle = "Rock",
        city = "Москва",
        venue = "Kroks",
        startsAt = "2026-05-20T18:30:00Z",
        role = role,
        status = status,
    )
}
