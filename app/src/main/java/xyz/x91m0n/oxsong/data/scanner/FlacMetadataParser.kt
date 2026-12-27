package xyz.x91m0n.oxsong.data.scanner

import java.io.EOFException
import java.io.InputStream
import java.nio.charset.StandardCharsets

data class FlacStreamInfo(
    val sampleRateHz: Int,
    val channels: Int,
    val bitDepth: Int,
    val totalSamples: Long,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val embeddedLyrics: String? = null,
    val tags: Map<String, String> = emptyMap()
) {
    fun estimateBitrateBps(fileSizeBytes: Long): Int {
        if (sampleRateHz <= 0 || totalSamples <= 0 || fileSizeBytes <= 0) return 0
        val durationSec = totalSamples.toDouble() / sampleRateHz.toDouble()
        if (durationSec <= 0.1) return 0
        return ((fileSizeBytes * 8.0) / durationSec).toInt()
    }
}

/**
 * Lightweight pure-Kotlin FLAC container parser reading STREAMINFO (exact sample rate,
 * bit depth, channels, total samples) and VORBIS_COMMENT (ReplayGain, embedded lyrics, tags).
 */
object FlacMetadataParser {
    private const val BLOCK_STREAMINFO = 0
    private const val BLOCK_VORBIS_COMMENT = 4
    private const val MAX_BLOCK_BYTES = 2 * 1024 * 1024

    fun parse(input: InputStream): FlacStreamInfo? {
        return try {
            val magic = ByteArray(4)
            if (!readFully(input, magic)) return null
            if (magic[0] != 'f'.code.toByte() ||
                magic[1] != 'L'.code.toByte() ||
                magic[2] != 'a'.code.toByte() ||
                magic[3] != 'C'.code.toByte()
            ) {
                return null
            }

            var sampleRate = 0
            var channels = 0
            var bitDepth = 0
            var totalSamples = 0L
            var rgTrack: Float? = null
            var rgAlbum: Float? = null
            var lyrics: String? = null
            val tags = LinkedHashMap<String, String>()

            var isLast = false
            val header = ByteArray(4)
            var guard = 0
            while (!isLast && guard++ < 64) {
                if (!readFully(input, header)) break
                val first = header[0].toInt() and 0xFF
                isLast = (first and 0x80) != 0
                val blockType = first and 0x7F
                val blockLength =
                    ((header[1].toInt() and 0xFF) shl 16) or
                        ((header[2].toInt() and 0xFF) shl 8) or
                        (header[3].toInt() and 0xFF)

                if (blockLength < 0 || blockLength > MAX_BLOCK_BYTES) break

                when (blockType) {
                    BLOCK_STREAMINFO -> {
                        if (blockLength < 34) {
                            skipFully(input, blockLength.toLong())
                            continue
                        }
                        val info = ByteArray(blockLength)
                        if (!readFully(input, info)) break
                        // Bytes 10..17 contain sample rate (20 bits), channels-1 (3 bits),
                        // bits per sample-1 (5 bits), total samples (36 bits)
                        val b10 = info[10].toInt() and 0xFF
                        val b11 = info[11].toInt() and 0xFF
                        val b12 = info[12].toInt() and 0xFF
                        val b13 = info[13].toInt() and 0xFF
                        val b14 = info[14].toInt() and 0xFF
                        val b15 = info[15].toInt() and 0xFF
                        val b16 = info[16].toInt() and 0xFF
                        val b17 = info[17].toInt() and 0xFF

                        sampleRate = (b10 shl 12) or (b11 shl 4) or (b12 ushr 4)
                        channels = ((b12 ushr 1) and 0x07) + 1
                        bitDepth = (((b12 and 0x01) shl 4) or (b13 ushr 4)) + 1
                        totalSamples =
                            ((b13.toLong() and 0x0F) shl 32) or
                                (b14.toLong() shl 24) or
                                (b15.toLong() shl 16) or
                                (b16.toLong() shl 8) or
                                b17.toLong()
                    }

                    BLOCK_VORBIS_COMMENT -> {
                        val payload = ByteArray(blockLength)
                        if (!readFully(input, payload)) break
                        val parsedTags = parseVorbisComments(payload)
                        tags.putAll(parsedTags)
                        rgTrack = parsedTags["REPLAYGAIN_TRACK_GAIN"]?.let(::parseDbValue)
                        rgAlbum = parsedTags["REPLAYGAIN_ALBUM_GAIN"]?.let(::parseDbValue)
                        lyrics = parsedTags["LYRICS"] ?: parsedTags["UNSYNCEDLYRICS"]
                            ?: parsedTags["SYNCEDLYRICS"]
                    }

                    else -> {
                        skipFully(input, blockLength.toLong())
                    }
                }
            }

            if (sampleRate <= 0) return null
            FlacStreamInfo(
                sampleRateHz = sampleRate,
                channels = channels,
                bitDepth = bitDepth,
                totalSamples = totalSamples,
                replayGainTrackDb = rgTrack,
                replayGainAlbumDb = rgAlbum,
                embeddedLyrics = lyrics,
                tags = tags
            )
        } catch (_: Throwable) {
            null
        }
    }

    internal fun parseVorbisComments(data: ByteArray): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        if (data.size < 8) return result
        var pos = 0
        val vendorLen = readLeUInt32(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen > data.size) return result
        pos += vendorLen
        if (pos + 4 > data.size) return result
        val count = readLeUInt32(data, pos)
        pos += 4
        if (count < 0 || count > 2048) return result
        repeat(count) {
            if (pos + 4 > data.size) return result
            val len = readLeUInt32(data, pos)
            pos += 4
            if (len < 0 || pos + len > data.size) return result
            val entry = String(data, pos, len, StandardCharsets.UTF_8)
            pos += len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase()
                val value = entry.substring(eq + 1)
                if (!result.containsKey(key)) {
                    result[key] = value
                }
            }
        }
        return result
    }

    internal fun parseDbValue(raw: String): Float? {
        val cleaned = raw.trim()
            .replace("dB", "", ignoreCase = true)
            .replace(",", ".")
            .trim()
        return cleaned.toFloatOrNull()
    }

    private fun readLeUInt32(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read < 0) return false
            total += read
        }
        return true
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var remaining = bytes
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) {
                remaining -= skipped
            } else {
                if (input.read() < 0) throw EOFException()
                remaining -= 1
            }
        }
    }
}
