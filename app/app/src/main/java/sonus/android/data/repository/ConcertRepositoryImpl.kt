package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.toConcertPage
import sonus.android.data.remote.toDomain
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertPage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConcertRepositoryImpl @Inject constructor(
    private val api: SonusApi,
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
