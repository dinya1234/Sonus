package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.toConcertPage
import gng.android.data.remote.toDomain
import gng.android.domain.model.Concert
import gng.android.domain.model.ConcertPage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConcertRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
) : ConcertRepository {

    override suspend fun getConcerts(page: Int, size: Int): ApiResult<ConcertPage> =
        safeApiCall(errorMapper) {
            api.getConcerts(page = page, size = size).toConcertPage()
        }

    override suspend fun getConcert(concertId: String): ApiResult<Concert> =
        safeApiCall(errorMapper) {
            api.getConcert(concertId).toDomain()
        }
}
