package xyz.x91m0n.oxsong.playback.sync

import kotlin.math.abs

data class ClockSample(
    val clientSentElapsedMs: Long,
    val clientReceivedElapsedMs: Long,
    val hostElapsedMs: Long
) {
    val rttMs: Long
        get() = (clientReceivedElapsedMs - clientSentElapsedMs).coerceAtLeast(0L)

    val offsetMs: Long
        get() = hostElapsedMs - (clientSentElapsedMs + rttMs / 2L)
}

sealed class DriftAction {
    data object NoOp : DriftAction()
    data class AdjustSpeed(val multiplier: Float) : DriftAction()
    data class HardSeek(val targetPositionMs: Long) : DriftAction()
}

/**
 * Pure-Kotlin NTP-style clock offset and proportional drift correction engine for SyncPlay.
 * Uses hysteresis so SonicAudioProcessor avoids flapping in/out of bypass on minor jitter.
 */
object SyncDriftCalculator {
    const val DEADBAND_MS = 35L
    const val HARD_SEEK_THRESHOLD_MS = 250L
    const val PAUSED_SEEK_THRESHOLD_MS = 80L
    const val MIN_SPEED = 0.985f
    const val MAX_SPEED = 1.015f

    fun estimateClockOffsetMs(samples: List<ClockSample>): Long {
        if (samples.isEmpty()) return 0L
        return samples.minByOrNull { it.rttMs }?.offsetMs ?: 0L
    }

    fun computeExpectedHostPositionMs(
        hostSnapshotPositionMs: Long,
        hostSnapshotElapsedMs: Long,
        hostIsPlaying: Boolean,
        nowClientElapsedMs: Long,
        clockOffsetMs: Long,
        audioOffsetMs: Long
    ): Long {
        val elapsedSinceSnapshot = if (hostIsPlaying) {
            val estimatedHostNow = nowClientElapsedMs + clockOffsetMs
            (estimatedHostNow - hostSnapshotElapsedMs).coerceIn(0L, 60_000L)
        } else {
            0L
        }
        return (hostSnapshotPositionMs + elapsedSinceSnapshot + audioOffsetMs).coerceAtLeast(0L)
    }

    fun computeCorrection(
        expectedHostPosMs: Long,
        actualGuestPosMs: Long,
        isPlaying: Boolean
    ): DriftAction {
        val driftMs = expectedHostPosMs - actualGuestPosMs
        val absDrift = abs(driftMs)

        if (!isPlaying) {
            return if (absDrift > PAUSED_SEEK_THRESHOLD_MS) {
                DriftAction.HardSeek(expectedHostPosMs)
            } else {
                DriftAction.NoOp
            }
        }

        return when {
            absDrift <= DEADBAND_MS -> DriftAction.NoOp
            absDrift > HARD_SEEK_THRESHOLD_MS -> DriftAction.HardSeek(expectedHostPosMs)
            else -> {
                // Positive drift means guest is behind host -> slightly speed up (> 1.0f)
                val speed = (1.0f + driftMs / 2_000f).coerceIn(MIN_SPEED, MAX_SPEED)
                DriftAction.AdjustSpeed(speed)
            }
        }
    }
}
