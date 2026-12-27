package xyz.x91m0n.oxsong.data.p2p

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class StreamSource(
    val lengthBytes: Long,
    val mimeType: String,
    val openRange: (start: Long, length: Long) -> InputStream?
)

/**
 * Lightweight zero-dependency HTTP/1.1 + RFC 7233 Range (206 Partial Content) +
 * RFC 6455 WebSocket server for offline P2P track sharing and SyncPlay control.
 */
class LocalMediaHttpServer(
    private val infoProvider: () -> PeerInfoDto,
    private val manifestProvider: () -> ShareManifestDto,
    private val trackStreamProvider: (token: String) -> StreamSource?,
    private val artBytesProvider: (token: String) -> ByteArray?,
    private val onSyncMessage: (clientId: String, msg: SyncWireMessage) -> Unit = { _, _ -> },
    private val onSyncClientConnected: (clientId: String) -> Unit = {},
    private val onSyncClientDisconnected: (clientId: String) -> Unit = {}
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private class WsClient(
        val id: String,
        val socket: Socket,
        val out: OutputStream,
        val writeMutex: Mutex = Mutex()
    )

    private val wsClients = ConcurrentHashMap<String, WsClient>()

    val isRunning: Boolean
        get() = running.get()

    val boundPort: Int
        get() = serverSocket?.localPort ?: 0

    val connectedSyncClients: Int
        get() = wsClients.size

    fun start(preferredPort: Int = 0): Int {
        if (running.get()) return boundPort
        val ss = try {
            ServerSocket(preferredPort, 32, InetAddress.getByName("0.0.0.0"))
        } catch (_: Throwable) {
            ServerSocket(0, 32, InetAddress.getByName("0.0.0.0"))
        }
        ss.reuseAddress = true
        serverSocket = ss
        running.set(true)

        acceptJob = scope.launch {
            while (isActive && running.get()) {
                val socket = try {
                    ss.accept()
                } catch (_: Throwable) {
                    break
                }
                socket.tcpNoDelay = true
                socket.soTimeout = 0
                launch { handleConnection(socket) }
            }
        }
        return ss.localPort
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        acceptJob?.cancel()
        acceptJob = null
        wsClients.values.forEach { client ->
            runCatching { client.socket.close() }
        }
        wsClients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    fun sendToClient(clientId: String, msg: SyncWireMessage) {
        val client = wsClients[clientId] ?: return
        val payload = json.encodeToString(msg).toByteArray(Charsets.UTF_8)
        scope.launch {
            sendWsFrame(client, OPCODE_TEXT, payload)
        }
    }

    fun broadcastSync(msg: SyncWireMessage) {
        if (wsClients.isEmpty()) return
        val payload = json.encodeToString(msg).toByteArray(Charsets.UTF_8)
        wsClients.values.forEach { client ->
            scope.launch {
                sendWsFrame(client, OPCODE_TEXT, payload)
            }
        }
    }

    private suspend fun handleConnection(socket: Socket) {
        var isWebSocket = false
        try {
            val input = BufferedInputStream(socket.getInputStream(), 16 * 1024)
            val output = BufferedOutputStream(socket.getOutputStream(), 16 * 1024)

            val requestLine = readHttpLine(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawTarget = parts[1]
            val path = rawTarget.substringBefore('?')

            val headers = LinkedHashMap<String, String>()
            while (true) {
                val line = readHttpLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim()
                    headers[key] = value
                }
            }

            if (path == "/ws/sync" && headers["upgrade"]?.equals("websocket", ignoreCase = true) == true) {
                isWebSocket = true
                handleWebSocket(socket, input, output, headers)
                return
            }

            when {
                path == "/api/info" -> {
                    val body = json.encodeToString(infoProvider()).toByteArray(Charsets.UTF_8)
                    writeSimpleResponse(output, 200, "OK", "application/json; charset=utf-8", body, method == "HEAD")
                }
                path == "/api/share/manifest" -> {
                    val body = json.encodeToString(manifestProvider()).toByteArray(Charsets.UTF_8)
                    writeSimpleResponse(output, 200, "OK", "application/json; charset=utf-8", body, method == "HEAD")
                }
                path.startsWith("/api/art/") -> {
                    val token = decodeSegment(path.removePrefix("/api/art/"))
                    val bytes = artBytesProvider(token)
                    if (bytes == null || bytes.isEmpty()) {
                        writeSimpleResponse(output, 404, "Not Found", "text/plain", "Not found".toByteArray(), method == "HEAD")
                    } else {
                        writeSimpleResponse(output, 200, "OK", "image/jpeg", bytes, method == "HEAD")
                    }
                }
                path.startsWith("/api/track/") -> {
                    val token = decodeSegment(path.removePrefix("/api/track/"))
                    val source = trackStreamProvider(token)
                    if (source == null || source.lengthBytes <= 0L) {
                        writeSimpleResponse(output, 404, "Not Found", "text/plain", "Track not found".toByteArray(), method == "HEAD")
                    } else {
                        serveTrackStream(output, source, headers["range"], method == "HEAD")
                    }
                }
                else -> {
                    writeSimpleResponse(output, 404, "Not Found", "text/plain", "Unknown endpoint".toByteArray(), method == "HEAD")
                }
            }
        } catch (_: CancellationException) {
            // Normal shutdown
        } catch (_: Throwable) {
            // Client dropped connection or malformed request
        } finally {
            if (!isWebSocket) {
                runCatching { socket.close() }
            }
        }
    }

    private fun serveTrackStream(
        out: OutputStream,
        source: StreamSource,
        rangeHeader: String?,
        headOnly: Boolean
    ) {
        val total = source.lengthBytes
        val parsedRange = parseByteRange(rangeHeader, total)

        if (rangeHeader != null && parsedRange == null) {
            val hdr = "HTTP/1.1 416 Range Not Satisfiable\r\n" +
                "Content-Range: bytes */$total\r\n" +
                "Connection: close\r\n\r\n"
            out.write(hdr.toByteArray(Charsets.ISO_8859_1))
            out.flush()
            return
        }

        val start = parsedRange?.first ?: 0L
        val end = parsedRange?.second ?: (total - 1L)
        val contentLength = (end - start + 1L).coerceAtLeast(0L)
        val isPartial = parsedRange != null

        val headerBuilder = StringBuilder()
        if (isPartial) {
            headerBuilder.append("HTTP/1.1 206 Partial Content\r\n")
            headerBuilder.append("Content-Range: bytes $start-$end/$total\r\n")
        } else {
            headerBuilder.append("HTTP/1.1 200 OK\r\n")
        }
        headerBuilder.append("Content-Type: ${source.mimeType.ifBlank { "application/octet-stream" }}\r\n")
        headerBuilder.append("Accept-Ranges: bytes\r\n")
        headerBuilder.append("Content-Length: $contentLength\r\n")
        headerBuilder.append("Connection: close\r\n\r\n")
        out.write(headerBuilder.toString().toByteArray(Charsets.ISO_8859_1))
        out.flush()

        if (headOnly || contentLength <= 0L) return

        val stream = source.openRange(start, contentLength) ?: return
        stream.use { input ->
            val buf = ByteArray(64 * 1024)
            var remaining = contentLength
            while (remaining > 0L) {
                val toRead = minOf(buf.size.toLong(), remaining).toInt()
                val read = input.read(buf, 0, toRead)
                if (read <= 0) break
                out.write(buf, 0, read)
                remaining -= read
            }
            out.flush()
        }
    }

    private suspend fun handleWebSocket(
        socket: Socket,
        input: InputStream,
        output: OutputStream,
        headers: Map<String, String>
    ) {
        val wsKey = headers["sec-websocket-key"]
        if (wsKey.isNullOrBlank()) {
            writeSimpleResponse(output, 400, "Bad Request", "text/plain", "Missing WS key".toByteArray(), false)
            runCatching { socket.close() }
            return
        }

        val accept = computeWsAccept(wsKey)
        val upgradeResponse = "HTTP/1.1 101 Switching Protocols\r\n" +
            "Upgrade: websocket\r\n" +
            "Connection: Upgrade\r\n" +
            "Sec-WebSocket-Accept: $accept\r\n\r\n"
        output.write(upgradeResponse.toByteArray(Charsets.ISO_8859_1))
        output.flush()

        val clientId = UUID.randomUUID().toString()
        val client = WsClient(clientId, socket, output)
        wsClients[clientId] = client
        onSyncClientConnected(clientId)

        try {
            while (running.get() && !socket.isClosed) {
                val frame = readWsFrame(input) ?: break
                when (frame.opcode) {
                    OPCODE_TEXT -> {
                        val text = frame.payload.toString(Charsets.UTF_8)
                        val msg = runCatching { json.decodeFromString<SyncWireMessage>(text) }.getOrNull()
                        if (msg != null) {
                            onSyncMessage(clientId, msg)
                        }
                    }
                    OPCODE_PING -> sendWsFrame(client, OPCODE_PONG, frame.payload)
                    OPCODE_CLOSE -> {
                        sendWsFrame(client, OPCODE_CLOSE, ByteArray(0))
                        break
                    }
                    else -> Unit
                }
            }
        } catch (_: Throwable) {
            // Disconnected
        } finally {
            wsClients.remove(clientId)
            runCatching { socket.close() }
            onSyncClientDisconnected(clientId)
        }
    }

    private data class WsFrame(val opcode: Int, val payload: ByteArray)

    private fun readWsFrame(input: InputStream): WsFrame? {
        val b0 = input.read()
        if (b0 < 0) return null
        val b1 = input.read()
        if (b1 < 0) return null

        val opcode = b0 and 0x0F
        val masked = (b1 and 0x80) != 0
        var length = (b1 and 0x7F).toLong()

        when (length) {
            126L -> {
                val hi = readByteOrEof(input)
                val lo = readByteOrEof(input)
                length = ((hi shl 8) or lo).toLong()
            }
            127L -> {
                var v = 0L
                repeat(8) {
                    v = (v shl 8) or readByteOrEof(input).toLong()
                }
                length = v
            }
        }

        if (length < 0L || length > MAX_WS_PAYLOAD_BYTES) return null

        val maskKey = if (masked) readFully(input, 4) else null
        val payload = readFully(input, length.toInt())
        if (maskKey != null) {
            for (i in payload.indices) {
                payload[i] = (payload[i].toInt() xor maskKey[i and 3].toInt()).toByte()
            }
        }
        return WsFrame(opcode, payload)
    }

    private suspend fun sendWsFrame(client: WsClient, opcode: Int, payload: ByteArray) {
        if (client.socket.isClosed) return
        client.writeMutex.withLock {
            runCatching {
                val out = client.out
                out.write(0x80 or (opcode and 0x0F))
                val len = payload.size
                when {
                    len <= 125 -> out.write(len)
                    len <= 65_535 -> {
                        out.write(126)
                        out.write((len shr 8) and 0xFF)
                        out.write(len and 0xFF)
                    }
                    else -> {
                        out.write(127)
                        val lenL = len.toLong()
                        for (shift in 56 downTo 0 step 8) {
                            out.write(((lenL shr shift) and 0xFFL).toInt())
                        }
                    }
                }
                if (payload.isNotEmpty()) {
                    out.write(payload)
                }
                out.flush()
            }.onFailure {
                wsClients.remove(client.id)
                runCatching { client.socket.close() }
            }
        }
    }

    private fun writeSimpleResponse(
        out: OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        headOnly: Boolean
    ) {
        val hdr = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.ISO_8859_1))
        if (!headOnly && body.isNotEmpty()) {
            out.write(body)
        }
        out.flush()
    }

    private fun readHttpLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        var sawAny = false
        while (true) {
            val b = input.read()
            if (b < 0) return if (sawAny) buf.toString("ISO-8859-1").trimEnd('\r') else null
            sawAny = true
            if (b == '\n'.code) {
                return buf.toString("ISO-8859-1").trimEnd('\r')
            }
            buf.write(b)
            if (buf.size() > 8192) return null
        }
    }

    private fun readByteOrEof(input: InputStream): Int {
        val b = input.read()
        if (b < 0) throw EOFException("Unexpected end of stream")
        return b
    }

    private fun readFully(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(out, offset, count - offset)
            if (read < 0) throw EOFException("Unexpected end of stream")
            offset += read
        }
        return out
    }

    private fun decodeSegment(segment: String): String {
        return runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)
    }

    companion object {
        private const val WS_MAGIC_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        private const val OPCODE_TEXT = 0x1
        private const val OPCODE_CLOSE = 0x8
        private const val OPCODE_PING = 0x9
        private const val OPCODE_PONG = 0xA
        private const val MAX_WS_PAYLOAD_BYTES = 4 * 1024 * 1024L

        fun computeWsAccept(clientKey: String): String {
            val sha1 = MessageDigest.getInstance("SHA-1")
                .digest((clientKey.trim() + WS_MAGIC_GUID).toByteArray(Charsets.ISO_8859_1))
            return Base64.getEncoder().encodeToString(sha1)
        }

        fun parseByteRange(rangeHeader: String?, totalLength: Long): Pair<Long, Long>? {
            if (rangeHeader.isNullOrBlank() || totalLength <= 0L) return null
            val trimmed = rangeHeader.trim()
            if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
            val spec = trimmed.substringAfter('=').substringBefore(',').trim()
            val dash = spec.indexOf('-')
            if (dash < 0) return null

            val startStr = spec.substring(0, dash).trim()
            val endStr = spec.substring(dash + 1).trim()

            return if (startStr.isEmpty()) {
                val suffix = endStr.toLongOrNull() ?: return null
                if (suffix <= 0L) return null
                val start = (totalLength - suffix).coerceAtLeast(0L)
                start to (totalLength - 1L)
            } else {
                val start = startStr.toLongOrNull() ?: return null
                if (start < 0L || start >= totalLength) return null
                val end = if (endStr.isEmpty()) {
                    totalLength - 1L
                } else {
                    val parsedEnd = endStr.toLongOrNull() ?: return null
                    parsedEnd.coerceAtMost(totalLength - 1L)
                }
                if (end < start) return null
                start to end
            }
        }
    }
}
