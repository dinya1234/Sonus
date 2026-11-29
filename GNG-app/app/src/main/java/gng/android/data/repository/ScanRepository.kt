package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.AccessEntry
import gng.android.domain.model.ConcertStats
import gng.android.domain.model.TicketScanResult
import gng.android.domain.model.TimingEntry

interface ScanRepository {
    suspend fun verifyTicket(concertId: String, code: String): ApiResult<TicketScanResult>

    suspend fun getAccessList(concertId: String): ApiResult<List<AccessEntry>>

    suspend fun checkAccessListEntry(concertId: String, entryId: String): ApiResult<AccessEntry>

    suspend fun getTiming(concertId: String): ApiResult<List<TimingEntry>>

    suspend fun getStats(concertId: String): ApiResult<ConcertStats>
}
