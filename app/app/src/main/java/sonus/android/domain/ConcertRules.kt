package sonus.android.domain

import sonus.android.domain.model.Employment
import sonus.android.domain.model.User

object ConcertRules {

    const val ROLE_SCAN = "SCAN"
    const val ROLE_MERCH = "MERCH"
    const val ROLE_PHOTOGRAPHER = "PHOTOGRAPHER"
    const val ROLE_CONCERT_ADMIN = "CONCERT_ADMIN"
    const val ROLE_MANAGER = "MANAGER"

    const val STATUS_DRAFT = "DRAFT"
    const val STATUS_PUBLISHED = "PUBLISHED"
    const val STATUS_CANCELLED = "CANCELLED"
    const val STATUS_COMPLETED = "COMPLETED"

    const val EMPLOYMENT_ACTIVE = "ACTIVE"

    val ROLES = listOf(ROLE_SCAN, ROLE_MERCH, ROLE_PHOTOGRAPHER, ROLE_CONCERT_ADMIN, ROLE_MANAGER)

    fun canManageConcert(
        user: User?,
        employments: List<Employment>,
        concertId: String,
    ): Boolean = user?.isManager == true ||
        user?.isAdmin == true ||
        employments.any { employment ->
            employment.concertId == concertId &&
                employment.status == EMPLOYMENT_ACTIVE &&
                employment.role in setOf(ROLE_MANAGER, ROLE_CONCERT_ADMIN)
        }

    fun canCreateConcert(user: User?): Boolean = user?.isManager == true || user?.isAdmin == true

    fun canScanConcert(
        user: User?,
        employments: List<Employment>,
        concertId: String,
    ): Boolean = user?.isManager == true ||
        user?.isAdmin == true ||
        employments.any { employment ->
            employment.concertId == concertId &&
                employment.status == EMPLOYMENT_ACTIVE &&
                employment.role in setOf(ROLE_SCAN, ROLE_CONCERT_ADMIN, ROLE_MANAGER)
        }

    fun canMerchConcert(
        user: User?,
        employments: List<Employment>,
        concertId: String,
    ): Boolean = user?.isManager == true ||
        user?.isAdmin == true ||
        employments.any { employment ->
            employment.concertId == concertId &&
                employment.status == EMPLOYMENT_ACTIVE &&
                employment.role in setOf(ROLE_MERCH, ROLE_CONCERT_ADMIN, ROLE_MANAGER)
        }

    fun canAssignManager(user: User?): Boolean = user?.isAdmin == true

    fun canEditManagerRole(user: User?, role: String): Boolean =
        role != ROLE_MANAGER || canAssignManager(user)

    fun canChangeStaffRole(user: User?, currentRole: String, newRole: String): Boolean =
        canEditManagerRole(user, currentRole) && canEditManagerRole(user, newRole)

    fun canRemoveStaff(user: User?, role: String): Boolean = canEditManagerRole(user, role)

    fun selectableRoles(user: User?): List<String> = ROLES.filter { canEditManagerRole(user, it) }

    fun allowedStatusTransitions(status: String): List<String> = when (status) {
        STATUS_DRAFT -> listOf(STATUS_PUBLISHED, STATUS_CANCELLED)
        STATUS_PUBLISHED -> listOf(STATUS_COMPLETED, STATUS_CANCELLED)
        else -> emptyList()
    }
}
