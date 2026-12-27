package xyz.x91m0n.oxsong.data.db

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "tracks",
    indices = [
        Index("artist"),
        Index("album"),
        Index("albumId"),
        Index("folderPath"),
        Index("codecLabel"),
        Index("dateAddedSec")
    ]
)
data class TrackEntity(
    @PrimaryKey val id: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderPath: String,
    val fileName: String,
    val mimeType: String,
    val codecLabel: String,
    val bitrateBps: Int,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val replayGainTrackDb: Float?,
    val replayGainAlbumDb: Float?,
    val year: Int,
    val trackNumber: Int,
    val isFavorite: Boolean = false,
    val isExcludedFromShuffle: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val embeddedLyrics: String? = null,
    val detailsProbed: Boolean = false
) {
    val isLossless: Boolean
        get() = codecLabel in LOSSLESS_CODECS

    val albumArtUri: String
        get() = "content://media/external/audio/albumart/$albumId"

    val skipRate: Double
        get() {
            val total = playCount + skipCount
            return if (total <= 0) 0.0 else skipCount.toDouble() / total.toDouble()
        }

    companion object {
        val LOSSLESS_CODECS = setOf("FLAC", "ALAC", "WAV", "AIFF", "APE", "DSD")
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val position: Int,
    val trackId: Long
)

@Entity(tableName = "shuffle_deck_meta")
data class ShuffleDeckMetaEntity(
    @PrimaryKey val poolKey: String,
    val mode: String,
    val seedHex: String,
    val cursor: Int,
    val cycleNumber: Int,
    val totalSize: Int,
    val consecutiveArtistClumps: Int,
    val updatedAtMs: Long
)

@Entity(
    tableName = "shuffle_deck_entries",
    primaryKeys = ["poolKey", "position"],
    indices = [Index("trackId")]
)
data class ShuffleDeckEntryEntity(
    val poolKey: String,
    val position: Int,
    val trackId: Long,
    val reason: String
)

@Entity(
    tableName = "play_events",
    indices = [Index("trackId"), Index("startedAtMs")]
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val startedAtMs: Long,
    val playedMs: Long,
    val wasSkipped: Boolean,
    val hourOfDay: Int,
    val dayOfWeek: Int
)

@Entity(tableName = "track_waveforms")
data class TrackWaveformEntity(
    @PrimaryKey val trackId: Long,
    val amplitudes: ByteArray,
    val updatedAtMs: Long
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrackWaveformEntity) return false
        return trackId == other.trackId &&
            updatedAtMs == other.updatedAtMs &&
            amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int {
        var result = trackId.hashCode()
        result = 31 * result + amplitudes.contentHashCode()
        result = 31 * result + updatedAtMs.hashCode()
        return result
    }
}

@Entity(tableName = "eq_profiles")
data class EqProfileEntity(
    @PrimaryKey val deviceKey: String,
    val deviceLabel: String,
    val enabled: Boolean,
    val preampDb: Float,
    val bandsJson: String,
    val presetName: String
)

@Entity(tableName = "artist_cache")
data class ArtistCacheEntity(
    @PrimaryKey val artistName: String,
    val imageUrl: String?,
    val fetchedAtMs: Long
)
