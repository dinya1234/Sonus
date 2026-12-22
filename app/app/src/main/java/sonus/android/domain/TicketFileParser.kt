package sonus.android.domain

import sonus.android.data.remote.dto.TicketImportItemDto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object TicketFileParser {

    private val json = Json { encodeDefaults = false }

    sealed interface Result {
        data class JsonText(val rawJson: String) : Result
        object Empty : Result
    }

    fun parse(fileName: String?, content: String): Result {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return Result.Empty
        if (trimmed.startsWith("[")) return Result.JsonText(trimmed)
        if (fileName?.endsWith(".json", ignoreCase = true) == true) {
            return Result.JsonText(trimmed)
        }

        val items = ArrayList<TicketImportItemDto>()
        var firstLine = true
        trimmed.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            if (firstLine) {
                firstLine = false
                val lower = line.lowercase()
                val looksLikeHeader =
                    (lower.contains("number") || lower.contains("номер")) &&
                        (lower.contains("qr") || lower.contains("code") ||
                            lower.contains("код"))
                if (looksLikeHeader) return@forEach
            }
            val parts = line.split(',', ';', '\t')
                .map { it.trim().trim('"').trim('\'') }
                .filter { it.isNotEmpty() }
            if (parts.isEmpty()) return@forEach
            val number = parts[0]
            val qrCode = parts.getOrNull(1) ?: number
            items.add(TicketImportItemDto(number = number, qrCode = qrCode))
        }
        if (items.isEmpty()) return Result.Empty
        return Result.JsonText(json.encodeToString(items))
    }
}
