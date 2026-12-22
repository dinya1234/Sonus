package sonus.android.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import sonus.android.R

@Composable
fun concertStatusLabel(status: String): String = when (status) {
    "DRAFT" -> stringResource(R.string.status_draft)
    "PUBLISHED" -> stringResource(R.string.status_published)
    "CANCELLED" -> stringResource(R.string.status_cancelled)
    "COMPLETED" -> stringResource(R.string.status_completed)
    else -> status
}

@Composable
fun employmentRoleLabel(role: String): String = when (role) {
    "SCAN" -> stringResource(R.string.role_scan)
    "MERCH" -> stringResource(R.string.role_merch)
    "PHOTOGRAPHER" -> stringResource(R.string.role_photographer)
    "CONCERT_ADMIN" -> stringResource(R.string.role_concert_admin)
    "MANAGER" -> stringResource(R.string.role_manager)
    else -> role
}

@Composable
fun employmentStatusLabel(status: String): String = when (status) {
    "ACTIVE" -> stringResource(R.string.employment_active)
    "COMPLETED" -> stringResource(R.string.employment_completed)
    "CANCELLED" -> stringResource(R.string.employment_cancelled)
    else -> status
}

@Composable
fun riderStatusLabel(status: String): String = when (status) {
    "DRAFT" -> stringResource(R.string.rider_draft)
    "CONFIRMED" -> stringResource(R.string.rider_confirmed_status)
    "COMPLETED" -> stringResource(R.string.rider_completed_status)
    else -> status
}
