package xyz.x91m0n.oxsong.playback.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

data class EqDspParams(
    val enabled: Boolean = false,
    val preampDb: Float = 0f,
    val replayGainDb: Float = 0f,
    val bandGainsDb: FloatArray = FloatArray(10)
) {
    fun isUnity(): Boolean {
        if (abs(replayGainDb) > 0.05f) return false
        if (!enabled) return true
        if (abs(preampDb) > 0.05f) return false
        return bandGainsDb.all { abs(it) <= 0.05f }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EqDspParams) return false
        return enabled == other.enabled &&
            preampDb == other.preampDb &&
            replayGainDb == other.replayGainDb &&
            bandGainsDb.contentEquals(other.bandGainsDb)
    }

    override fun hashCode(): Int {
        var r = enabled.hashCode()
        r = 31 * r + preampDb.hashCode()
        r = 31 * r + replayGainDb.hashCode()
        r = 31 * r + bandGainsDb.contentHashCode()
        return r
    }
}

/**
 * Pure Kotlin RBJ biquad filter (peaking EQ / low shelf / high shelf).
 * Exposed independently for DSP stability and frequency response unit tests.
 */
class BiquadFilter {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    // Transposed Direct Form II state (max 8 channels)
    private val z1 = DoubleArray(8)
    private val z2 = DoubleArray(8)

    fun configurePeaking(sampleRate: Int, freqHz: Double, q: Double, gainDb: Double) {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val f0 = freqHz.coerceIn(10.0, sr * 0.45)
        if (abs(gainDb) < 0.01) {
            setIdentity()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * f0 / sr
        val alpha = sin(omega) / (2.0 * q.coerceAtLeast(0.1))
        val cosW = cos(omega)

        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    private fun setIdentity() {
        b0 = 1.0
        b1 = 0.0
        b2 = 0.0
        a1 = 0.0
        a2 = 0.0
    }

    fun process(sample: Double, channel: Int): Double {
        val ch = channel.coerceIn(0, z1.lastIndex)
        val out = b0 * sample + z1[ch]
        z1[ch] = b1 * sample - a1 * out + z2[ch]
        z2[ch] = b2 * sample - a2 * out
        return if (out.isFinite()) out else 0.0
    }

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }
}

object EqPresets {
    val FREQUENCIES_HZ = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    val LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    val PRESETS: Map<String, Pair<Float, List<Float>>> = linkedMapOf(
        "Flat" to (0f to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        "Harman Hi-Res" to (-2f to listOf(4f, 3f, 1f, 0f, -1f, 0f, 2f, 3f, 2f, 1f)),
        "Deep Bass" to (-3f to listOf(6f, 5f, 4f, 2f, 0f, 0f, 1f, 1f, 2f, 1f)),
        "Vocal Clarity" to (-1.5f to listOf(-1f, -1f, 0f, 1f, 3f, 4f, 4f, 2f, 1f, 0f)),
        "Acoustic" to (-1f to listOf(2f, 1f, 1f, 0f, 1f, 1f, 2f, 3f, 2f, 1f)),
        "Electronic" to (-2.5f to listOf(5f, 4f, 2f, 0f, -1f, 0f, 1f, 3f, 4f, 3f))
    )

    fun softLimit(sample: Double): Double {
        val threshold = 0.92
        val mag = abs(sample)
        if (mag <= threshold) return sample
        val sign = if (sample >= 0.0) 1.0 else -1.0
        val excess = (mag - threshold) / (1.0 - threshold)
        return sign * (threshold + (1.0 - threshold) * tanh(excess))
    }

    fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)
}

/**
 * True 10-band Float32 Biquad Equalizer + Preamp + ReplayGain + Soft Limiter running inside
 * ExoPlayer's audio rendering pipeline, independent of Android's legacy 5-band AudioEffect.
 */
@OptIn(UnstableApi::class)
class TenBandEqAudioProcessor : BaseAudioProcessor() {

    private val paramsRef = AtomicReference(EqDspParams())
    private var appliedParams: EqDspParams? = null
    private val filters = Array(10) { BiquadFilter() }
    private var linearGain = 1.0
    private var currentSampleRate = 44100
    private var currentChannelCount = 2

    fun updateParams(params: EqDspParams) {
        val copy = params.copy(bandGainsDb = params.bandGainsDb.copyOf(10))
        paramsRef.set(copy)
    }

    fun currentParams(): EqDspParams = paramsRef.get()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        currentSampleRate = inputAudioFormat.sampleRate
        currentChannelCount = inputAudioFormat.channelCount.coerceIn(1, 8)
        appliedParams = null
        return inputAudioFormat
    }

    override fun onFlush() {
        filters.forEach { it.reset() }
    }

    override fun onReset() {
        filters.forEach { it.reset() }
        appliedParams = null
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val params = paramsRef.get()
        if (params.isUnity()) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (params != appliedParams) {
            recomputeCoefficients(params)
            appliedParams = params
        }

        val out = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())
        val inOrdered = inputBuffer.order(ByteOrder.nativeOrder())
        val channels = currentChannelCount
        var ch = 0

        if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) {
            while (inOrdered.remaining() >= 4) {
                var s = inOrdered.float.toDouble() * linearGain
                if (params.enabled) {
                    for (band in 0 until 10) {
                        s = filters[band].process(s, ch)
                    }
                }
                val limited = EqPresets.softLimit(s).coerceIn(-1.0, 1.0)
                out.putFloat(limited.toFloat())
                ch = if (ch + 1 >= channels) 0 else ch + 1
            }
        } else {
            while (inOrdered.remaining() >= 2) {
                var s = (inOrdered.short.toDouble() / 32768.0) * linearGain
                if (params.enabled) {
                    for (band in 0 until 10) {
                        s = filters[band].process(s, ch)
                    }
                }
                val limited = EqPresets.softLimit(s).coerceIn(-1.0, 1.0)
                out.putShort((limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
                ch = if (ch + 1 >= channels) 0 else ch + 1
            }
        }

        out.flip()
    }

    private fun recomputeCoefficients(params: EqDspParams) {
        val totalDb = (if (params.enabled) params.preampDb else 0f) + params.replayGainDb
        linearGain = EqPresets.dbToLinear(totalDb.toDouble()).coerceIn(0.05, 4.0)
        for (i in 0 until 10) {
            val gain = if (params.enabled) params.bandGainsDb[i].toDouble().coerceIn(-12.0, 12.0) else 0.0
            filters[i].configurePeaking(
                sampleRate = currentSampleRate,
                freqHz = EqPresets.FREQUENCIES_HZ[i].toDouble(),
                q = 1.414,
                gainDb = gain
            )
        }
    }
}
