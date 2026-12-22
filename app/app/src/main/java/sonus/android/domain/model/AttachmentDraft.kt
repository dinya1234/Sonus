package sonus.android.domain.model

data class AttachmentDraft(
    val uri: String,
    val fileName: String,
    val contentType: String? = null,
    val sizeBytes: Long = 0L,
)

data class DownloadedAttachment(
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is DownloadedAttachment &&
            fileName == other.fileName &&
            contentType == other.contentType &&
            bytes.contentEquals(other.bytes)

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + contentType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

data class CreateChatDraft(
    val type: String,
    val title: String? = null,
    val description: String? = null,
    val concertId: String? = null,
    val peerUserId: String? = null,
    val participantIds: List<String>? = null,
)
