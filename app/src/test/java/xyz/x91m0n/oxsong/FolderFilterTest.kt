package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.repo.MusicRepository

class FolderFilterTest {

    private fun track(id: Long, folder: String) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = "T$id",
        artist = "Artist",
        album = "Album",
        albumId = 1L,
        durationMs = 180_000L,
        sizeBytes = 10_000_000L,
        dateAddedSec = id,
        folderPath = folder,
        fileName = "t$id.flac",
        mimeType = "audio/flac",
        codecLabel = "FLAC",
        bitrateBps = 1_000_000,
        sampleRateHz = 44_100,
        bitDepth = 16,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2026,
        trackNumber = id.toInt()
    )

    @Test
    fun excludesTelegramAndSeparatesFolderAlbums() {
        val all = listOf(
            track(1, "/Music/Main"),
            track(2, "/Music/Main"),
            track(3, "/Download/Telegram"),
            track(4, "/Music/Mixtape2026"),
            track(5, "/Music/Mixtape2026")
        )
        val settings = AppSettings(
            excludedFolderPaths = setOf("/Download/Telegram"),
            folderAsAlbumPaths = setOf("/Music/Mixtape2026")
        )
        val filtered = MusicRepository.filterLibrary(all, settings)

        // Telegram excluded from visible completely
        assertEquals(4, filtered.visibleTracks.size)
        assertFalse(filtered.visibleTracks.any { it.id == 3L })

        // Mixtape2026 moved OUT of general list and INTO dedicated folderAlbums
        assertEquals(setOf(1L, 2L), filtered.generalTracks.map { it.id }.toSet())
        assertTrue("/Music/Mixtape2026" in filtered.folderAlbums)
        assertEquals(2, filtered.folderAlbums["/Music/Mixtape2026"]?.size)
    }
}
