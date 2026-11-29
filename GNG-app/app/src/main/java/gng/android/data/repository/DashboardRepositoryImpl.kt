package gng.android.data.repository

import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.data.remote.GngApi
import gng.android.data.remote.toDomain
import gng.android.domain.model.EmploymentDashboard
import gng.android.domain.model.EmploymentGuide
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val api: GngApi,
    private val errorMapper: ErrorMapper,
) : DashboardRepository {

    override suspend fun getDashboard(employmentId: String): ApiResult<EmploymentDashboard> =
        safeApiCall(errorMapper) { api.getEmploymentDashboard(employmentId).toDomain() }

    override suspend fun getGuide(employmentId: String): ApiResult<EmploymentGuide> =
        safeApiCall(errorMapper) { api.getEmploymentGuide(employmentId).toDomain() }
}
