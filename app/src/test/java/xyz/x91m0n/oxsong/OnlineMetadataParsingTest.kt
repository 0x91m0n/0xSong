package xyz.x91m0n.oxsong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.network.OnlineMetadataClient

class OnlineMetadataParsingTest {

    private val client = OnlineMetadataClient()

    @Test
    fun prefersSyncedLyricsFromLrclibObject() {
        val json = """
            {
              "id": 123,
              "syncedLyrics": "[00:10.00]Hello\n[00:15.00]World",
              "plainLyrics": "Hello\nWorld"
            }
        """.trimIndent()
        val parsed = client.parseLrclibObject(json)
        assertTrue(parsed!!.startsWith("[00:10.00]"))
    }

    @Test
    fun fallsBackToPlainLyricsWhenNoSynced() {
        val json = """
            {
              "syncedLyrics": null,
              "plainLyrics": "Just plain text"
            }
        """.trimIndent()
        assertEquals("Just plain text", client.parseLrclibObject(json))
    }

    @Test
    fun parsesDeezerArtistPortrait() {
        val json = """
            {
              "data": [
                {
                  "id": 42,
                  "name": "System Of A Down",
                  "picture_medium": "https://cdn-images.dzcdn.net/images/artist/abc/250x250.jpg",
                  "picture_big": "https://cdn-images.dzcdn.net/images/artist/abc/500x500.jpg"
                }
              ]
            }
        """.trimIndent()
        assertEquals(
            "https://cdn-images.dzcdn.net/images/artist/abc/500x500.jpg",
            client.parseDeezerArtistPhoto(json)
        )
    }

    @Test
    fun returnsNullOnEmptyDeezerResponse() {
        assertNull(client.parseDeezerArtistPhoto("""{"data": []}"""))
    }

    @Test
    fun cleansTrackTitleAndPrimaryArtist() {
        assertEquals("madk1d", OnlineMetadataClient.primaryArtistDisplay("madk1d & Юпи feat. Someone"))
        assertEquals("Chop Suey!", OnlineMetadataClient.cleanTrackTitle("Chop Suey! (Official Audio)"))
    }
}
