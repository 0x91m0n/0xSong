package xyz.x91m0n.oxsong.data.p2p

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

/**
 * Scoped-Storage-compliant writer saving received P2P/SyncPlay audio files directly into
 * Music/0xSong via MediaStore IS_PENDING=1 -> 0 with zero extra storage permissions on API 29-35.
 */
object LocalMediaStoreWriter {

    suspend fun saveAudioStream(
        context: Context,
        fileName: String,
        mimeType: String,
        subfolder: String = "0xSong",
        totalBytes: Long,
        inputStream: InputStream,
        onProgress: (bytesWritten: Long) -> Unit = {}
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val safeName = sanitizeFileName(fileName)
        val safeMime = mimeType.ifBlank { inferMimeType(safeName) }
        val safeSub = sanitizeFileName(subfolder).ifBlank { "0xSong" }
        val relativePath = "${Environment.DIRECTORY_MUSIC}/$safeSub"

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Audio.Media.MIME_TYPE, safeMime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            if (totalBytes > 0L) {
                put(MediaStore.Audio.Media.SIZE, totalBytes)
            }
        }

        val uri = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return@withContext null

        try {
            val out = resolver.openOutputStream(uri, "w") ?: throw IllegalStateException("Cannot open output stream")
            out.use { output ->
                val buf = ByteArray(64 * 1024)
                var written = 0L
                var lastEmit = 0L
                while (true) {
                    val read = inputStream.read(buf)
                    if (read <= 0) break
                    output.write(buf, 0, read)
                    written += read
                    if (written - lastEmit >= 128 * 1024 || (totalBytes > 0L && written >= totalBytes)) {
                        lastEmit = written
                        onProgress(written)
                    }
                }
                output.flush()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            uri
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    fun sanitizeFileName(name: String): String {
        val cleaned = name.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.', ' ')
        return cleaned.ifBlank { "track_${System.currentTimeMillis()}.flac" }
    }

    private fun inferMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "flac" -> "audio/flac"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "opus" -> "audio/opus"
            "m4a", "aac" -> "audio/mp4"
            else -> "audio/mpeg"
        }
    }
}
