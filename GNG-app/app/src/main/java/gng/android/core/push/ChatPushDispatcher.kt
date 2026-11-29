package gng.android.core.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import gng.android.R
import gng.android.core.realtime.ChatEventBus
import gng.android.domain.model.ChatEvent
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
        senderName: String? = null,
    ) {
        if (chatId.isBlank() || messageId.isBlank()) return
        val emitted = eventBus.publish(
            ChatEvent.MessageNotification(chatId, messageId),
        )
        if (!emitted) return
        showNotification(chatId, messageId, senderName)
    }

    private fun showNotification(chatId: String, messageId: String, senderName: String?) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.push_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.push_channel_description)
            },
        )

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("gng://chat/$chatId"))
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            context,
            messageId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_chat)
            .setContentTitle(context.getString(R.string.push_new_message_title))
            .setContentText(
                senderName?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.push_new_message_text)
            )
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(messageId.hashCode(), notification)
    }

    private companion object {
        const val CHANNEL_ID = "chat_messages"
    }
}
