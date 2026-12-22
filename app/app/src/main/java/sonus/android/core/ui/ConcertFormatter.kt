package sonus.android.core.ui

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object ConcertFormatter {

    private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale("ru"))

    fun isValidIso(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        return try {
            OffsetDateTime.parse(value.trim())
            true
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(value.trim())
                true
            } catch (_: DateTimeParseException) {
                false
            }
        }
    }

    fun formatDateTime(iso: String?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        if (iso.isNullOrBlank()) return ""
        val dateTime = try {
            OffsetDateTime.parse(iso).atZoneSameInstant(zoneId)
        } catch (_: DateTimeParseException) {
            try {
                Instant.parse(iso).atZone(zoneId)
            } catch (_: DateTimeParseException) {
                return iso
            }
        }
        return DATE_TIME_FORMAT.format(dateTime)
    }
}
