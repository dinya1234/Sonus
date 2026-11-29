package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.Concert
import gng.android.domain.model.ConcertPage

interface ConcertRepository {
    suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage>

    suspend fun getConcert(concertId: String): ApiResult<Concert>
}
