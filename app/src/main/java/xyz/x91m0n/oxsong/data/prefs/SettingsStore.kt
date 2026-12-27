package xyz.x91m0n.oxsong.data.prefs

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import xyz.x91m0n.oxsong.data.db.OxSongDatabase
import xyz.x91m0n.oxsong.data.db.PlaylistEntity
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode

@Serializable
enum class AppThemeId {
    NEW_YEAR_GARLAND,
    NEW_YEAR_MIDNIGHT,
    NEW_YEAR_HEARTH,
    FROST_DAWN,
    NOTHING_MONO,
    BRAUN_STUDIO,
    VINYL_AMBER,
    OLED_OBSIDIAN,
    CYBER_PHOSPHOR,
    KYOTO_INK
}

@Serializable
enum class SnowfallMode {
    AUTO,
    ON,
    OFF
}

@Serializable
enum class UiMode(val labelRu: String, val subtitleRu: String) {
    WAVE("Волна", "Гирлянда, настроение и полки"),
    MINIMAL("Минимализм", "Только музыка, без лишних кнопок"),
    STUDIO("Студия", "Акцент на FLAC, детали и очереди")
}

@Serializable
enum class ReplayGainMode { OFF, TRACK, ALBUM }

@Serializable
enum class PlayerOpenStyle(val labelRu: String, val subtitleRu: String) {
    SHEET_SPRING("Пружинная шторка", "Плавный подъём снизу + мягкий масштаб фона"),
    SHEET_IOS_EXPO("Шёлковая шторка", "Быстрый старт и бархатное торможение без отскока"),
    DEPTH_DECK("Глубина 3D", "Главный экран уходит вглубь, плеер наезжает сверху"),
    ZOOM_CENTER("Раскрытие из центра", "Мягкий зум от центра с растворением"),
    SHARED_COVER_FLIGHT("Перелёт обложки", "Обложка перелетает в плеер без сдвига фона"),
    MINIMAL_FADE("Чистое растворение", "Спокойный кроссфейд без движения"),
    INSTANT_SNAP("Мгновенный (0 мс)", "Открытие без анимации и задержки")
}

@Serializable
enum class CoverSwitchStyle(val labelRu: String, val subtitleRu: String) {
    CUBIC_GLIDE("Шёлковое скольжение", "Бархатная кривая Apple Expo"),
    SPRING_CAROUSEL("Физичная пружина", "Мягкая инерция без лишнего отскока"),
    DEPTH_STACK("Глубокий стек", "Соседние обложки уходят в глубину и тень"),
    COVER_FLOW_3D("3D Cover Flow", "Лёгкий объёмный поворот обложек при свайпе"),
    SCALE_CROSSFADE("Зум-кроссфейд", "Смена обложки на месте через мягкий зум"),
    VINYL_SNAP("Резкий щелчок", "Сверхбыстрая чёткая смена за 180 мс"),
    PLAYFUL_BOUNCE("Упругий отскок", "Живое пружинение при перелистывании")
}

@Serializable
enum class HomeSwipeStyle(val labelRu: String, val subtitleRu: String) {
    FULL_STAGE_PAGER("Карусель 1:1 по всему экрану", "Тянется пальцем из любой точки центра"),
    DRAG_TILT_CARD("Карточка с наклоном", "Обложка и текст следуют за пальцем с лёгким наклоном"),
    SILK_SLIDE("Плавный сдвиг", "Горизонтальное скольжение без наклона"),
    CROSSFADE_PULSE("Пульс-кроссфейд", "Свайп в любом месте с мягким дыханием обложки"),
    MAGNETIC_SNAP("Короткий щелчок", "Короткий свайп с быстрым переключением")
}

@Serializable
enum class ControlsAnimStyle(val labelRu: String, val subtitleRu: String) {
    SLIDE_MORPH("Скольжение + морфинг", "Текст скользит по направлению, Play/Pause меняет форму"),
    CLEAN_FADE("Чистый кроссфейд", "Спокойное растворение текста и иконок"),
    BOUNCY_TACTILE("Упругий отклик", "Выраженный тактильный отскок кнопок и сердца"),
    CRISP_MINIMAL("Строгий минимал", "Быстрые 100 мс переходы без морфинга")
}

@Serializable
data class AppSettings(
    val themeId: AppThemeId = AppThemeId.NEW_YEAR_MIDNIGHT,
    val uiMode: UiMode = UiMode.WAVE,
    val snowfallMode: SnowfallMode = SnowfallMode.AUTO,
    val useDynamicCoverAccent: Boolean = false,
    val accentColorHex: Long = 0xFFE5C48B,
    val crossfadeSec: Int = 0,
    val gaplessEnabled: Boolean = true,
    val replayGainMode: ReplayGainMode = ReplayGainMode.TRACK,
    val shuffleMode: ShuffleMode = ShuffleMode.TRUE_CSPRNG_DECK,
    val skipThresholdSec: Int = 25,
    val earlySkipThresholdSec: Int = 15,
    val demoteChronicSkipsInWave: Boolean = false,
    val showWaveformSeekbar: Boolean = false,
    val autoFetchOnlineMetadata: Boolean = true,
    val minTrackDurationSec: Int = 5,
    val excludedFolderPaths: Set<String> = emptySet(),
    val folderAsAlbumPaths: Set<String> = emptySet(),
    val devModeEnabled: Boolean = false,
    val playerOpenStyle: PlayerOpenStyle = PlayerOpenStyle.SHEET_SPRING,
    val coverSwitchStyle: CoverSwitchStyle = CoverSwitchStyle.CUBIC_GLIDE,
    val homeSwipeStyle: HomeSwipeStyle = HomeSwipeStyle.FULL_STAGE_PAGER,
    val controlsAnimStyle: ControlsAnimStyle = ControlsAnimStyle.SLIDE_MORPH,
    val animSpeedScale: Float = 1.0f,
    val promptCacheCompileOnLaunch: Boolean = false,
    val syncedFavoritesPlaylistToLikes: Boolean = false,
    val syncedFavoritesPlaylistVersion: Int = 0
)

@Serializable
data class BackupTrackMeta(
    val trackId: Long,
    val isFavorite: Boolean,
    val isExcludedFromShuffle: Boolean,
    val playCount: Int,
    val skipCount: Int,
    val lastPlayedAtMs: Long
)

@Serializable
data class BackupPlaylist(
    val name: String,
    val trackIds: List<Long>
)

@Serializable
data class OxSongBackup(
    val version: Int = 3,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val trackMeta: List<BackupTrackMeta>,
    val playlists: List<BackupPlaylist>
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("oxsong_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; coerceInputValues = true }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(updated)).apply()
    }

    suspend fun exportBackupJson(db: OxSongDatabase): String {
        val tracks = db.trackDao().getAll()
        val playlists = db.playlistDao().getAllPlaylists().map { pl ->
            BackupPlaylist(
                name = pl.name,
                trackIds = db.playlistDao().getTrackIdsForPlaylist(pl.id)
            )
        }
        val meta = tracks
            .filter { it.isFavorite || it.isExcludedFromShuffle || it.playCount > 0 || it.skipCount > 0 }
            .map {
                BackupTrackMeta(
                    trackId = it.id,
                    isFavorite = it.isFavorite,
                    isExcludedFromShuffle = it.isExcludedFromShuffle,
                    playCount = it.playCount,
                    skipCount = it.skipCount,
                    lastPlayedAtMs = it.lastPlayedAtMs
                )
            }
        return json.encodeToString(
            OxSongBackup(settings = _settings.value, trackMeta = meta, playlists = playlists)
        )
    }

    suspend fun importBackupJson(raw: String, db: OxSongDatabase): Boolean {
        return runCatching {
            val backup = json.decodeFromString<OxSongBackup>(raw)
            update { backup.settings }
            val trackDao = db.trackDao()
            backup.trackMeta.forEach { m ->
                trackDao.restoreUserMeta(
                    trackId = m.trackId,
                    fav = m.isFavorite,
                    excluded = m.isExcludedFromShuffle,
                    playCount = m.playCount,
                    skipCount = m.skipCount,
                    lastPlayed = m.lastPlayedAtMs
                )
            }
            val plDao = db.playlistDao()
            backup.playlists.forEach { pl ->
                val id = plDao.insertPlaylist(PlaylistEntity(name = pl.name))
                plDao.replacePlaylistTracks(id, pl.trackIds)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        private const val KEY_SETTINGS = "app_settings_json"
    }
}
