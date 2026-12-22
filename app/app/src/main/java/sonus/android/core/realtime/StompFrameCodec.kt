package sonus.android.core.realtime

object StompFrameCodec {

    data class Frame(
        val command: String,
        val headers: Map<String, String>,
        val body: String,
    )

    fun connect(jwt: String): String = frame(
        "CONNECT",
        mapOf(
            "accept-version" to "1.2",
            "heart-beat" to "10000,10000",
            "Authorization" to "Bearer $jwt",
                        "login" to jwt,
            "passcode" to jwt,
        ),
    )

    fun subscribe(id: String, destination: String): String = frame(
        "SUBSCRIBE",
        mapOf("id" to id, "destination" to destination),
    )

    fun parse(raw: String): Frame? {
        val withoutTerminator = raw.removeSuffix("\u0000")
        if (withoutTerminator.isBlank()) return null
        val separator = withoutTerminator.indexOf("\n\n")
        if (separator < 0) return null
        val head = withoutTerminator.substring(0, separator)
        val lines = head.split('\n')
        val command = lines.firstOrNull()?.trim()?.uppercase() ?: return null
        if (command !in COMMANDS) return null
        val headers = linkedMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) {
                headers[unescape(line.substring(0, colon))] = unescape(line.substring(colon + 1))
            }
        }
        return Frame(command, headers, withoutTerminator.substring(separator + 2))
    }

    private fun frame(command: String, headers: Map<String, String>): String = buildString {
        append(command).append('\n')
        headers.forEach { (key, value) ->
            append(escape(key)).append(':').append(escape(value)).append('\n')
        }
        append('\n')
        append('\u0000')
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\r", "\\r")
        .replace("\n", "\\n")
        .replace(":", "\\c")

    private fun unescape(value: String): String {
        val result = StringBuilder(value.length)
        var index = 0
        while (index < value.length) {
            if (value[index] == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    '\\' -> result.append('\\')
                    'r' -> result.append('\r')
                    'n' -> result.append('\n')
                    'c' -> result.append(':')
                    else -> result.append(value[index + 1])
                }
                index += 2
            } else {
                result.append(value[index])
                index++
            }
        }
        return result.toString()
    }

    private val COMMANDS = setOf(
        "CONNECT", "CONNECTED", "SUBSCRIBE", "UNSUBSCRIBE", "MESSAGE",
        "ACK", "NACK", "BEGIN", "COMMIT", "ABORT", "DISCONNECT", "RECEIPT", "ERROR",
    )
}
