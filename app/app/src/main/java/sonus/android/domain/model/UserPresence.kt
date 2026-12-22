package sonus.android.domain.model

data class UserPresence(
    val userId: String,
    val online: Boolean,
    val lastSeen: String? = null,
)
