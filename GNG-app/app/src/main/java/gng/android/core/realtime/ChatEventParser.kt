package gng.android.core.realtime

import gng.android.data.remote.dto.ChatEventDto
import gng.android.data.remote.toDomain
import gng.android.domain.model.ChatEvent
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatEventParser @Inject constructor(private val json: Json) {

    fun parse(body: String): ChatEvent? = runCatching {
        json.decodeFromString<ChatEventDto>(body).toDomain()
    }.getOrNull()
}
