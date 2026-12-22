package sonus.android.core.push

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StubPushTokenSource @Inject constructor() : PushTokenSource {
    override suspend fun currentToken(): String? = null
}
