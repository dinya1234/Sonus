package gng.android.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object MerchFileParser {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    data class Row(
        val name: String = "",
        val description: String? = null,
        val price: Double? = null,
        @SerialName("availableQuantity") val availableQuantity: Int? = null,
        @SerialName("quantity") val quantity: Int? = null,
        @SerialName("imageUrl") val imageUrl: String? = null,
    )

    data class Item(
        val name: String,
        val description: String?,
        val price: Double,
        val availableQuantity: Int,
        val imageUrl: String?,
    )

    sealed interface Result {
        data class Valid(val items: List<Item>) : Result
        data object Empty : Result
        data object Invalid : Result
    }

    fun parse(fileName: String?, content: String): Result {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return Result.Empty

        val rows: List<Row> = if (trimmed.startsWith("[")) {
            runCatching { json.decodeFromString<List<Row>>(trimmed) }.getOrElse { return Result.Invalid }
        } else if (fileName?.endsWith(".json", ignoreCase = true) == true) {
            runCatching { json.decodeFromString<List<Row>>(trimmed) }.getOrElse { return Result.Invalid }
        } else {
            parseDelimited(trimmed)
        }

        if (rows.isEmpty()) return Result.Empty
        val items = rows.mapNotNull { row ->
            val name = row.name.trim()
            val price = row.price
            val qty = row.availableQuantity ?: row.quantity
            if (name.isBlank() && price == null && qty == null && row.description.isNullOrBlank()) {
                return@mapNotNull null
            }
            if (name.isBlank() || price == null || qty == null) return Result.Invalid
            if (price < 0.0 || qty < 0) return Result.Invalid
            Item(
                name = name,
                description = row.description?.trim()?.takeIf { it.isNotBlank() },
                price = price,
                availableQuantity = qty,
                imageUrl = row.imageUrl?.trim()?.takeIf { it.isNotBlank() },
            )
        }
        if (items.isEmpty()) return Result.Empty
        return Result.Valid(items)
    }

    private fun parseDelimited(text: String): List<Row> {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines)
        val first = splitLine(lines.first(), delimiter)
        val hasHeader = first.any { it.equals("name", true) || it.equals("название", true) || it.equals("title", true) }
        val startIndex = if (hasHeader) 1 else 0
        val header = if (hasHeader) first.map { it.lowercase().trim() } else emptyList()

        return lines.drop(startIndex).mapNotNull { line ->
            val parts = splitLine(line, delimiter)
            if (parts.all { it.isBlank() }) return@mapNotNull null
            if (hasHeader) {
                rowFromHeader(header, parts)
            } else {
                // name; description; price; availableQuantity; imageUrl
                // or name; price; availableQuantity; description
                when {
                    parts.size >= 4 && parts[1].toDoubleOrNull() != null -> Row(
                        name = parts[0],
                        price = parts[1].toDoubleOrNull(),
                        availableQuantity = parts[2].toIntOrNull(),
                        description = parts.getOrNull(3),
                        imageUrl = parts.getOrNull(4),
                    )
                    else -> Row(
                        name = parts.getOrNull(0).orEmpty(),
                        description = parts.getOrNull(1),
                        price = parts.getOrNull(2)?.toDoubleOrNull(),
                        availableQuantity = parts.getOrNull(3)?.toIntOrNull(),
                        imageUrl = parts.getOrNull(4),
                    )
                }
            }
        }
    }

    private fun rowFromHeader(header: List<String>, parts: List<String>): Row {
        fun value(vararg keys: String): String? {
            val idx = header.indexOfFirst { h -> keys.any { h == it } }
            return parts.getOrNull(idx)?.takeIf { it.isNotBlank() }
        }
        return Row(
            name = value("name", "название", "title").orEmpty(),
            description = value("description", "описание"),
            price = value("price", "цена")?.replace(',', '.')?.toDoubleOrNull(),
            availableQuantity = value("availablequantity", "available_quantity", "quantity", "qty", "количество", "остаток")?.toIntOrNull(),
            imageUrl = value("imageurl", "image_url", "image", "фото"),
        )
    }

    private fun detectDelimiter(lines: List<String>): Char {
        val sample = lines.take(3).joinToString("\n")
        val candidates = listOf(';', '\t', ',')
        return candidates.maxByOrNull { c -> sample.count { it == c } } ?: ','
    }

    private fun splitLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim().trim('"').trim('\''))
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim().trim('"').trim('\''))
        return result
    }
}
