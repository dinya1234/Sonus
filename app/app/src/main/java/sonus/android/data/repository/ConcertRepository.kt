package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage

interface ConcertRepository {
    suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage>

    suspend fun getConcert(concertId: String): ApiResult<Concert>
}
