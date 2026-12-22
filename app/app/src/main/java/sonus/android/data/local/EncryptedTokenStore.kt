package sonus.android.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import sonus.android.core.auth.TokenStore
import sonus.android.core.push.PushTokenStore
import sonus.android.domain.model.AuthTokens
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedTokenStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : TokenStore, PushTokenStore {

    private val prefs: SharedPreferences by lazy { createPrefs() }

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    @Volatile
    private var cachedFcmToken: String? = null

    @Volatile
    private var cachedDeviceTokenId: String? = null

    @Volatile
    private var loaded: Boolean = false

    override val accessToken: String?
        get() {
            ensureLoaded()
            return cachedAccessToken
        }

    override val refreshToken: String?
        get() {
            ensureLoaded()
            return cachedRefreshToken
        }

    override val fcmToken: String?
        get() {
            ensureLoaded()
            return cachedFcmToken
        }

    override val deviceTokenId: String?
        get() {
            ensureLoaded()
            return cachedDeviceTokenId
        }

    override fun save(tokens: AuthTokens) {
        ensureLoaded()
        cachedAccessToken = tokens.accessToken
        cachedRefreshToken = tokens.refreshToken
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .apply()
    }

    override fun saveFcmToken(token: String) {
        ensureLoaded()
        cachedFcmToken = token
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    override fun saveDeviceTokenId(id: String?) {
        ensureLoaded()
        cachedDeviceTokenId = id
        prefs.edit().putString(KEY_DEVICE_TOKEN_ID, id).apply()
    }

    override fun clearDeviceToken() {
        ensureLoaded()
        cachedFcmToken = null
        cachedDeviceTokenId = null
        prefs.edit()
            .remove(KEY_FCM_TOKEN)
            .remove(KEY_DEVICE_TOKEN_ID)
            .apply()
    }

    override fun clear() {
        ensureLoaded()
        cachedAccessToken = null
        cachedRefreshToken = null
        cachedFcmToken = null
        cachedDeviceTokenId = null
        prefs.edit().clear().apply()
    }

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            cachedAccessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
            cachedRefreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
            cachedFcmToken = prefs.getString(KEY_FCM_TOKEN, null)
            cachedDeviceTokenId = prefs.getString(KEY_DEVICE_TOKEN_ID, null)
            loaded = true
        }
    }

    private fun createPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private companion object {
        const val PREFS_FILE = "sonus_secure_tokens"
        const val KEY_ACCESS_TOKEN = "access_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_FCM_TOKEN = "fcm_token"
        const val KEY_DEVICE_TOKEN_ID = "device_token_id"
    }
}
