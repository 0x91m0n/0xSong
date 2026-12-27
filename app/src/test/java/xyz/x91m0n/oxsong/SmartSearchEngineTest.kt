package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.search.SmartSearchEngine

class SmartSearchEngineTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        album: String = "Альбом",
        codec: String = "FLAC",
        lyrics: String? = null
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        title = title,
        artist = artist,
        album = album,
        albumId = id,
        durationMs = 200_000L,
        sizeBytes = 15_000_000L,
        dateAddedSec = id,
        folderPath = "/Music",
        fileName = "$title.${codec.lowercase()}",
        mimeType = "audio/${codec.lowercase()}",
        codecLabel = codec,
        bitrateBps = 1_000_000,
        sampleRateHz = 44_100,
        bitDepth = 16,
        channels = 2,
        replayGainTrackDb = null,
        replayGainAlbumDb = null,
        year = 2026,
        trackNumber = 1,
        embeddedLyrics = lyrics
    )

    @Test
    fun matchesLyricsAndReturnsCleanSnippet() {
        val t1 = track(
            id = 1,
            title = "Ночной проспект",
            artist = "Артист",
            lyrics = "[00:12.45] <00:12.45>Город <00:13.10>спит <00:13.80>под <00:14.20>тихий <00:14.90>снег"
        )
        val t2 = track(id = 2, title = "Другой трек", artist = "Кто-то")

        val results = SmartSearchEngine.search(listOf(t1, t2), "тихий снег")
        assertEquals(1, results.size)
        assertEquals(1L, results.first().track.id)
        assertEquals("Текст", results.first().matchBadge)
        assertNotNull(results.first().lyricSnippet)
        assertTrue(results.first().lyricSnippet!!.contains("тихий снег"))
    }

    @Test
    fun rescuesWrongKeyboardLayout() {
        val t = track(id = 1, title = "Привет мир", artist = "Тест")
        val results = SmartSearchEngine.search(listOf(t), "ghbdtn")
        assertEquals(1, results.size)
        assertEquals(1L, results.first().track.id)
    }

    @Test
    fun toleratesMinorTyposWithLevenshtein() {
        val t = track(id = 1, title = "Symphony", artist = "Beethoven")
        val results = SmartSearchEngine.search(listOf(t), "symfony")
        assertEquals(1, results.size)
        assertEquals("Похоже", results.first().matchBadge)
    }

    @Test
    fun prioritizesExactTitleOverLyricMatch() {
        val tExact = track(id = 1, title = "Снег", artist = "Икс")
        val tLyric = track(id = 2, title = "Зима", artist = "Игрек", lyrics = "[00:05.00] Падает снег")

        val results = SmartSearchEngine.search(listOf(tLyric, tExact), "снег")
        assertEquals(2, results.size)
        assertEquals(1L, results.first().track.id)
    }
}
