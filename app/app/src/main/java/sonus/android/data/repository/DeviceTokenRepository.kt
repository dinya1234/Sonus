package sonus.android.data.repository

import sonus.android.BuildConfig
import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.network.safeApiCall
import sonus.android.core.push.DeviceIdProvider
import sonus.android.core.push.PushTokenSource
import sonus.android.core.push.PushTokenStore
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.DeviceTokenRequestDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceTokenRepository @Inject constructor(
    private val api: SonusApi,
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
