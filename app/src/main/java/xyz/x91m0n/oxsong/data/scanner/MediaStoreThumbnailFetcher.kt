package xyz.x91m0n.oxsong.data.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
import androidx.core.graphics.drawable.toDrawable
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import xyz.x91m0n.oxsong.data.db.TrackEntity
import java.io.File
import java.io.FileOutputStream

/**
 * Cache key for hardware-accelerated MediaStore thumbnail loading.
 * Avoids re-parsing giant 30-50 MB FLAC files to extract album art during scrolling!
 */
data class TrackThumbKey(
    val contentUri: String,
    val albumArtUri: String,
    val sizePx: Int
)

class MediaStoreThumbnailFetcher(
    private val context: Context,
    private val key: TrackThumbKey
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val size = key.sizePx.coerceIn(64, 1024)
        val file = compiledFileFor(context, key.contentUri, size)

        // 1. Instant path: read pre-compiled JPEG from disk cache
        if (file.exists() && file.length() > 0L) {
            val cached = runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)
            }.getOrNull()
            if (cached != null) {
                return DrawableResult(
                    drawable = cached.toDrawable(context.resources),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }
        }

        // 2. Decode from MediaStore thumbnail / albumArtUri and persist to disk atomically
        val bitmap = decodeFreshBitmap(context, key.contentUri, key.albumArtUri, size)
        if (bitmap != null) {
            runCatching { writeBitmapAtomically(bitmap, file) }
            return DrawableResult(
                drawable = bitmap.toDrawable(context.resources),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }
        return null
    }

    class Factory(private val context: Context) : Fetcher.Factory<TrackThumbKey> {
        override fun create(data: TrackThumbKey, options: Options, imageLoader: ImageLoader): Fetcher {
            return MediaStoreThumbnailFetcher(context, data)
        }
    }

    companion object {
        private const val COMPILED_DIR = "compiled_art"
        private const val JPEG_QUALITY = 86

        fun compiledArtDir(context: Context): File {
            val dir = File(context.cacheDir, COMPILED_DIR)
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        private fun idPartOf(contentUri: String): String {
            val tail = contentUri.substringAfterLast('/')
            return if (tail.isNotBlank() && tail.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                tail
            } else {
                contentUri.hashCode().toUInt().toString(16)
            }
        }

        fun compiledFileName(contentUri: String, sizePx: Int): String {
            return "a_${idPartOf(contentUri)}_${sizePx.coerceIn(64, 1024)}.jpg"
        }

        fun compiledFileFor(context: Context, contentUri: String, sizePx: Int): File {
            return File(compiledArtDir(context), compiledFileName(contentUri, sizePx))
        }

        fun isCompiled(context: Context, contentUri: String, sizePx: Int): Boolean {
            val f = compiledFileFor(context, contentUri, sizePx)
            return f.exists() && f.length() > 0L
        }

        fun compileToDisk(
            context: Context,
            contentUri: String,
            albumArtUri: String,
            sizePx: Int
        ): Boolean {
            val size = sizePx.coerceIn(64, 1024)
            val target = compiledFileFor(context, contentUri, size)
            if (target.exists() && target.length() > 0L) return true
            val bmp = decodeFreshBitmap(context, contentUri, albumArtUri, size) ?: return false
            return try {
                writeBitmapAtomically(bmp, target)
            } finally {
                bmp.recycle()
            }
        }

        fun countCompiledTracks(context: Context, tracks: List<TrackEntity>): Int {
            val existing = compiledArtDir(context).list()?.toHashSet() ?: return 0
            var count = 0
            for (t in tracks) {
                if (compiledFileName(t.contentUri, 160) in existing &&
                    compiledFileName(t.contentUri, 720) in existing
                ) {
                    count++
                }
            }
            return count
        }

        fun compiledCacheBytes(context: Context): Long {
            val files = compiledArtDir(context).listFiles() ?: return 0L
            var sum = 0L
            for (f in files) {
                if (f.isFile) sum += f.length()
            }
            return sum
        }

        fun clearCompiledCache(context: Context) {
            val dir = compiledArtDir(context)
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }

        private fun decodeFreshBitmap(
            context: Context,
            contentUri: String,
            albumArtUri: String,
            size: Int
        ): Bitmap? {
            // 1. Fast OS-cached MediaStore thumbnail (Android 10+)
            val thumb: Bitmap? = runCatching {
                context.contentResolver.loadThumbnail(
                    Uri.parse(contentUri),
                    Size(size, size),
                    null
                )
            }.getOrNull()
            if (thumb != null) return thumb

            // 2. Fallback: downsampled albumArtUri decode
            return runCatching {
                val uri = Uri.parse(albumArtUri)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxDim / (sample * 2) >= size) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
        }

        private fun writeBitmapAtomically(bitmap: Bitmap, target: File): Boolean {
            return runCatching {
                val parent = target.parentFile ?: return false
                if (!parent.exists()) parent.mkdirs()
                val tmp = File(parent, "${target.name}.tmp")
                FileOutputStream(tmp).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                    out.flush()
                }
                if (tmp.exists() && tmp.length() > 0L) {
                    if (target.exists()) target.delete()
                    tmp.renameTo(target)
                } else {
                    tmp.delete()
                    false
                }
            }.getOrDefault(false)
        }
    }
}
