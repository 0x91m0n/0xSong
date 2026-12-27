package xyz.x91m0n.oxsong.data.repo

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import xyz.x91m0n.oxsong.data.db.ArtistCacheEntity
import xyz.x91m0n.oxsong.data.db.EqProfileEntity
import xyz.x91m0n.oxsong.data.db.OxSongDatabase
import xyz.x91m0n.oxsong.data.db.PlayEventEntity
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.data.db.PlaylistTrackCrossRef
import xyz.x91m0n.oxsong.data.db.ShuffleDeckEntryEntity
import xyz.x91m0n.oxsong.data.db.ShuffleDeckMetaEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.data.network.OnlineMetadataClient
import xyz.x91m0n.oxsong.data.prefs.AppSettings
import xyz.x91m0n.oxsong.data.prefs.SettingsStore
import xyz.x91m0n.oxsong.data.scanner.FlacStreamInfo
import xyz.x91m0n.oxsong.data.scanner.LrcParser
import xyz.x91m0n.oxsong.data.scanner.LyricLine
import xyz.x91m0n.oxsong.data.scanner.MediaStoreScanner
import xyz.x91m0n.oxsong.data.scanner.WaveformExtractor
import xyz.x91m0n.oxsong.domain.mixes.AudioDnaReport
import xyz.x91m0n.oxsong.domain.mixes.SmartMix
import xyz.x91m0n.oxsong.domain.mixes.SmartMixEngine
import xyz.x91m0n.oxsong.domain.mixes.YearReviewReport
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import java.util.Calendar

class MusicRepository(
    val db: OxSongDatabase,
    private val scanner: MediaStoreScanner,
    private val waveformExtractor: WaveformExtractor,
    val settingsStore: SettingsStore,
    val shuffleEngine: ShuffleEngine = ShuffleEngine(),
    val smartMixEngine: SmartMixEngine = SmartMixEngine(shuffleEngine),
    val onlineClient: OnlineMetadataClient = OnlineMetadataClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    val tracksFlow: Flow<List<TrackEntity>> = db.trackDao().observeAll()
    val playlistsFlow: Flow<List<PlaylistEntity>> = db.playlistDao().observePlaylists()
    val playlistRefsFlow: Flow<List<PlaylistTrackCrossRef>> = db.playlistDao().observeAllCrossRefs()
    val deckMetaFlow: Flow<ShuffleDeckMetaEntity?> = db.shuffleDeckDao().observeMeta(LIBRARY_POOL_KEY)
    val deckEntriesFlow: Flow<List<ShuffleDeckEntryEntity>> = db.shuffleDeckDao().observeEntries(LIBRARY_POOL_KEY)
    val recentEventsFlow: Flow<List<PlayEventEntity>> = db.playEventDao().observeRecent(4000)
    val eqProfilesFlow: Flow<List<EqProfileEntity>> = db.eqProfileDao().observeAll()
    val artistCacheFlow: Flow<List<ArtistCacheEntity>> = db.artistCacheDao().observeAll()
    val settingsFlow: Flow<AppSettings> = settingsStore.settings

    suspend fun scanLibrary(): Int {
        return scanner.scanLibrary(settingsStore.settings.value.minTrackDurationSec)
    }

    suspend fun importSingleMediaUri(
        uri: Uri,
        fallbackTitle: String? = null,
        fallbackArtist: String? = null,
        fallbackAlbum: String? = null,
        fallbackDurationMs: Long = 0L,
        fallbackFileName: String? = null,
        fallbackMimeType: String? = null,
        rawLrc: String? = null
    ): TrackEntity? {
        val imported = scanner.importSingleUri(
            uri = uri,
            fallbackTitle = fallbackTitle,
            fallbackArtist = fallbackArtist,
            fallbackAlbum = fallbackAlbum,
            fallbackDurationMs = fallbackDurationMs,
            fallbackFileName = fallbackFileName,
            fallbackMimeType = fallbackMimeType
        ) ?: return null
        if (!rawLrc.isNullOrBlank()) {
            db.trackDao().updateLyrics(imported.id, rawLrc)
            return imported.copy(embeddedLyrics = rawLrc)
        }
        return imported
    }

    suspend fun resolveLyricsRaw(track: TrackEntity): String? {
        return track.embeddedLyrics?.takeIf { it.isNotBlank() } ?: scanner.findSidecarLrc(track)
    }

    suspend fun forgiveTrackSkips(trackId: Long) {
        db.trackDao().resetTrackSkips(trackId)
        db.playEventDao().deleteSkipsForTrack(trackId)
    }

    suspend fun probePendingBatch(limit: Int = 50): Int = scanner.probePendingBatch(limit)

    suspend fun probeTrack(track: TrackEntity): FlacStreamInfo? = scanner.probeTrackDetails(track)

    suspend fun readStreamTags(track: TrackEntity): Map<String, String> = scanner.readStreamTags(track)

    /**
     * Loads lyrics from: (1) local .lrc sidecar, (2) Room embeddedLyrics cache,
     * (3) LRCLIB online API if enabled (caching result back to Room).
     */
    suspend fun loadLyrics(track: TrackEntity, allowOnline: Boolean = true, forceOnline: Boolean = false): List<LyricLine> {
        if (!forceOnline) {
            val sidecar = scanner.findSidecarLrc(track)
            if (!sidecar.isNullOrBlank()) {
                return LrcParser.parse(sidecar)
            }
            val embedded = track.embeddedLyrics
            if (!embedded.isNullOrBlank()) {
                return LrcParser.parse(embedded)
            }
        }
        if ((allowOnline && settingsStore.settings.value.autoFetchOnlineMetadata) || forceOnline) {
            val fetched = onlineClient.fetchLyrics(
                artist = track.artist,
                title = track.title,
                album = track.album,
                durationSec = (track.durationMs / 1000L).toInt()
            )
            if (!fetched.isNullOrBlank()) {
                db.trackDao().updateLyrics(track.id, fetched)
                return LrcParser.parse(fetched)
            }
        }
        return emptyList()
    }

    suspend fun fetchAndCacheArtistPhoto(artistName: String): String? {
        if (!settingsStore.settings.value.autoFetchOnlineMetadata) return null
        val now = System.currentTimeMillis()
        val cached = db.artistCacheDao().get(artistName)
        if (cached != null && (now - cached.fetchedAtMs) < ARTIST_CACHE_TTL_MS) {
            return cached.imageUrl
        }
        val url = onlineClient.fetchArtistPhotoUrl(artistName)
        db.artistCacheDao().upsert(
            ArtistCacheEntity(
                artistName = artistName,
                imageUrl = url,
                fetchedAtMs = now
            )
        )
        return url
    }

    suspend fun saveCustomLyrics(trackId: Long, rawLrc: String) {
        db.trackDao().updateLyrics(trackId, rawLrc)
    }

    suspend fun getOrExtractWaveform(track: TrackEntity): FloatArray =
        waveformExtractor.getOrExtract(track)

    suspend fun setFavorite(trackId: Long, favorite: Boolean) {
        db.trackDao().setFavorite(trackId, favorite)
    }

    suspend fun setTracksFavorite(trackIds: List<Long>, favorite: Boolean) {
        trackIds.distinct().chunked(500).forEach { chunk ->
            if (chunk.isNotEmpty()) {
                db.trackDao().setFavorites(chunk, favorite)
            }
        }
    }

    suspend fun addPlaylistToFavorites(playlistId: Long): Int {
        val ids = db.playlistDao().getTrackIdsForPlaylist(playlistId).distinct()
        if (ids.isNotEmpty()) {
            setTracksFavorite(ids, true)
        }
        return ids.size
    }

    suspend fun syncFavoritesNamedPlaylistsToLikes(): Int {
        val favPlaylists = db.playlistDao().getAllPlaylists().filter { isFavoritesPlaylistName(it.name) }
        if (favPlaylists.isEmpty()) return 0
        val ids = favPlaylists
            .flatMap { db.playlistDao().getTrackIdsForPlaylist(it.id) }
            .distinct()
        if (ids.isNotEmpty()) {
            setTracksFavorite(ids, true)
        }
        return ids.size
    }

    suspend fun setExcludedFromShuffle(trackId: Long, excluded: Boolean) {
        db.trackDao().setExcludedFromShuffle(trackId, excluded)
    }

    suspend fun recordListeningEvent(
        track: TrackEntity,
        startedAtMs: Long,
        playedMs: Long,
        wasSkipped: Boolean
    ) {
        if (playedMs < 2_000L && !wasSkipped) return
        val cal = Calendar.getInstance().apply { timeInMillis = startedAtMs }
        db.playEventDao().insert(
            PlayEventEntity(
                trackId = track.id,
                startedAtMs = startedAtMs,
                playedMs = playedMs,
                wasSkipped = wasSkipped,
                hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
                dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            )
        )
        if (wasSkipped) {
            db.trackDao().recordSkip(track.id, startedAtMs + playedMs)
        } else {
            db.trackDao().recordPlay(track.id, startedAtMs + playedMs)
        }
    }

    suspend fun dealNewDeck(
        poolKey: String = LIBRARY_POOL_KEY,
        mode: ShuffleMode = settingsStore.settings.value.shuffleMode,
        tracksOverride: List<TrackEntity>? = null,
        lastPlayedTrackId: Long? = null,
        chronicSkipTrackIds: Set<Long> = emptySet()
    ): Pair<ShuffleDeckMetaEntity, List<ShuffleDeckEntryEntity>> {
        val tracks = tracksOverride ?: db.trackDao().getAll()
        val prevMeta = db.shuffleDeckDao().getMeta(poolKey)
        val nextCycle = (prevMeta?.cycleNumber ?: 0) + 1
        val effectiveDemoteIds = if (settingsStore.settings.value.demoteChronicSkipsInWave) {
            chronicSkipTrackIds
        } else {
            emptySet()
        }
        val dealt = shuffleEngine.dealDeck(
            tracks = tracks,
            mode = mode,
            nowMs = System.currentTimeMillis(),
            lastPlayedTrackId = lastPlayedTrackId,
            cycleNumber = nextCycle,
            chronicSkipTrackIds = effectiveDemoteIds
        )
        val meta = ShuffleDeckMetaEntity(
            poolKey = poolKey,
            mode = dealt.mode.name,
            seedHex = dealt.seedHex,
            cursor = 0,
            cycleNumber = dealt.cycleNumber,
            totalSize = dealt.entries.size,
            consecutiveArtistClumps = dealt.consecutiveArtistClumps,
            updatedAtMs = System.currentTimeMillis()
        )
        val entries = dealt.entries.mapIndexed { idx, entry ->
            ShuffleDeckEntryEntity(
                poolKey = poolKey,
                position = idx,
                trackId = entry.trackId,
                reason = entry.reason
            )
        }
        db.shuffleDeckDao().saveDeck(meta, entries)
        return meta to entries
    }

    suspend fun getOrCreateDeck(
        mode: ShuffleMode = settingsStore.settings.value.shuffleMode
    ): Pair<ShuffleDeckMetaEntity, List<ShuffleDeckEntryEntity>> {
        val meta = db.shuffleDeckDao().getMeta(LIBRARY_POOL_KEY)
        val entries = db.shuffleDeckDao().getEntries(LIBRARY_POOL_KEY)
        if (meta != null && entries.isNotEmpty() && meta.mode == mode.name && meta.cursor < entries.size) {
            return meta to entries
        }
        return dealNewDeck(LIBRARY_POOL_KEY, mode)
    }

    suspend fun updateDeckCursor(cursor: Int, poolKey: String = LIBRARY_POOL_KEY) {
        db.shuffleDeckDao().updateCursor(poolKey, cursor.coerceAtLeast(0), System.currentTimeMillis())
    }

    suspend fun createPlaylist(name: String, initialTrackIds: List<Long> = emptyList()): Long {
        val id = db.playlistDao().insertPlaylist(PlaylistEntity(name = name.trim()))
        if (initialTrackIds.isNotEmpty()) {
            db.playlistDao().replacePlaylistTracks(id, initialTrackIds)
        }
        return id
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val nextPos = db.playlistDao().getNextPosition(playlistId)
        db.playlistDao().insertCrossRef(PlaylistTrackCrossRef(playlistId, nextPos, trackId))
    }

    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>) {
        val existing = db.playlistDao().getTrackIdsForPlaylist(playlistId).toHashSet()
        for (tid in trackIds.distinct()) {
            if (tid !in existing) {
                addTrackToPlaylist(playlistId, tid)
                existing += tid
            }
        }
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            db.playlistDao().renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        db.playlistDao().removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        db.playlistDao().deletePlaylist(playlistId)
    }

    suspend fun getEqProfile(deviceKey: String): EqProfileEntity? = db.eqProfileDao().get(deviceKey)

    suspend fun saveEqProfile(
        deviceKey: String,
        deviceLabel: String,
        enabled: Boolean,
        preampDb: Float,
        bands: List<Float>,
        presetName: String
    ) {
        db.eqProfileDao().upsert(
            EqProfileEntity(
                deviceKey = deviceKey,
                deviceLabel = deviceLabel,
                enabled = enabled,
                preampDb = preampDb,
                bandsJson = json.encodeToString(bands),
                presetName = presetName
            )
        )
    }

    fun decodeBands(bandsJson: String?): List<Float> {
        if (bandsJson.isNullOrBlank()) return List(10) { 0f }
        return runCatching { json.decodeFromString<List<Float>>(bandsJson) }
            .getOrDefault(List(10) { 0f })
            .let { if (it.size == 10) it else List(10) { 0f } }
    }

    fun buildSmartMixes(tracks: List<TrackEntity>, events: List<PlayEventEntity>): List<SmartMix> =
        smartMixEngine.buildMixes(tracks, events)

    fun computeAudioDna(tracks: List<TrackEntity>, events: List<PlayEventEntity>): AudioDnaReport =
        smartMixEngine.computeAudioDna(tracks, events)

    fun computeYearReview(
        tracks: List<TrackEntity>,
        events: List<PlayEventEntity>,
        year: Int = 2026
    ): YearReviewReport = smartMixEngine.computeYearReview(tracks, events, year = year)

    suspend fun exportBackupJson(): String = settingsStore.exportBackupJson(db)

    suspend fun importBackupJson(raw: String): Boolean = settingsStore.importBackupJson(raw, db)

    suspend fun resetAllStats() {
        db.playEventDao().deleteAll()
        db.trackDao().resetAllListeningStats()
    }

    /**
     * Batch-caches Deezer artist portraits and LRCLIB lyrics for offline smoothness.
     */
    suspend fun prefetchLibraryMetadata(
        tracks: List<TrackEntity>,
        onProgress: (done: Int, total: Int, label: String) -> Unit
    ) {
        val uniqueArtists = tracks.map { it.artist }.distinct()
        val missingLyrics = tracks.filter { it.embeddedLyrics.isNullOrBlank() }
        val total = uniqueArtists.size + missingLyrics.size
        var done = 0
        for (artist in uniqueArtists) {
            fetchAndCacheArtistPhoto(artist)
            done++
            onProgress(done, total, "Фото: $artist")
            kotlinx.coroutines.delay(90L)
        }
        for (track in missingLyrics) {
            loadLyrics(track, allowOnline = true, forceOnline = false)
            done++
            onProgress(done, total, "Текст: ${track.title}")
            kotlinx.coroutines.delay(140L)
        }
    }

    companion object {
        const val LIBRARY_POOL_KEY = "library_all"
        private const val ARTIST_CACHE_TTL_MS = 14L * 86_400_000L

        private val FAVORITES_PLAYLIST_NAMES = setOf(
            "favorites",
            "favorite",
            "favourites",
            "избранное",
            "мне нравится",
            "liked",
            "liked songs",
            "любимые",
            "любимое"
        )

        fun isFavoritesPlaylistName(name: String): Boolean {
            return name.trim('\uFEFF', ' ', '\t', '\n', '\r').lowercase() in FAVORITES_PLAYLIST_NAMES
        }

        data class FilteredLibrary(
            val visibleTracks: List<TrackEntity>,
            val generalTracks: List<TrackEntity>,
            val folderAlbums: Map<String, List<TrackEntity>>
        )

        fun filterLibrary(allTracks: List<TrackEntity>, settings: AppSettings): FilteredLibrary {
            val visible = allTracks.filterNot { it.folderPath in settings.excludedFolderPaths }
            val folderAlbums = visible
                .filter { it.folderPath in settings.folderAsAlbumPaths }
                .groupBy { it.folderPath }
            val general = visible.filterNot { it.folderPath in settings.folderAsAlbumPaths }
            return FilteredLibrary(
                visibleTracks = visible,
                generalTracks = general,
                folderAlbums = folderAlbums
            )
        }
    }
}
