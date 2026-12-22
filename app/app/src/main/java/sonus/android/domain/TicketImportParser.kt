package sonus.android.domain

import sonus.android.data.remote.dto.TicketImportItemDto
import sonus.android.domain.model.TicketRow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

object TicketImportParser {

    const val MAX_TICKETS = 5000

    private val json = Json { ignoreUnknownKeys = true }

    sealed interface Result {
        data class Valid(val tickets: List<TicketRow>, val skipped: Int = 0) : Result
        object InvalidJson : Result
        object InvalidRows : Result
        object Empty : Result
        object TooMany : Result
    }

    fun parse(raw: String): Result {
        val items: List<TicketImportItemDto?> = try {
            json.decodeFromString(raw)
        } catch (_: SerializationException) {
            return Result.InvalidJson
        } catch (_: IllegalArgumentException) {
            return Result.InvalidJson
        }
        if (items.isEmpty()) return Result.Empty
        if (items.size > MAX_TICKETS) return Result.TooMany

        val tickets = mutableListOf<TicketRow>()
        val usedTokens = mutableSetOf<String>()
        var skipped = 0
        for (item in items) {
            if (item == null) {
                skipped++
                continue
            }
            val number = item.number.trim()
            val qrCode = item.qrCode.trim()
            if (number.isEmpty() || qrCode.isEmpty()) return Result.InvalidRows
            if (number in usedTokens || qrCode in usedTokens) {
                skipped++
                continue
            }
            usedTokens.add(number)
            usedTokens.add(qrCode)
            tickets.add(TicketRow(number, qrCode))
        }
        return Result.Valid(tickets, skipped)
    }
}
