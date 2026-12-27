package xyz.x91m0n.oxsong.data.p2p

import kotlinx.serialization.Serializable
import xyz.x91m0n.oxsong.data.db.TrackEntity
import java.security.MessageDigest
import kotlin.math.abs

@Serializable
data class PeerInfoDto(
    val deviceName: String,
    val appVersion: String = "4.0",
    val hostIp: String,
    val port: Int,
    val shareCount: Int = 0,
    val sharePlaylistName: String? = null,
    val syncActive: Boolean = false,
    val syncTrackTitle: String? = null
)

@Serializable
data class SharedTrackDto(
    val token: String,
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val codecLabel: String,
    val fingerprint: String,
    val rawLrc: String? = null
)

@Serializable
data class ShareManifestDto(
    val sessionId: String,
    val senderName: String,
    val playlistName: String? = null,
    val tracks: List<SharedTrackDto> = emptyList()
)

@Serializable
data class SyncWireMessage(
    val type: String, // "PING" | "PONG" | "STATE" | "CMD"
    val clientElapsedMs: Long = 0L,
    val hostElapsedMs: Long = 0L,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val revision: Long = 0L,
    val queueIndex: Int = -1,
    val queueSize: Int = 0,
    val track: SharedTrackDto? = null,
    val commandAction: String? = null
)

object TrackFingerprintMatcher {

    fun fingerprintFor(
        title: String,
        artist: String,
        durationMs: Long,
        sizeBytes: Long
    ): String {
        val raw = "${normalizeText(artist)}|${normalizeText(title)}|${durationMs / 1000L}|$sizeBytes"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun findLocalMatch(remote: SharedTrackDto, localTracks: List<TrackEntity>): TrackEntity? {
        if (localTracks.isEmpty()) return null

        val remoteFileLower = remote.fileName.trim().lowercase()
        val remoteStem = remoteFileLower.substringBeforeLast('.')
        val remoteArtist = normalizeText(remote.artist)
        val remoteTitle = normalizeText(remote.title)

        // 1. Exact filename + size
        if (remoteFileLower.isNotBlank() && remote.sizeBytes > 0L) {
            localTracks.firstOrNull {
                it.fileName.trim().lowercase() == remoteFileLower && it.sizeBytes == remote.sizeBytes
            }?.let { return it }
        }

        // 2. Normalized artist + title + duration within 2.5s
        if (remoteTitle.isNotBlank() && remote.durationMs > 0L) {
            localTracks.firstOrNull { local ->
                normalizeText(local.artist) == remoteArtist &&
                    normalizeText(local.title) == remoteTitle &&
                    abs(local.durationMs - remote.durationMs) <= 2_500L
            }?.let { return it }
        }

        // 3. Same file stem + size within 4 KB
        if (remoteStem.isNotBlank() && remote.sizeBytes > 0L) {
            localTracks.firstOrNull { local ->
                local.fileName.trim().lowercase().substringBeforeLast('.') == remoteStem &&
                    abs(local.sizeBytes - remote.sizeBytes) <= 4_096L
            }?.let { return it }
        }

        return null
    }

    private fun normalizeText(input: String): String {
        return input
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
    }
}
