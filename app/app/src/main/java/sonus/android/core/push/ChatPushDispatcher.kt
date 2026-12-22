package sonus.android.core.push

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import sonus.android.R
import sonus.android.core.realtime.ChatEventBus
import sonus.android.domain.model.ChatEvent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatPushDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val eventBus: ChatEventBus,
) {

    fun onMessageCreated(
        chatId: String,
        messageId: String,
        title: String? = null,
        body: String? = null,
    ) {
        if (chatId.isBlank() || messageId.isBlank()) return
        val emitted = eventBus.publish(
            ChatEvent.MessageNotification(chatId, messageId),
        )
        if (!emitted) return
        showNotification(chatId, messageId, title, body)
    }

    private fun showNotification(
        chatId: String,
        messageId: String,
        title: String?,
        body: String?,
    ) {
        PushNotifications.ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("sonus://chat/$chatId"))
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context,
            messageId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, PushNotifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_chat)
            .setContentTitle(
                title?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.push_new_message_title)
            )
            .setContentText(
                body?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.push_new_message_text)
            )
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    body?.takeIf { it.isNotBlank() }
                        ?: context.getString(R.string.push_new_message_text)
                )
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(messageId.hashCode(), notification)
    }
}
