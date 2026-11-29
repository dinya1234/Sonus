package gng.android.core.auth

import gng.android.domain.model.AuthTokens

interface TokenStore {
    val accessToken: String?
    val refreshToken: String?

    fun save(tokens: AuthTokens)

    fun clear()
}
