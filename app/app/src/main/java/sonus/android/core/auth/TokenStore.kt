package sonus.android.core.auth

import sonus.android.domain.model.AuthTokens

interface TokenStore {
    val accessToken: String?
    val refreshToken: String?

    fun save(tokens: AuthTokens)

    fun clear()
}
