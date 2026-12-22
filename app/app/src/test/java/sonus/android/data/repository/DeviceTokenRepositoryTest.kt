package sonus.android.data.repository

import sonus.android.core.error.ErrorMapper
import sonus.android.core.network.ApiResult
import sonus.android.core.push.PushTokenSource
import sonus.android.core.push.PushTokenStore
import sonus.android.data.remote.SonusApi
import sonus.android.data.remote.dto.DeviceTokenRequestDto
import sonus.android.data.remote.dto.DeviceTokenResponseDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceTokenRepositoryTest {

    private val api = mockk<SonusApi>(relaxed = true)
    private val errorMapper = ErrorMapper(Json { ignoreUnknownKeys = true })

    @Test
    fun `registers token with android platform and stores backend id`() = runTest {
        coEvery { api.registerDeviceToken(any()) } returns DeviceTokenResponseDto(
            id = "d1",
            platform = "ANDROID",
        )
        val store = InMemoryPushTokenStore()
        val repository = repository(
            source = FakePushTokenSource("fcm-token"),
            store = store,
        )

        val result = repository.registerCurrentToken()

        assertTrue(result is ApiResult.Success)
        val request = slot<DeviceTokenRequestDto>()
        coVerify(exactly = 1) { api.registerDeviceToken(capture(request)) }
        assertEquals("fcm-token", request.captured.token)
        assertEquals("ANDROID", request.captured.platform)
        assertEquals("dev-1", request.captured.deviceId)
        assertEquals("fcm-token", store.fcmToken)
        assertEquals("d1", store.deviceTokenId)
    }

    @Test
    fun `missing token skips network call`() = runTest {
        val repository = repository(source = FakePushTokenSource(null))

        val result = repository.registerCurrentToken()

        assertNull(result)
        coVerify(exactly = 0) { api.registerDeviceToken(any()) }
    }

    @Test
    fun `logout removes device token even if server call fails`() = runTest {
        coEvery { api.deleteDeviceToken("d1") } throws IllegalStateException("network")
        val store = InMemoryPushTokenStore()
        store.saveFcmToken("fcm-token")
        store.saveDeviceTokenId("d1")

        repository(store = store).unregisterCurrentToken()

        coVerify(exactly = 1) { api.deleteDeviceToken("d1") }
        assertNull(store.fcmToken)
        assertNull(store.deviceTokenId)
    }

    private fun repository(
        source: PushTokenSource = FakePushTokenSource(null),
        store: PushTokenStore = InMemoryPushTokenStore(),
    ) = DeviceTokenRepository(
        api = api,
        tokenSource = source,
        pushStore = store,
        deviceIdProvider = { "dev-1" },
        errorMapper = errorMapper,
    )

    private class FakePushTokenSource(private val token: String?) : PushTokenSource {
        override suspend fun currentToken(): String? = token
    }

    private class InMemoryPushTokenStore : PushTokenStore {
        override var fcmToken: String? = null
            private set

        override var deviceTokenId: String? = null
            private set

        override fun saveFcmToken(token: String) {
            fcmToken = token
        }

        override fun saveDeviceTokenId(id: String?) {
            deviceTokenId = id
        }

        override fun clearDeviceToken() {
            fcmToken = null
            deviceTokenId = null
        }
    }
}
