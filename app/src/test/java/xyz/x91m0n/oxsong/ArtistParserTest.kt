package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.artists.ArtistParser

class ArtistParserTest {

    private fun track(id: Long, artist: String, title: String = "Track $id") = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = artist,
        album = "Album",
        albumId = id,
        durationMs = 180_000L,
        sizeBytes = 10_000_000L,
        dateAddedSec = id,
        folderPath = "/Music",
        fileName = "track_$id.flac",
        mimeType = "audio/flac",
        codecLabel = "FLAC",
        bitrateBps = 1_000_000,
        sampleRateHz = 44_100,
        bitDepth = 16,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2026,
        trackNumber = 1
    )

    @Test
    fun splitsCommonCollaborationDelimiters() {
        assertEquals(listOf("монеточка", "Noize MC"), ArtistParser.parseArtists("монеточка & Noize MC"))
        assertEquals(
            listOf("влад пиво", "ЯРЧЕ СОЛНЦА", "besoboy"),
            ArtistParser.parseArtists("влад пиво, ЯРЧЕ СОЛНЦА, besoboy")
        )
        assertEquals(listOf("Oxxxymiron", "ЛСП"), ArtistParser.parseArtists("Oxxxymiron x ЛСП"))
        assertEquals(listOf("Saluki", "104"), ArtistParser.parseArtists("Saluki × 104"))
        assertEquals(listOf("A", "B", "C"), ArtistParser.parseArtists("A feat. B & C"))
        assertEquals(listOf("A", "B", "C"), ArtistParser.parseArtists("A (ft. B, C)"))
        assertEquals(listOf("A", "B", "C"), ArtistParser.parseArtists("A; B / C"))
        assertEquals(listOf("A", "B"), ArtistParser.parseArtists("A при уч. B"))
        assertEquals(listOf("A", "B"), ArtistParser.parseArtists("A + B"))
        assertEquals(listOf("A", "B"), ArtistParser.parseArtists("A vs. B"))
    }

    @Test
    fun extractsFeaturedArtistsFromTitleWithoutNonArtistTags() {
        assertEquals(
            listOf("Noize MC", "Монеточка"),
            ArtistParser.parseArtists("Noize MC", "Чайлдфри (feat. Монеточка)")
        )
        assertEquals(
            listOf("Noize MC"),
            ArtistParser.parseArtists("Noize MC", "Вселенная бесконечна (Remix)")
        )
        assertEquals(
            listOf("Noize MC"),
            ArtistParser.parseArtists("Noize MC", "Грабли (prod. by Someone)")
        )
    }

    @Test
    fun protectsLegitimateMultiWordBandNames() {
        assertEquals(listOf("AC/DC"), ArtistParser.parseArtists("AC/DC"))
        assertEquals(listOf("Tyler, The Creator"), ArtistParser.parseArtists("Tyler, The Creator"))
        assertEquals(
            listOf("Tyler, The Creator", "A\$AP Rocky"),
            ArtistParser.parseArtists("Tyler, The Creator & A\$AP Rocky")
        )
        assertEquals(listOf("Король и Шут"), ArtistParser.parseArtists("Король и Шут"))
        assertEquals(listOf("Above & Beyond"), ArtistParser.parseArtists("Above & Beyond"))
        assertEquals(listOf("Florence + The Machine"), ArtistParser.parseArtists("Florence + The Machine"))
        assertEquals(listOf("Earth, Wind & Fire"), ArtistParser.parseArtists("Earth, Wind & Fire"))
    }

    @Test
    fun groupsTracksByArtistWithCaseMergingAndSoloCollabSplit() {
        val tracks = listOf(
            track(1L, "монеточка", "Каждый раз"),
            track(2L, "Монеточка", "Нимфоманка"),
            track(3L, "Монеточка & Noize MC", "Люди с автоматами")
        )
        val groups = ArtistParser.groupTracksByArtist(tracks)
        assertEquals(2, groups.size)

        val monetochka = groups.first { it.key == "монеточка" }
        assertEquals("Монеточка", monetochka.displayName)
        assertEquals(3, monetochka.tracks.size)
        assertEquals(2, monetochka.soloTracks.size)
        assertEquals(1, monetochka.collabTracks.size)

        val noize = groups.first { it.key == "noize mc" }
        assertEquals("Noize MC", noize.displayName)
        assertEquals(1, noize.tracks.size)
        assertEquals(0, noize.soloTracks.size)
        assertEquals(1, noize.collabTracks.size)
    }
}
