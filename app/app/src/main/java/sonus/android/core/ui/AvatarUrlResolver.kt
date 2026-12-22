package sonus.android.core.ui

import sonus.android.BuildConfig
import java.net.URI

class AvatarUrlResolver(
    private val baseUrl: String = BuildConfig.BASE_URL,
) {
    fun resolve(avatarUrl: String?): String? {
        val value = avatarUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        ) {
            return value
        }
        return try {
            val base = URI.create(baseUrl)
            if (value.startsWith("/")) {
                URI.create("${base.scheme}://${base.authority}").resolve(value).toString()
            } else {
                base.resolve(value).toString()
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
