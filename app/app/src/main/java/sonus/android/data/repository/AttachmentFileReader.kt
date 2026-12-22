package sonus.android.data.repository

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

const val MAX_ATTACHMENT_BYTES = 20L * 1024 * 1024

interface AttachmentFileReader {
    fun read(uri: String): ByteArray = read(uri, MAX_ATTACHMENT_BYTES)

    fun read(uri: String, maxBytes: Long): ByteArray
}

@Singleton
class ContentResolverAttachmentFileReader @Inject constructor(
    @ApplicationContext private val context: Context,
) : AttachmentFileReader {

    override fun read(uri: String): ByteArray = read(uri, MAX_ATTACHMENT_BYTES)

    override fun read(uri: String, maxBytes: Long): ByteArray {
        val stream = context.contentResolver.openInputStream(Uri.parse(uri))
            ?: throw IOException("Не удалось прочитать файл")
        return stream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > maxBytes) {
                    throw IOException("Файл слишком большой")
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }
}
