package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.playback.dsp.BiquadFilter
import xyz.x91m0n.oxsong.playback.dsp.EqPresets
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class TenBandEqProcessorTest {

    @Test
    fun zeroGainBiquadIsIdentity() {
        val filter = BiquadFilter()
        filter.configurePeaking(sampleRate = 48_000, freqHz = 1000.0, q = 1.414, gainDb = 0.0)
        for (i in 0 until 200) {
            val s = sin(2.0 * PI * 440.0 * i / 48_000.0)
            assertEquals(s, filter.process(s, 0), 1e-9)
        }
    }

    @Test
    fun boostedFilterRemainsStableAndAmplifiesTargetBand() {
        val sr = 48_000
        val boost = BiquadFilter().apply {
            configurePeaking(sr, freqHz = 1000.0, q = 1.414, gainDb = 9.0)
        }
        val cut = BiquadFilter().apply {
            configurePeaking(sr, freqHz = 1000.0, q = 1.414, gainDb = -9.0)
        }

        var boostRmsSq = 0.0
        var cutRmsSq = 0.0
        val samples = 10_000
        for (i in 0 until samples) {
            val input = 0.2 * sin(2.0 * PI * 1000.0 * i / sr)
            val yBoost = boost.process(input, 0)
            val yCut = cut.process(input, 0)
            assertTrue("Boost NaN/Inf at $i", yBoost.isFinite())
            assertTrue("Cut NaN/Inf at $i", yCut.isFinite())
            if (i > 1000) {
                boostRmsSq += yBoost * yBoost
                cutRmsSq += yCut * yCut
            }
        }
        assertTrue(sqrt(boostRmsSq) > sqrt(cutRmsSq) * 3.0)
    }

    @Test
    fun softLimiterKeepsSignalBounded() {
        val loud = EqPresets.softLimit(5.0)
        val loudNeg = EqPresets.softLimit(-5.0)
        assertTrue(loud <= 1.0 && loud > 0.92)
        assertTrue(loudNeg >= -1.0 && loudNeg < -0.92)
        assertEquals(0.4, EqPresets.softLimit(0.4), 1e-9)
        assertTrue(abs(EqPresets.softLimit(0.0)) < 1e-9)
    }
}
