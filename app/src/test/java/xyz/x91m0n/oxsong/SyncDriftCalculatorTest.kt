package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.playback.sync.ClockSample
import xyz.x91m0n.oxsong.playback.sync.DriftAction
import xyz.x91m0n.oxsong.playback.sync.SyncDriftCalculator

class SyncDriftCalculatorTest {

    @Test
    fun estimatesOffsetUsingLowestRttSample() {
        val samples = listOf(
            ClockSample(clientSentElapsedMs = 1_000L, clientReceivedElapsedMs = 1_200L, hostElapsedMs = 6_200L), // RTT 200
            ClockSample(clientSentElapsedMs = 2_000L, clientReceivedElapsedMs = 2_020L, hostElapsedMs = 7_010L)  // RTT 20 -> offset = 5000
        )
        assertEquals(5_000L, SyncDriftCalculator.estimateClockOffsetMs(samples))
    }

    @Test
    fun appliesDeadbandSpeedClampAndHardSeek() {
        assertEquals(DriftAction.NoOp, SyncDriftCalculator.computeCorrection(10_000L, 9_980L, isPlaying = true))
        assertEquals(DriftAction.NoOp, SyncDriftCalculator.computeCorrection(10_000L, 10_030L, isPlaying = true))

        val behind = SyncDriftCalculator.computeCorrection(10_100L, 10_000L, isPlaying = true)
        assertTrue(behind is DriftAction.AdjustSpeed)
        assertTrue((behind as DriftAction.AdjustSpeed).multiplier in 1.001f..SyncDriftCalculator.MAX_SPEED)

        val ahead = SyncDriftCalculator.computeCorrection(9_900L, 10_000L, isPlaying = true)
        assertTrue(ahead is DriftAction.AdjustSpeed)
        assertTrue((ahead as DriftAction.AdjustSpeed).multiplier in SyncDriftCalculator.MIN_SPEED..0.999f)

        val far = SyncDriftCalculator.computeCorrection(12_000L, 10_000L, isPlaying = true)
        assertEquals(DriftAction.HardSeek(12_000L), far)

        assertEquals(DriftAction.NoOp, SyncDriftCalculator.computeCorrection(10_050L, 10_000L, isPlaying = false))
        assertEquals(DriftAction.HardSeek(10_200L), SyncDriftCalculator.computeCorrection(10_200L, 10_000L, isPlaying = false))
    }

    @Test
    fun computesExpectedPositionWithAudioOffset() {
        val expected = SyncDriftCalculator.computeExpectedHostPositionMs(
            hostSnapshotPositionMs = 30_000L,
            hostSnapshotElapsedMs = 100_000L,
            hostIsPlaying = true,
            nowClientElapsedMs = 95_500L,
            clockOffsetMs = 5_000L,
            audioOffsetMs = -120L
        )
        // Host now = 100_500 -> elapsed 500 -> 30_500 - 120 = 30_380
        assertEquals(30_380L, expected)
    }
}
