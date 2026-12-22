package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.TicketScanResult
import sonus.android.domain.model.TimingEntry

interface ScanRepository {
    suspend fun verifyTicket(concertId: String, code: String): ApiResult<TicketScanResult>

    suspend fun getAccessList(concertId: String): ApiResult<List<AccessEntry>>

    suspend fun checkAccessListEntry(concertId: String, entryId: String): ApiResult<AccessEntry>

    suspend fun getTiming(concertId: String): ApiResult<List<TimingEntry>>

    suspend fun getStats(concertId: String): ApiResult<ConcertStats>
}
