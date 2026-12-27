package xyz.x91m0n.oxsong

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import xyz.x91m0n.oxsong.data.p2p.LocalMediaHttpServer
import xyz.x91m0n.oxsong.data.p2p.PeerInfoDto
import xyz.x91m0n.oxsong.data.p2p.ShareManifestDto
import xyz.x91m0n.oxsong.data.p2p.SharedTrackDto
import xyz.x91m0n.oxsong.data.p2p.StreamSource
import xyz.x91m0n.oxsong.data.p2p.SyncWireMessage
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class LocalMediaHttpServerTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun servesInfoManifestFullAndRange206AndWebSocketRoundtrip() {
        val samplePayload = ByteArray(4096) { i -> (i % 251).toByte() }
        val trackDto = SharedTrackDto(
            token = "t_1",
            fileName = "demo.flac",
            title = "Demo",
            artist = "Tester",
            album = "Test",
            durationMs = 180_000L,
            sizeBytes = samplePayload.size.toLong(),
            mimeType = "audio/flac",
            codecLabel = "FLAC",
            fingerprint = "abc123",
            rawLrc = "[00:01.00] Hello"
        )

        lateinit var server: LocalMediaHttpServer
        server = LocalMediaHttpServer(
            infoProvider = {
                PeerInfoDto("UnitTest", "4.0", "127.0.0.1", server.boundPort, shareCount = 1, syncActive = true)
            },
            manifestProvider = {
                ShareManifestDto("s1", "UnitTest", "MyMix", listOf(trackDto))
            },
            trackStreamProvider = { token ->
                if (token == "t_1") {
                    StreamSource(
                        lengthBytes = samplePayload.size.toLong(),
                        mimeType = "audio/flac",
                        openRange = { start, length ->
                            ByteArrayInputStream(samplePayload, start.toInt(), length.toInt())
                        }
                    )
                } else null
            },
            artBytesProvider = { token -> if (token == "t_1") byteArrayOf(1, 2, 3) else null },
            onSyncMessage = { clientId, msg ->
                if (msg.type == "PING") {
                    server.sendToClient(
                        clientId,
                        SyncWireMessage(
                            type = "PONG",
                            clientElapsedMs = msg.clientElapsedMs,
                            hostElapsedMs = 99_999L
                        )
                    )
                }
            }
        )

        val port = server.start(0)
        assertTrue(port > 0)
        val client = OkHttpClient.Builder().readTimeout(5, TimeUnit.SECONDS).build()

        try {
            // 1. /api/info
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/api/info").build()).execute().use { r ->
                assertEquals(200, r.code)
                val info = json.decodeFromString<PeerInfoDto>(r.body!!.string())
                assertEquals("UnitTest", info.deviceName)
                assertTrue(info.syncActive)
            }

            // 2. /api/share/manifest
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/api/share/manifest").build()).execute().use { r ->
                assertEquals(200, r.code)
                val manifest = json.decodeFromString<ShareManifestDto>(r.body!!.string())
                assertEquals("MyMix", manifest.playlistName)
                assertEquals("[00:01.00] Hello", manifest.tracks.first().rawLrc)
            }

            // 3. Full 200 OK track stream
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/api/track/t_1").build()).execute().use { r ->
                assertEquals(200, r.code)
                assertEquals("bytes", r.header("Accept-Ranges"))
                assertArrayEquals(samplePayload, r.body!!.bytes())
            }

            // 4. Range 206 Partial Content slice
            val rangeReq = Request.Builder()
                .url("http://127.0.0.1:$port/api/track/t_1")
                .header("Range", "bytes=100-199")
                .build()
            client.newCall(rangeReq).execute().use { r ->
                assertEquals(206, r.code)
                assertEquals("bytes 100-199/4096", r.header("Content-Range"))
                assertArrayEquals(samplePayload.copyOfRange(100, 200), r.body!!.bytes())
            }

            // 5. Real OkHttp WebSocket RFC 6455 Ping/Pong roundtrip
            val latch = CountDownLatch(1)
            val received = AtomicReference<SyncWireMessage?>(null)
            val wsReq = Request.Builder().url("ws://127.0.0.1:$port/ws/sync").build()
            val ws = client.newWebSocket(wsReq, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    webSocket.send(json.encodeToString(SyncWireMessage(type = "PING", clientElapsedMs = 1234L)))
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    received.set(json.decodeFromString<SyncWireMessage>(text))
                    latch.countDown()
                }
            })

            assertTrue("WebSocket PONG timed out", latch.await(5, TimeUnit.SECONDS))
            val pong = received.get()
            assertNotNull(pong)
            assertEquals("PONG", pong!!.type)
            assertEquals(1234L, pong.clientElapsedMs)
            assertEquals(99_999L, pong.hostElapsedMs)
            ws.close(1000, "done")
        } finally {
            server.stop()
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun parsesHttpByteRangesProperly() {
        assertEquals(0L to 99L, LocalMediaHttpServer.parseByteRange("bytes=0-99", 1000))
        assertEquals(500L to 999L, LocalMediaHttpServer.parseByteRange("bytes=500-", 1000))
        assertEquals(900L to 999L, LocalMediaHttpServer.parseByteRange("bytes=-100", 1000))
        assertEquals(null, LocalMediaHttpServer.parseByteRange("bytes=1500-2000", 1000))
        assertEquals(null, LocalMediaHttpServer.parseByteRange("items=0-10", 1000))
    }
}
