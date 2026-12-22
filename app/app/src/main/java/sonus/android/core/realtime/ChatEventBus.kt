package sonus.android.core.realtime

import sonus.android.domain.model.ChatEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.ArrayDeque
import java.util.LinkedHashSet
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatEventBus @Inject constructor() {

    private val _events = MutableSharedFlow<ChatEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<ChatEvent> = _events.asSharedFlow()

    private val seenKeys = LinkedHashSet<String>()
    private val seenOrder = ArrayDeque<String>()

    fun publish(event: ChatEvent): Boolean {
        val dedupeKey = when (event) {
            is ChatEvent.MessageCreated -> "created:${event.message.id}"
            is ChatEvent.MessageNotification -> "created:${event.messageId}"
            else -> null
        }
        if (dedupeKey != null && !markSeen(dedupeKey)) return false
        return _events.tryEmit(event)
    }

    private fun markSeen(key: String): Boolean {
        if (!seenKeys.add(key)) return false
        seenOrder.addLast(key)
        while (seenOrder.size > MAX_SEEN_EVENTS) {
            seenKeys.remove(seenOrder.removeFirst())
        }
        return true
    }

    private companion object {
        const val MAX_SEEN_EVENTS = 300
    }
}
