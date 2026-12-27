package xyz.x91m0n.oxsong.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY dateAddedSec DESC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY dateAddedSec DESC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE detailsProbed = 0 LIMIT :limit")
    suspend fun getUnprobed(limit: Int = 40): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM tracks WHERE id NOT IN (:keepIds)")
    suspend fun deleteNotIn(keepIds: List<Long>)

    @Query("DELETE FROM tracks")
    suspend fun deleteAll()

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: Long, favorite: Boolean)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id IN (:trackIds)")
    suspend fun setFavorites(trackIds: List<Long>, favorite: Boolean)

    @Query("UPDATE tracks SET isExcludedFromShuffle = :excluded WHERE id = :trackId")
    suspend fun setExcludedFromShuffle(trackId: Long, excluded: Boolean)

    @Query(
        "UPDATE tracks SET playCount = playCount + 1, lastPlayedAtMs = :nowMs WHERE id = :trackId"
    )
    suspend fun recordPlay(trackId: Long, nowMs: Long)

    @Query(
        "UPDATE tracks SET skipCount = skipCount + 1, lastPlayedAtMs = :nowMs WHERE id = :trackId"
    )
    suspend fun recordSkip(trackId: Long, nowMs: Long)

    @Query(
        "UPDATE tracks SET codecLabel = :codec, bitrateBps = :bitrateBps, sampleRateHz = :sampleRateHz, " +
            "bitDepth = :bitDepth, channels = :channels, replayGainTrackDb = :rgTrack, " +
            "replayGainAlbumDb = :rgAlbum, embeddedLyrics = :lyrics, detailsProbed = 1 WHERE id = :trackId"
    )
    suspend fun updateProbedDetails(
        trackId: Long,
        codec: String,
        bitrateBps: Int,
        sampleRateHz: Int,
        bitDepth: Int,
        channels: Int,
        rgTrack: Float?,
        rgAlbum: Float?,
        lyrics: String?
    )

    @Query("UPDATE tracks SET embeddedLyrics = :lyrics WHERE id = :trackId")
    suspend fun updateLyrics(trackId: Long, lyrics: String)

    @Query("UPDATE tracks SET playCount = 0, skipCount = 0, lastPlayedAtMs = 0")
    suspend fun resetAllListeningStats()

    @Query("UPDATE tracks SET skipCount = 0 WHERE id = :trackId")
    suspend fun resetTrackSkips(trackId: Long)

    @Query(
        "UPDATE tracks SET isFavorite = :fav, isExcludedFromShuffle = :excluded, " +
            "playCount = :playCount, skipCount = :skipCount, lastPlayedAtMs = :lastPlayed WHERE id = :trackId"
    )
    suspend fun restoreUserMeta(
        trackId: Long,
        fav: Boolean,
        excluded: Boolean,
        playCount: Int,
        skipCount: Int,
        lastPlayed: Long
    )
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    suspend fun getAllPlaylists(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId, position")
    fun observeAllCrossRefs(): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position")
    suspend fun getTrackIdsForPlaylist(playlistId: Long): List<Long>

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getNextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRef(ref: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Transaction
    suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>) {
        clearPlaylist(playlistId)
        trackIds.forEachIndexed { index, trackId ->
            insertCrossRef(PlaylistTrackCrossRef(playlistId, index, trackId))
        }
    }
}

@Dao
interface ShuffleDeckDao {
    @Query("SELECT * FROM shuffle_deck_meta WHERE poolKey = :poolKey LIMIT 1")
    fun observeMeta(poolKey: String): Flow<ShuffleDeckMetaEntity?>

    @Query("SELECT * FROM shuffle_deck_meta WHERE poolKey = :poolKey LIMIT 1")
    suspend fun getMeta(poolKey: String): ShuffleDeckMetaEntity?

    @Query("SELECT * FROM shuffle_deck_entries WHERE poolKey = :poolKey ORDER BY position")
    fun observeEntries(poolKey: String): Flow<List<ShuffleDeckEntryEntity>>

    @Query("SELECT * FROM shuffle_deck_entries WHERE poolKey = :poolKey ORDER BY position")
    suspend fun getEntries(poolKey: String): List<ShuffleDeckEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: ShuffleDeckMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<ShuffleDeckEntryEntity>)

    @Query("DELETE FROM shuffle_deck_entries WHERE poolKey = :poolKey")
    suspend fun clearEntries(poolKey: String)

    @Query("UPDATE shuffle_deck_meta SET cursor = :cursor, updatedAtMs = :updatedAtMs WHERE poolKey = :poolKey")
    suspend fun updateCursor(poolKey: String, cursor: Int, updatedAtMs: Long)

    @Transaction
    suspend fun saveDeck(meta: ShuffleDeckMetaEntity, entries: List<ShuffleDeckEntryEntity>) {
        clearEntries(meta.poolKey)
        upsertMeta(meta)
        insertEntries(entries)
    }
}

@Dao
interface PlayEventDao {
    @Query("SELECT * FROM play_events ORDER BY startedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 5000): Flow<List<PlayEventEntity>>

    @Query("SELECT * FROM play_events ORDER BY startedAtMs DESC")
    suspend fun getAll(): List<PlayEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PlayEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<PlayEventEntity>)

    @Query("DELETE FROM play_events")
    suspend fun deleteAll()

    @Query("DELETE FROM play_events WHERE trackId = :trackId AND wasSkipped = 1")
    suspend fun deleteSkipsForTrack(trackId: Long)
}

@Dao
interface WaveformDao {
    @Query("SELECT * FROM track_waveforms WHERE trackId = :trackId LIMIT 1")
    suspend fun get(trackId: Long): TrackWaveformEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrackWaveformEntity)
}

@Dao
interface EqProfileDao {
    @Query("SELECT * FROM eq_profiles")
    fun observeAll(): Flow<List<EqProfileEntity>>

    @Query("SELECT * FROM eq_profiles")
    suspend fun getAll(): List<EqProfileEntity>

    @Query("SELECT * FROM eq_profiles WHERE deviceKey = :deviceKey LIMIT 1")
    suspend fun get(deviceKey: String): EqProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: EqProfileEntity)
}

@Dao
interface ArtistCacheDao {
    @Query("SELECT * FROM artist_cache")
    fun observeAll(): Flow<List<ArtistCacheEntity>>

    @Query("SELECT * FROM artist_cache WHERE artistName = :artistName LIMIT 1")
    suspend fun get(artistName: String): ArtistCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ArtistCacheEntity)
}
