package gng.android.data.repository

import gng.android.core.network.ApiResult
import gng.android.domain.model.EmploymentDashboard
import gng.android.domain.model.EmploymentGuide

interface DashboardRepository {
    suspend fun getDashboard(employmentId: String): ApiResult<EmploymentDashboard>

    suspend fun getGuide(employmentId: String): ApiResult<EmploymentGuide>
}
