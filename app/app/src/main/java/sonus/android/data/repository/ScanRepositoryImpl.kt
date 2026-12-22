package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.ScanTicketRequestDto
import sonus.android.data.remote.toDomain
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.TicketScanResult
import sonus.android.domain.model.TimingEntry
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScanRepositoryImpl @Inject constructor(
    private val api: SonusApi,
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
