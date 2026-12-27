package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.PlayEventEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.mixes.SmartMixEngine

class SmartMixEngineTest {

    private fun track(
        id: Long,
        codec: String = "FLAC",
        playCount: Int = 0,
        skipCount: Int = 0,
        lastPlayedAtMs: Long = 0L,
        bitrateBps: Int = 1_100_000
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = "T$id",
        artist = "Artist $id",
        album = "Album",
        albumId = 1L,
        durationMs = 180_000L,
        sizeBytes = 20_000_000L,
        dateAddedSec = id,
        folderPath = "/Music",
        fileName = "t$id.${codec.lowercase()}",
        mimeType = "audio/${codec.lowercase()}",
        codecLabel = codec,
        bitrateBps = bitrateBps,
        sampleRateHz = 48_000,
        bitDepth = if (codec == "FLAC") 24 else 0,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2025,
        trackNumber = id.toInt(),
        playCount = playCount,
        skipCount = skipCount,
        lastPlayedAtMs = lastPlayedAtMs
    )

    @Test
    fun buildsExpectedMixesIncludingLosslessAndForgotten() {
        val now = 1_800_000_000_000L
        val tracks = listOf(
            track(1, codec = "FLAC", playCount = 5, lastPlayedAtMs = now - 45L * 86_400_000L),
            track(2, codec = "FLAC", playCount = 0),
            track(3, codec = "MP3", playCount = 0, bitrateBps = 320_000),
            track(4, codec = "MP3", playCount = 2, skipCount = 8, bitrateBps = 320_000)
        )
        val engine = SmartMixEngine()
        val mixes = engine.buildMixes(tracks, emptyList(), now)

        val lossless = mixes.first { it.id == "lossless" }
        assertEquals(setOf(1L, 2L), lossless.trackIds.toSet())

        val rediscover = mixes.first { it.id == "rediscover" }
        assertTrue(1L in rediscover.trackIds)

        val forgotten = mixes.first { it.id == "forgotten" }
        assertEquals(setOf(2L, 3L), forgotten.trackIds.toSet())
    }

    @Test
    fun computesAudioDnaAndSkipRadar() {
        val now = 1_800_000_000_000L
        val tracks = listOf(
            track(1, codec = "FLAC", playCount = 5, skipCount = 0),
            track(2, codec = "FLAC", playCount = 2, skipCount = 8), // 80% skipped
            track(3, codec = "MP3", playCount = 3, skipCount = 0, bitrateBps = 320_000),
            track(4, codec = "MP3", playCount = 1, skipCount = 0, bitrateBps = 320_000)
        )
        val events = listOf(
            PlayEventEntity(1, 1, now - 1000L, 180_000L, false, 20, 5),
            PlayEventEntity(2, 1, now - 86_400_000L, 120_000L, false, 20, 4)
        )
        val dna = SmartMixEngine().computeAudioDna(tracks, events, now)

        assertEquals(4, dna.totalTracks)
        assertEquals(50, dna.losslessPercent)
        assertEquals(2, dna.listeningStreakDays)
        assertEquals(1, dna.skipRadar.size)
        assertEquals(2L, dna.skipRadar.first().track.id)
        assertEquals(80, dna.skipRadar.first().skipRatePercent)
    }

    @Test
    fun computesYearReviewStatsAndPersona() {
        val now = 1_800_000_000_000L
        val tracks = listOf(
            track(1, codec = "FLAC", playCount = 12, skipCount = 0),
            track(2, codec = "FLAC", playCount = 8, skipCount = 1),
            track(3, codec = "MP3", playCount = 4, skipCount = 3, bitrateBps = 320_000)
        )
        val events = listOf(
            PlayEventEntity(1, 1, now - 3_600_000L, 180_000L, false, 23, 6), // Saturday 23:00
            PlayEventEntity(2, 1, now - 7_200_000L, 180_000L, false, 23, 6),
            PlayEventEntity(3, 2, now - 86_400_000L, 150_000L, false, 14, 2) // Monday 14:00
        )
        val review = SmartMixEngine().computeYearReview(tracks, events, year = 2026, nowMs = now)

        assertEquals(3, review.totalTracks)
        assertEquals(66, review.losslessPercent)
        assertEquals(3, review.uniqueArtists)
        assertEquals(24, review.totalPlays)
        assertEquals(4, review.totalSkips)
        assertEquals(14, review.overallSkipRatePercent) // 4 / 28
        assertEquals(23, review.peakHour)
        assertEquals(24, review.hourlyDistribution.size)
        assertEquals(7, review.weekdayDistribution.size)
        assertEquals("Хранитель Lossless", review.personaTitle)
        assertEquals(1L, review.topTracks.first().id)
    }
}
