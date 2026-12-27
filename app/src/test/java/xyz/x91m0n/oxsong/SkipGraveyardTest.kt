package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.PlayEventEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.p2p.SharedTrackDto
import xyz.x91m0n.oxsong.data.p2p.TrackFingerprintMatcher
import xyz.x91m0n.oxsong.domain.mixes.SmartMixEngine
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode

class SkipGraveyardTest {

    private val dayMs = 86_400_000L

    private fun track(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist $id",
        playCount: Int = 0,
        skipCount: Int = 0,
        isFavorite: Boolean = false,
        durationMs: Long = 180_000L,
        sizeBytes: Long = 10_000_000L,
        fileName: String = "track_$id.flac"
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = artist,
        album = "Album",
        albumId = id,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = id,
        folderPath = "/Music",
        fileName = fileName,
        mimeType = "audio/flac",
        codecLabel = "FLAC",
        bitrateBps = 1_000_000,
        sampleRateHz = 44_100,
        bitDepth = 16,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2026,
        trackNumber = 1,
        isFavorite = isFavorite,
        playCount = playCount,
        skipCount = skipCount
    )

    @Test
    fun distinguishesChronicMultiDaySkipsFromSameDayVibeSkipsAndProtectsFavorites() {
        val chronic = track(1L, playCount = 0, skipCount = 3)
        val sameDay = track(2L, playCount = 0, skipCount = 3)
        val favorite = track(3L, playCount = 1, skipCount = 4, isFavorite = true)

        val base = 100L * dayMs
        val events = listOf(
            // Track 1: 3 early skips across 3 distinct days -> CHRONIC
            PlayEventEntity(trackId = 1L, startedAtMs = base, playedMs = 8_000L, wasSkipped = true, hourOfDay = 12, dayOfWeek = 2),
            PlayEventEntity(trackId = 1L, startedAtMs = base + dayMs, playedMs = 5_000L, wasSkipped = true, hourOfDay = 18, dayOfWeek = 3),
            PlayEventEntity(trackId = 1L, startedAtMs = base + 2 * dayMs, playedMs = 11_000L, wasSkipped = true, hourOfDay = 9, dayOfWeek = 4),
            // Track 2: 3 early skips on the SAME day (wrong vibe) -> NOT chronic
            PlayEventEntity(trackId = 2L, startedAtMs = base + 1_000L, playedMs = 6_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 2),
            PlayEventEntity(trackId = 2L, startedAtMs = base + 5_000L, playedMs = 7_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 2),
            PlayEventEntity(trackId = 2L, startedAtMs = base + 9_000L, playedMs = 4_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 2),
            // Track 3: favorite -> IMMUNE
            PlayEventEntity(trackId = 3L, startedAtMs = base, playedMs = 5_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 2),
            PlayEventEntity(trackId = 3L, startedAtMs = base + dayMs, playedMs = 5_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 3),
            PlayEventEntity(trackId = 3L, startedAtMs = base + 2 * dayMs, playedMs = 5_000L, wasSkipped = true, hourOfDay = 10, dayOfWeek = 4)
        )

        val chronicIds = SmartMixEngine.computeChronicSkipIds(listOf(chronic, sameDay, favorite), events)
        assertEquals(setOf(1L), chronicIds)
    }

    @Test
    fun shuffleDemotesChronicSkipsToTailWithoutLosingOrDuplicatingTracks() {
        val tracks = (1L..10L).map { id -> track(id, isFavorite = id == 9L) }
        val engine = ShuffleEngine()
        val dealt = engine.dealDeck(
            tracks = tracks,
            mode = ShuffleMode.TRUE_CSPRNG_DECK,
            chronicSkipTrackIds = setOf(2L, 5L, 9L) // 9L is favorite -> must stay in main pool!
        )

        assertEquals(10, dealt.entries.size)
        assertEquals((1L..10L).toSet(), dealt.entries.map { it.trackId }.toSet())
        val lastTwo = dealt.entries.takeLast(2).map { it.trackId }.toSet()
        assertEquals(setOf(2L, 5L), lastTwo)
        assertFalse(dealt.entries.first { it.trackId == 9L }.reason.contains("скипы"))
    }

    @Test
    fun matchesRemoteTrackFingerprintDeduplication() {
        val local = listOf(
            track(1L, title = "Night Drive", artist = "Synthwave", durationMs = 200_000L, sizeBytes = 25_000_000L, fileName = "night.flac")
        )
        val remoteSame = SharedTrackDto(
            token = "tok",
            fileName = "renamed_copy.flac",
            title = "Night Drive!",
            artist = "synthwave",
            album = "Other",
            durationMs = 201_200L,
            sizeBytes = 24_900_000L,
            mimeType = "audio/flac",
            codecLabel = "FLAC",
            fingerprint = "fp"
        )
        val matched = TrackFingerprintMatcher.findLocalMatch(remoteSame, local)
        assertNotNull(matched)
        assertEquals(1L, matched!!.id)
    }
}
