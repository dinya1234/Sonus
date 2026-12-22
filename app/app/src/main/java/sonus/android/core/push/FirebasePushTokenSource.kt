package sonus.android.core.push

import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebasePushTokenSource @Inject constructor() : PushTokenSource {
    override suspend fun currentToken(): String? = runCatching {
        FirebaseMessaging.getInstance().token.await()
    }.getOrNull()?.takeIf { it.isNotBlank() }
}
