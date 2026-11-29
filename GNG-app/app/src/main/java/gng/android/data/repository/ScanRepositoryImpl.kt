package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.ScanTicketRequestDto
import gng.android.data.remote.toDomain
import gng.android.domain.model.AccessEntry
import gng.android.domain.model.ConcertStats
import gng.android.domain.model.TicketScanResult
import gng.android.domain.model.TimingEntry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
) : ScanRepository {

    override suspend fun verifyTicket(concertId: String, code: String): ApiResult<TicketScanResult> =
        safeApiCall(errorMapper) {
            api.verifyTicket(concertId, ScanTicketRequestDto(code = code)).toDomain()
        }

    override suspend fun getAccessList(concertId: String): ApiResult<List<AccessEntry>> =
        safeApiCall(errorMapper) { api.getScanAccessList(concertId).map { it.toDomain() } }

    override suspend fun checkAccessListEntry(
        concertId: String,
        entryId: String,
    ): ApiResult<AccessEntry> = safeApiCall(errorMapper) {
        api.checkAccessListEntry(concertId, entryId).toDomain()
    }

    override suspend fun getTiming(concertId: String): ApiResult<List<TimingEntry>> =
        safeApiCall(errorMapper) { api.getScanTiming(concertId).map { it.toDomain() } }

    override suspend fun getStats(concertId: String): ApiResult<ConcertStats> =
        safeApiCall(errorMapper) { api.getScanStats(concertId).toDomain() }
}
