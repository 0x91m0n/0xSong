package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.shuffle.RandomSource
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import kotlin.random.Random

private class SeededRandomSource(seed: Long) : RandomSource {
    private val rng = Random(seed)
    override fun nextInt(bound: Int): Int = rng.nextInt(bound)
    override fun nextDouble(): Double = rng.nextDouble()
    override fun nextBytes(array: ByteArray) { rng.nextBytes(array) }
}

class ShuffleEngineTest {

    private fun makeTrack(
        id: Long,
        artist: String = "Artist ${id % 10}",
        excluded: Boolean = false,
        playCount: Int = 0,
        skipCount: Int = 0,
        lastPlayedAtMs: Long = 0L
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = "Track $id",
        artist = artist,
        album = "Album ${id % 5}",
        albumId = id % 5,
        durationMs = 180_000L,
        sizeBytes = 25_000_000L,
        dateAddedSec = id,
        folderPath = "/Music",
        fileName = "track_$id.flac",
        mimeType = "audio/flac",
        codecLabel = "FLAC",
        bitrateBps = 1_100_000,
        sampleRateHz = 48_000,
        bitDepth = 24,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2025,
        trackNumber = id.toInt(),
        isExcludedFromShuffle = excluded,
        playCount = playCount,
        skipCount = skipCount,
        lastPlayedAtMs = lastPlayedAtMs
    )

    @Test
    fun trueCsprngDeck_hasZeroRepeatsAcrossFullCycle() {
        val engine = ShuffleEngine()
        val tracks = (1L..120L).map { makeTrack(it) }
        val deck = engine.dealDeck(tracks, ShuffleMode.TRUE_CSPRNG_DECK)
        val ids = deck.entries.map { it.trackId }

        assertEquals(tracks.size, ids.size)
        assertEquals(tracks.size, ids.toSet().size)
        assertTrue(deck.seedHex.startsWith("0x"))
    }

    @Test
    fun trueCsprngDeck_avoidsBoundaryRepeatOnNewCycle() {
        val engine = ShuffleEngine(SeededRandomSource(42L))
        val tracks = (1L..25L).map { makeTrack(it) }
        repeat(30) { idx ->
            val lastId = ((idx % 25) + 1).toLong()
            val deck = engine.dealDeck(tracks, ShuffleMode.TRUE_CSPRNG_DECK, lastPlayedTrackId = lastId)
            assertNotEquals(lastId, deck.entries.first().trackId)
        }
    }

    @Test
    fun trueCsprngDeck_isRoughlyUniformAcrossDeals() {
        val engine = ShuffleEngine(SeededRandomSource(7L))
        val n = 10
        val tracks = (1L..n.toLong()).map { makeTrack(it) }
        val firstCounts = IntArray(n)
        val deals = 2_000
        repeat(deals) {
            val deck = engine.dealDeck(tracks, ShuffleMode.TRUE_CSPRNG_DECK)
            firstCounts[(deck.entries.first().trackId - 1).toInt()]++
        }
        val expected = deals.toDouble() / n
        for (count in firstCounts) {
            assertTrue("Bucket count $count far from expected $expected", count in (expected * 0.65).toInt()..(expected * 1.35).toInt())
        }
    }

    @Test
    fun antiClumpFair_eliminatesBackToBackArtistRepeats() {
        val engine = ShuffleEngine(SeededRandomSource(123L))
        val tracks = buildList {
            repeat(8) { add(makeTrack((size + 1).toLong(), artist = "Artist A")) }
            repeat(8) { add(makeTrack((size + 1).toLong(), artist = "Artist B")) }
            repeat(8) { add(makeTrack((size + 1).toLong(), artist = "Artist C")) }
            repeat(8) { add(makeTrack((size + 1).toLong(), artist = "Artist D")) }
        }
        val deck = engine.dealDeck(tracks, ShuffleMode.ANTI_CLUMP_FAIR)
        assertEquals(tracks.size, deck.entries.map { it.trackId }.toSet().size)
        assertEquals(0, deck.consecutiveArtistClumps)
    }

    @Test
    fun forgottenGems_prioritizesUnplayedAndOldTracks() {
        val engine = ShuffleEngine(SeededRandomSource(99L))
        val now = 1_800_000_000_000L
        val forgotten = (1L..10L).map { makeTrack(it, playCount = 0, lastPlayedAtMs = 0L) }
        val overplayed = (11L..20L).map {
            makeTrack(it, playCount = 40, skipCount = 15, lastPlayedAtMs = now - 3_600_000L)
        }
        val tracks = forgotten + overplayed

        var forgottenInTopFive = 0
        repeat(50) {
            val deck = engine.dealDeck(tracks, ShuffleMode.FORGOTTEN_GEMS, nowMs = now)
            forgottenInTopFive += deck.entries.take(5).count { it.trackId in 1L..10L }
        }
        // Forgotten tracks should strongly dominate top 5 across 50 deals
        assertTrue("Expected forgotten domination, got $forgottenInTopFive/250", forgottenInTopFive > 180)
    }

    @Test
    fun excludedTracksAreSkippedInDeck() {
        val engine = ShuffleEngine()
        val tracks = (1L..20L).map { makeTrack(it, excluded = it <= 3L) }
        val deck = engine.dealDeck(tracks, ShuffleMode.TRUE_CSPRNG_DECK)
        val ids = deck.entries.map { it.trackId }.toSet()
        assertEquals(17, ids.size)
        assertFalse(1L in ids)
        assertFalse(2L in ids)
        assertFalse(3L in ids)
    }
}
