package gng.android.core.push

interface PushTokenSource {
    suspend fun currentToken(): String?
}
