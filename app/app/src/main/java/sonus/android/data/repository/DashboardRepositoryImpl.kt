package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.toDomain
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.domain.model.EmploymentGuide
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val api: SonusApi,
    private val errorMapper: ErrorMapper,
) : DashboardRepository {

    override suspend fun getDashboard(employmentId: String): ApiResult<EmploymentDashboard> =
        safeApiCall(errorMapper) { api.getEmploymentDashboard(employmentId).toDomain() }

    override suspend fun getGuide(employmentId: String): ApiResult<EmploymentGuide> =
        safeApiCall(errorMapper) { api.getEmploymentGuide(employmentId).toDomain() }
}
