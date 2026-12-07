package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.AccessListEntryRequestDto
import gng.android.data.remote.dto.AssignEmploymentRequestDto
import gng.android.data.remote.dto.ConcertPinnedInfoRequestDto
import gng.android.data.remote.dto.ConcertRequestDto
import gng.android.data.remote.dto.ConcertStatusRequestDto
import gng.android.data.remote.dto.TicketImportItemDto
import gng.android.data.remote.dto.TicketImportRequestDto
import gng.android.data.remote.dto.TimingRequestDto
import gng.android.data.remote.dto.UpdateEmploymentRoleRequestDto
import gng.android.data.remote.toDirectoryUser
import gng.android.data.remote.toDomain
import gng.android.data.remote.toStaffMember
import gng.android.domain.model.AccessEntry
import gng.android.domain.model.Concert
import gng.android.domain.model.ConcertStats
import gng.android.domain.model.DirectoryUser
import gng.android.domain.model.StaffMember
import gng.android.domain.model.TestTicket
import gng.android.domain.model.TicketImportResult
import gng.android.domain.model.TicketRow
import gng.android.domain.model.TimingEntry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ManagerRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
) : ManagerRepository {

    override suspend fun createConcert(
        title: String,
        description: String?,
        city: String,
        venue: String,
        startsAt: String,
    ): ApiResult<Concert> = safeApiCall(errorMapper) {
        api.createConcert(concertRequest(title, description, city, venue, startsAt)).toDomain()
    }

    override suspend fun updateConcert(
        concertId: String,
        title: String,
        description: String?,
        city: String,
        venue: String,
        startsAt: String,
    ): ApiResult<Concert> = safeApiCall(errorMapper) {
        api.updateConcert(
            concertId,
            concertRequest(title, description, city, venue, startsAt),
        ).toDomain()
    }

    override suspend fun changeStatus(concertId: String, status: String): ApiResult<Concert> =
        safeApiCall(errorMapper) {
            api.changeConcertStatus(concertId, ConcertStatusRequestDto(status)).toDomain()
        }

    override suspend fun updatePinnedInfo(
        concertId: String,
        pinnedText: String,
        contacts: String,
    ): ApiResult<Concert> = safeApiCall(errorMapper) {
        api.updatePinnedInfo(
            concertId,
            ConcertPinnedInfoRequestDto(pinnedText = pinnedText, contacts = contacts),
        ).toDomain()
    }

    override suspend fun getStaff(concertId: String): ApiResult<List<StaffMember>> =
        safeApiCall(errorMapper) {
            api.getStaff(concertId).map { it.toStaffMember() }
        }

    override suspend fun assignStaff(
        concertId: String,
        userId: String,
        role: String,
    ): ApiResult<StaffMember> = safeApiCall(errorMapper) {
        api.assignStaff(concertId, AssignEmploymentRequestDto(userId, role)).toStaffMember()
    }

    override suspend fun updateStaffRole(
        concertId: String,
        employmentId: String,
        role: String,
    ): ApiResult<StaffMember> = safeApiCall(errorMapper) {
        api.updateStaffRole(
            concertId,
            employmentId,
            UpdateEmploymentRoleRequestDto(role),
        ).toStaffMember()
    }

    override suspend fun removeStaff(concertId: String, employmentId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.removeStaff(concertId, employmentId)
            Unit
        }

    override suspend fun searchUsers(query: String): ApiResult<List<DirectoryUser>> =
        safeApiCall(errorMapper) {
            api.getUsers(query = query.trim(), page = 0, size = 50)
                .items.map { it.toDirectoryUser() }
        }

    override suspend fun getAccessList(concertId: String): ApiResult<List<AccessEntry>> =
        safeApiCall(errorMapper) {
            api.getManagerAccessList(concertId).map { it.toDomain() }
        }

    override suspend fun createAccessEntry(
        concertId: String,
        fullName: String,
        phone: String?,
        note: String?,
    ): ApiResult<AccessEntry> = safeApiCall(errorMapper) {
        api.createAccessListEntry(concertId, accessRequest(fullName, phone, note)).toDomain()
    }

    override suspend fun updateAccessEntry(
        concertId: String,
        entryId: String,
        fullName: String,
        phone: String?,
        note: String?,
    ): ApiResult<AccessEntry> = safeApiCall(errorMapper) {
        api.updateAccessListEntry(concertId, entryId, accessRequest(fullName, phone, note))
            .toDomain()
    }

    override suspend fun deleteAccessEntry(concertId: String, entryId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteAccessListEntry(concertId, entryId)
            Unit
        }

    override suspend fun getTiming(concertId: String): ApiResult<List<TimingEntry>> =
        safeApiCall(errorMapper) {
            api.getManagerTiming(concertId).map { it.toDomain() }
        }

    override suspend fun createTiming(
        concertId: String,
        title: String,
        description: String?,
        type: String,
        startsAt: String,
        endsAt: String?,
        sortOrder: Int,
    ): ApiResult<TimingEntry> = safeApiCall(errorMapper) {
        api.createTimingEntry(
            concertId,
            timingRequest(title, description, type, startsAt, endsAt, sortOrder),
        ).toDomain()
    }

    override suspend fun updateTiming(
        concertId: String,
        timingId: String,
        title: String,
        description: String?,
        type: String,
        startsAt: String,
        endsAt: String?,
        sortOrder: Int,
    ): ApiResult<TimingEntry> = safeApiCall(errorMapper) {
        api.updateTimingEntry(
            concertId,
            timingId,
            timingRequest(title, description, type, startsAt, endsAt, sortOrder),
        ).toDomain()
    }

    override suspend fun deleteTiming(concertId: String, timingId: String): ApiResult<Unit> =
        safeApiCall(errorMapper) {
            api.deleteTimingEntry(concertId, timingId)
            Unit
        }

    override suspend fun importTickets(
        concertId: String,
        tickets: List<TicketRow>,
    ): ApiResult<TicketImportResult> = safeApiCall(errorMapper) {
        api.importTickets(
            concertId,
            TicketImportRequestDto(tickets.map { TicketImportItemDto(it.number, it.qrCode) }),
        ).toDomain()
    }

    override suspend fun getStats(concertId: String): ApiResult<ConcertStats> =
        safeApiCall(errorMapper) {
            api.getManagerStats(concertId).toDomain()
        }

    override suspend fun createTestTicket(concertId: String): ApiResult<TestTicket> =
        safeApiCall(errorMapper) {
            api.createTestTicket(concertId).toDomain()
        }

    private fun concertRequest(
        title: String,
        description: String?,
        city: String,
        venue: String,
        startsAt: String,
    ) = ConcertRequestDto(
        title = title.trim(),
        description = description?.trim()?.ifEmpty { null },
        city = city.trim(),
        venue = venue.trim(),
        startsAt = startsAt.trim(),
    )

    private fun accessRequest(
        fullName: String,
        phone: String?,
        note: String?,
    ) = AccessListEntryRequestDto(
        fullName = fullName.trim(),
        phone = phone?.trim()?.ifEmpty { null },
        note = note?.trim()?.ifEmpty { null },
    )

    private fun timingRequest(
        title: String,
        description: String?,
        type: String,
        startsAt: String,
        endsAt: String?,
        sortOrder: Int,
    ) = TimingRequestDto(
        title = title.trim(),
        description = description?.trim()?.ifEmpty { null },
        type = type.trim().ifEmpty { "OTHER" },
        startsAt = startsAt.trim(),
        endsAt = endsAt?.trim()?.ifEmpty { null },
        sortOrder = sortOrder,
    )
}
