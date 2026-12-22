package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.StaffMember
import sonus.android.domain.model.TestTicket
import sonus.android.domain.model.TicketImportResult
import sonus.android.domain.model.TicketRow
import sonus.android.domain.model.TimingEntry

interface ManagerRepository {

    suspend fun createConcert(
        title: String,
        description: String?,
        city: String,
        venue: String,
        startsAt: String,
    ): ApiResult<Concert>

    suspend fun updateConcert(
        concertId: String,
        title: String,
        description: String?,
        city: String,
        venue: String,
        startsAt: String,
    ): ApiResult<Concert>

    suspend fun changeStatus(concertId: String, status: String): ApiResult<Concert>

    suspend fun updatePinnedInfo(
        concertId: String,
        pinnedText: String,
        contacts: String,
    ): ApiResult<Concert>

    suspend fun getStaff(concertId: String): ApiResult<List<StaffMember>>

    suspend fun assignStaff(concertId: String, userId: String, role: String): ApiResult<StaffMember>

    suspend fun updateStaffRole(
        concertId: String,
        employmentId: String,
        role: String,
    ): ApiResult<StaffMember>

    suspend fun removeStaff(concertId: String, employmentId: String): ApiResult<Unit>

    suspend fun searchUsers(query: String): ApiResult<List<DirectoryUser>>

    suspend fun getAccessList(concertId: String): ApiResult<List<AccessEntry>>

    suspend fun createAccessEntry(
        concertId: String,
        fullName: String,
        phone: String?,
        note: String?,
    ): ApiResult<AccessEntry>

    suspend fun updateAccessEntry(
        concertId: String,
        entryId: String,
        fullName: String,
        phone: String?,
        note: String?,
    ): ApiResult<AccessEntry>

    suspend fun deleteAccessEntry(concertId: String, entryId: String): ApiResult<Unit>

    suspend fun getTiming(concertId: String): ApiResult<List<TimingEntry>>

    suspend fun createTiming(
        concertId: String,
        title: String,
        description: String?,
        type: String,
        startsAt: String,
        endsAt: String?,
        sortOrder: Int,
    ): ApiResult<TimingEntry>

    suspend fun updateTiming(
        concertId: String,
        timingId: String,
        title: String,
        description: String?,
        type: String,
        startsAt: String,
        endsAt: String?,
        sortOrder: Int,
    ): ApiResult<TimingEntry>

    suspend fun deleteTiming(concertId: String, timingId: String): ApiResult<Unit>

    suspend fun importTickets(
        concertId: String,
        tickets: List<TicketRow>,
    ): ApiResult<TicketImportResult>

    suspend fun getStats(concertId: String): ApiResult<ConcertStats>

    suspend fun createTestTicket(concertId: String): ApiResult<TestTicket>
}
