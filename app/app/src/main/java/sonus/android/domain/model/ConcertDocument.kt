package sonus.android.domain.model

data class ConcertDocument(
    val id: String,
    val concertId: String,
    val kind: String,
    val title: String,
    val description: String? = null,
    val content: String? = null,
    val fileName: String? = null,
    val contentType: String? = null,
    val sizeBytes: Long? = null,
    val url: String? = null,
    val sortOrder: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
) {
    val isFile: Boolean get() = kind.equals("FILE", ignoreCase = true)
}

data class DocumentUpload(
    val uri: String,
    val fileName: String,
    val contentType: String? = null,
    val sizeBytes: Long = 0L,
)

data class DownloadedDocument(
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is DownloadedDocument &&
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
