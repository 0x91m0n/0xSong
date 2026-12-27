package xyz.x91m0n.oxsong.data.scanner

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.db.TrackWaveformEntity
import xyz.x91m0n.oxsong.data.db.WaveformDao
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

class WaveformExtractor(
    private val context: Context,
    private val waveformDao: WaveformDao
) {
    companion object {
        const val BAR_COUNT = 96

        /**
         * Fast deterministic placeholder bars shown immediately while real decoding runs.
         */
        fun placeholder(trackId: Long, count: Int = BAR_COUNT): FloatArray {
            val seed = (trackId xor (trackId ushr 17)).toInt()
            return FloatArray(count) { i ->
                val p = i.toFloat() / count.toFloat()
                val envelope = 0.35f + 0.5f * abs(sin(p * Math.PI * 3.0 + seed * 0.1)).toFloat()
                val detail = 0.15f * abs(sin(i * 0.91 + seed * 0.37)).toFloat()
                (envelope + detail).coerceIn(0.14f, 0.98f)
            }
        }

        fun bytesToFloats(bytes: ByteArray): FloatArray {
            return FloatArray(bytes.size) { i ->
                ((bytes[i].toInt() and 0xFF) / 255f).coerceIn(0.08f, 1f)
            }
        }
    }

    suspend fun getOrExtract(track: TrackEntity): FloatArray = withContext(Dispatchers.IO) {
        waveformDao.get(track.id)?.let { cached ->
            if (cached.amplitudes.size == BAR_COUNT) {
                return@withContext bytesToFloats(cached.amplitudes)
            }
        }

        val extracted = runCatching { decodeSampledBars(track) }.getOrNull()
        val result = if (extracted != null && extracted.any { it > 0.05f }) {
            extracted
        } else {
            placeholder(track.id)
        }

        val bytes = ByteArray(result.size) { i ->
            (result[i].coerceIn(0.05f, 1f) * 255f).toInt().toByte()
        }
        runCatching {
            waveformDao.upsert(
                TrackWaveformEntity(
                    trackId = track.id,
                    amplitudes = bytes,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        result
    }

    private fun decodeSampledBars(track: TrackEntity): FloatArray? {
        if (track.durationMs <= 1000L) return null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, Uri.parse(track.contentUri), null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) return null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(audioTrackIndex)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val durationUs = (track.durationMs * 1000L).coerceAtLeast(1_000_000L)
            val peaks = FloatArray(BAR_COUNT)
            val bufferInfo = MediaCodec.BufferInfo()
            val windowStepUs = durationUs / BAR_COUNT

            // Sample up to 96 points quickly using SEEK_TO_CLOSEST_SYNC so even 50MB FLAC finishes fast.
            for (bar in 0 until BAR_COUNT) {
                val targetUs = bar * windowStepUs
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var localPeak = 0f
                var framesRead = 0
                while (framesRead < 3) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: break
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size >= 2) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val step = max(1, shortBuf.remaining() / 256)
                            var idx = 0
                            while (idx < shortBuf.remaining()) {
                                val sample = abs(shortBuf.get(idx).toInt()) / 32768f
                                if (sample > localPeak) localPeak = sample
                                idx += step
                            }
                            framesRead++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        framesRead++
                    }
                }
                peaks[bar] = localPeak
            }

            val maxPeak = peaks.maxOrNull() ?: 0f
            if (maxPeak <= 0.01f) return null
            // Gentle visual compression so quiet intros remain legible
            return FloatArray(BAR_COUNT) { i ->
                val norm = (peaks[i] / maxPeak).coerceIn(0f, 1f)
                (0.14f + 0.86f * kotlin.math.sqrt(norm)).coerceIn(0.14f, 1f)
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
