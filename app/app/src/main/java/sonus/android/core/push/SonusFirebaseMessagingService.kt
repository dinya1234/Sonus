package sonus.android.core.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import sonus.android.core.auth.TokenStore
import sonus.android.data.repository.DeviceTokenRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SonusFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var tokenStore: TokenStore

    @Inject
    lateinit var pushTokenStore: PushTokenStore

    @Inject
    lateinit var deviceTokenRepository: DeviceTokenRepository

    @Inject
    lateinit var dispatcher: ChatPushDispatcher

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onNewToken(token: String) {
        pushTokenStore.saveFcmToken(token)
        if (tokenStore.accessToken.isNullOrBlank()) return
        appScope.launch {
            deviceTokenRepository.registerCurrentToken()
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val chatId = data["chatId"].orEmpty()
        val messageId = data["messageId"].orEmpty()
        if (chatId.isBlank() || messageId.isBlank()) return
        dispatcher.onMessageCreated(
            chatId = chatId,
            messageId = messageId,
            title = data["title"] ?: message.notification?.title,
            body = data["body"] ?: message.notification?.body,
        )
    }
}
