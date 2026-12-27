package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.repo.MusicRepository
import xyz.x91m0n.oxsong.domain.playlists.PlaylistFileParser
import xyz.x91m0n.oxsong.playback.PlaybackSource
import xyz.x91m0n.oxsong.playback.PlaybackSourceKind
import xyz.x91m0n.oxsong.ui.components.formatTrackCount

class PlaylistFileParserTest {

    private fun track(id: Long, title: String, artist: String, folder: String, file: String) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = artist,
        album = "Album",
        albumId = id,
        durationMs = 180_000L,
        sizeBytes = 10_000_000L,
        dateAddedSec = id,
        folderPath = folder,
        fileName = file,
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
    fun parsesM3u8WithBomUrlEncodedPathsAndExtInf() {
        val m3u = """
            ${"\uFEFF"}#EXTM3U
            #EXTINF:180,Artist One - Song Alpha
            file:///storage/emulated/0/Music/Song%20Alpha.flac
            #EXTINF:210,Artist Two - Night Drive
            /storage/emulated/0/Other/missing_name.mp3
            #EXTINF:150,Ghost - Missing
            /storage/emulated/0/Music/nope.flac
        """.trimIndent()

        val lib = listOf(
            track(1L, "Song Alpha", "Artist One", "/storage/emulated/0/Music", "Song Alpha.flac"),
            track(2L, "Night Drive", "Artist Two", "/storage/emulated/0/Music", "track_02.flac")
        )

        val draft = PlaylistFileParser.parseM3u("Мой микс", m3u)
        assertEquals("Мой микс", draft.name)
        assertEquals(3, draft.entries.size)

        val (matched, unmatched) = PlaylistFileParser.matchTracks(draft.entries, lib)
        assertEquals(listOf(1L, 2L), matched)
        assertEquals(1, unmatched)
    }

    @Test
    fun parsesPlsOrderedEntries() {
        val pls = """
            [playlist]
            File2=/Music/second.flac
            Title2=Second Track
            File1=/Music/first.mp3
            Title1=First Track
            NumberOfEntries=2
        """.trimIndent()

        val lib = listOf(
            track(10L, "First Track", "A", "/Music", "first.mp3"),
            track(20L, "Second Track", "B", "/Music", "second.flac")
        )

        val draft = PlaylistFileParser.parsePls("Из PLS", pls)
        assertEquals(2, draft.entries.size)
        val (matched, unmatched) = PlaylistFileParser.matchTracks(draft.entries, lib)
        assertEquals(listOf(10L, 20L), matched)
        assertEquals(0, unmatched)
    }

    @Test
    fun parsesJsonPlaylistBackup() {
        val json = """
            {
              "playlists": [
                {
                  "name": "Ночные",
                  "songs": [
                    { "path": "/Music/one.flac", "title": "One", "artist": "X" },
                    { "title": "Two", "artist": "Y" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val lib = listOf(
            track(1L, "One", "X", "/Music", "one.flac"),
            track(2L, "Two", "Y", "/Music", "renamed.mp3")
        )
        val drafts = PlaylistFileParser.parseJsonPlaylists("Fallback", json)
        assertEquals(1, drafts.size)
        assertEquals("Ночные", drafts.first().name)
        val (matched, unmatched) = PlaylistFileParser.matchTracks(drafts.first().entries, lib)
        assertEquals(listOf(1L, 2L), matched)
        assertEquals(0, unmatched)
    }

    @Test
    fun matchesByFileStemWhenExtensionDiffers() {
        val m3u = "/storage/emulated/0/Music/CoolTrack.mp3"
        val lib = listOf(track(7L, "Other Title", "Z", "/Music", "CoolTrack.flac"))
        val draft = PlaylistFileParser.parseM3u("Stem", m3u)
        val (matched, unmatched) = PlaylistFileParser.matchTracks(draft.entries, lib)
        assertEquals(listOf(7L), matched)
        assertEquals(0, unmatched)
    }

    @Test
    fun detectsFavoritesPlaylistNames() {
        assertTrue(MusicRepository.isFavoritesPlaylistName("Favorites"))
        assertTrue(MusicRepository.isFavoritesPlaylistName("  favorites "))
        assertTrue(MusicRepository.isFavoritesPlaylistName("\uFEFFFavorites"))
        assertTrue(MusicRepository.isFavoritesPlaylistName("Избранное"))
        assertTrue(MusicRepository.isFavoritesPlaylistName("Liked Songs"))
        assertTrue(MusicRepository.isFavoritesPlaylistName("Мне нравится"))
        assertFalse(MusicRepository.isFavoritesPlaylistName("Workout"))
        assertFalse(MusicRepository.isFavoritesPlaylistName("My Mix"))
    }

    @Test
    fun formatsRussianTrackCounts() {
        assertEquals("0 треков", formatTrackCount(0))
        assertEquals("1 трек", formatTrackCount(1))
        assertEquals("2 трека", formatTrackCount(2))
        assertEquals("5 треков", formatTrackCount(5))
        assertEquals("11 треков", formatTrackCount(11))
        assertEquals("21 трек", formatTrackCount(21))
        assertEquals("102 трека", formatTrackCount(102))
    }

    @Test
    fun formatsPlaybackSourceBadges() {
        val wave = PlaybackSource(PlaybackSourceKind.WAVE, "Волна 0x", moodKey = "ALL")
        assertTrue(wave.isWave)
        assertEquals("Волна 0x", wave.displayBadge)

        val pl = PlaybackSource(PlaybackSourceKind.PLAYLIST, "Favorites")
        assertFalse(pl.isWave)
        assertEquals("Плейлист · Favorites", pl.displayBadge)

        val fav = PlaybackSource(PlaybackSourceKind.FAVORITES, "Мне нравится")
        assertFalse(fav.isWave)
        assertEquals("Мне нравится", fav.displayBadge)

        val album = PlaybackSource(PlaybackSourceKind.ALBUM, "Still Here")
        assertFalse(album.isWave)
        assertEquals("Альбом · Still Here", album.displayBadge)

        val mix = PlaybackSource(PlaybackSourceKind.MIX, "Забытая полка")
        assertFalse(mix.isWave)
        assertEquals("Подборка · Забытая полка", mix.displayBadge)
    }
}
