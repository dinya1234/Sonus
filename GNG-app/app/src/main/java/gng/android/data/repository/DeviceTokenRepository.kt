package gng.android.data.repository

import gng.android.BuildConfig
import gng.android.core.error.ErrorMapper
import gng.android.core.network.ApiResult
import gng.android.core.network.safeApiCall
import gng.android.core.push.DeviceIdProvider
import gng.android.core.push.PushTokenSource
import gng.android.core.push.PushTokenStore
import gng.android.data.remote.GngApi
import gng.android.data.remote.dto.DeviceTokenRequestDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceTokenRepository @Inject constructor(
    private val api: GngApi,
    private val tokenSource: PushTokenSource,
    private val pushStore: PushTokenStore,
    private val deviceIdProvider: DeviceIdProvider,
    private val errorMapper: ErrorMapper,
) {

    suspend fun registerCurrentToken(): ApiResult<Unit>? {
        val token = tokenSource.currentToken()?.takeIf { it.isNotBlank() } ?: return null

        return when (val result = safeApiCall(errorMapper) {
            api.registerDeviceToken(
                DeviceTokenRequestDto(
                    token = token,
                    platform = PLATFORM_ANDROID,
                    deviceId = deviceIdProvider.get().takeIf { it.isNotBlank() },
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }) {
            is ApiResult.Success -> {
                pushStore.saveFcmToken(token)
                pushStore.saveDeviceTokenId(result.data.id)
                ApiResult.Success(Unit)
            }

            is ApiResult.Error -> result
        }
    }

    suspend fun unregisterCurrentToken() {
        val id = pushStore.deviceTokenId ?: return
        runCatching { api.deleteDeviceToken(id) }
        pushStore.clearDeviceToken()
    }

    private companion object {
        const val PLATFORM_ANDROID = "ANDROID"
    }
}
