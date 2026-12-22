package sonus.android.data.repository

import sonus.android.core.network.ApiResult
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.domain.model.EmploymentGuide

interface DashboardRepository {
    suspend fun getDashboard(employmentId: String): ApiResult<EmploymentDashboard>

    suspend fun getGuide(employmentId: String): ApiResult<EmploymentGuide>
}
