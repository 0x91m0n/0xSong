package xyz.x91m0n.oxsong.domain.mixes

import xyz.x91m0n.oxsong.data.db.PlayEventEntity
import xyz.x91m0n.oxsong.data.db.TrackEntity
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleMode
import java.util.Calendar
import kotlin.math.abs

data class SmartMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val reason: String,
    val trackIds: List<Long>,
    val accentHex: Long,
    val badgeText: String
)

data class FormatShare(
    val label: String,
    val count: Int,
    val percent: Int,
    val sizeBytes: Long
)

data class ArtistStat(
    val artist: String,
    val playCount: Int,
    val trackCount: Int
)

data class SkipCandidate(
    val track: TrackEntity,
    val skipRatePercent: Int,
    val totalAttempts: Int,
    val earlySkipCount: Int = 0,
    val distinctSkipDays: Int = 0,
    val avgSkipPositionMs: Long = 0L,
    val isChronic: Boolean = false
)

data class AlbumStat(
    val album: String,
    val artist: String,
    val playCount: Int,
    val trackCount: Int,
    val coverTrack: TrackEntity?
)

data class YearReviewReport(
    val year: Int,
    val totalTracks: Int,
    val totalSizeBytes: Long,
    val totalListeningMs: Long,
    val totalPlays: Int,
    val totalSkips: Int,
    val overallSkipRatePercent: Int,
    val uniqueArtists: Int,
    val avgTrackDurationMs: Long,
    val losslessCount: Int,
    val losslessPercent: Int,
    val losslessSizeBytes: Long,
    val avgBitrateKbps: Int,
    val maxSampleRateHz: Int,
    val maxBitDepth: Int,
    val listeningStreakDays: Int,
    val favoritesCount: Int,
    val hourlyDistribution: List<Int>,
    val weekdayDistribution: List<Int>,
    val peakHour: Int,
    val peakWeekdayIndex: Int,
    val topArtists: List<ArtistStat>,
    val topTracks: List<TrackEntity>,
    val topAlbums: List<AlbumStat>,
    val personaTitle: String,
    val personaSubtitle: String
)

data class AudioDnaReport(
    val totalTracks: Int,
    val totalSizeBytes: Long,
    val avgBitrateKbps: Int,
    val losslessCount: Int,
    val losslessPercent: Int,
    val formatShares: List<FormatShare>,
    val totalListeningMs: Long,
    val totalPlays: Int,
    val listeningStreakDays: Int,
    val topArtists: List<ArtistStat>,
    val topTracks: List<TrackEntity>,
    val skipRadar: List<SkipCandidate>
)

class SmartMixEngine(
    private val shuffleEngine: ShuffleEngine = ShuffleEngine()
) {
    fun buildMixes(
        tracks: List<TrackEntity>,
        events: List<PlayEventEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<SmartMix> {
        if (tracks.isEmpty()) return emptyList()
        val byId = tracks.associateBy { it.id }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val isWeekend = cal.get(Calendar.DAY_OF_WEEK) in setOf(Calendar.SATURDAY, Calendar.SUNDAY)

        val rediscoverTracks = tracks
            .filter { it.playCount >= 2 && (nowMs - it.lastPlayedAtMs) >= 30L * MS_PER_DAY }
            .sortedByDescending { it.playCount }
            .ifEmpty {
                tracks.filter { it.playCount > 0 }.sortedBy { it.lastPlayedAtMs }.take(25)
            }

        val forgottenTracks = tracks.filter { it.playCount == 0 }
        val forgottenOrdered = shuffleEngine.dealDeck(
            tracks = forgottenTracks.ifEmpty { tracks },
            mode = ShuffleMode.FORGOTTEN_GEMS,
            nowMs = nowMs
        ).entries.map { it.trackId }.take(40)

        val flacTracks = tracks.filter { it.isLossless }
        val flacOrdered = shuffleEngine.dealDeck(
            tracks = flacTracks,
            mode = ShuffleMode.TRUE_CSPRNG_DECK,
            nowMs = nowMs
        ).entries.map { it.trackId }

        val momentEvents = events.filter { ev ->
            !ev.wasSkipped &&
                circularHourDiff(ev.hourOfDay, hour) <= 2 &&
                byId.containsKey(ev.trackId)
        }
        val momentIds = if (momentEvents.size >= 3) {
            momentEvents.groupingBy { it.trackId }.eachCount()
                .entries.sortedByDescending { it.value }
                .map { it.key }
                .take(30)
        } else {
            shuffleEngine.dealDeck(
                tracks = tracks,
                mode = ShuffleMode.ANTI_CLUMP_FAIR,
                nowMs = nowMs
            ).entries.map { it.trackId }.take(30)
        }

        val dayLabel = if (isWeekend) "Выходные" else "Будни"
        val partLabel = when (hour) {
            in 5..11 -> "Утро"
            in 12..17 -> "День"
            in 18..22 -> "Вечер"
            else -> "Ночь"
        }

        return buildList {
            add(
                SmartMix(
                    id = "rediscover",
                    title = "Заново",
                    subtitle = "Из вашего прошлого",
                    reason = if (rediscoverTracks.any { it.playCount >= 2 && (nowMs - it.lastPlayedAtMs) >= 30L * MS_PER_DAY }) {
                        "Треки, которые вы слушали ≥ 2 раз, но не включали больше 30 дней."
                    } else {
                        "Самые давно не звучавшие треки из вашей истории."
                    },
                    trackIds = rediscoverTracks.map { it.id },
                    accentHex = 0xFF1F484B,
                    badgeText = "> 30 дней назад"
                )
            )
            add(
                SmartMix(
                    id = "forgotten",
                    title = "Забытая полка",
                    subtitle = "${forgottenTracks.size} без прослушиваний",
                    reason = "Собрано через CSPRNG из треков с 0 прослушиваний (или давно забытых).",
                    trackIds = forgottenOrdered,
                    accentHex = 0xFF1B3A44,
                    badgeText = "${forgottenTracks.size} треков"
                )
            )
            if (flacOrdered.isNotEmpty()) {
                add(
                    SmartMix(
                        id = "lossless",
                        title = "Только FLAC",
                        subtitle = "${flacOrdered.size} Hi-Res треков",
                        reason = "Чистая lossless-выборка (FLAC / ALAC / WAV), перемешанная крипто-колодой.",
                        trackIds = flacOrdered,
                        accentHex = 0xFF5D4A11,
                        badgeText = "LOSSLESS"
                    )
                )
            }
            add(
                SmartMix(
                    id = "moment",
                    title = "$dayLabel $partLabel",
                    subtitle = "Подобрано на ${"%02d:00".format(hour)}",
                    reason = if (momentEvents.size >= 3) {
                        "На основе ${momentEvents.size} прослушиваний в это же время суток (±2 часа)."
                    } else {
                        "Пока мало истории для этого часа — использован честный анти-кластер."
                    },
                    trackIds = momentIds,
                    accentHex = 0xFF145158,
                    badgeText = "${"%02d:00".format(hour)}"
                )
            )
        }
    }

    fun computeAudioDna(
        tracks: List<TrackEntity>,
        events: List<PlayEventEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): AudioDnaReport {
        val totalTracks = tracks.size
        val totalSize = tracks.sumOf { it.sizeBytes }
        val bitrates = tracks.map { it.bitrateBps / 1000 }.filter { it > 0 }
        val avgBitrate = if (bitrates.isNotEmpty()) bitrates.average().toInt() else 0
        val losslessCount = tracks.count { it.isLossless }
        val losslessPercent = if (totalTracks > 0) (losslessCount * 100) / totalTracks else 0

        val shares = tracks.groupBy { formatBucket(it.codecLabel) }
            .entries
            .map { (bucket, list) ->
                FormatShare(
                    label = bucket,
                    count = list.size,
                    percent = if (totalTracks > 0) (list.size * 100) / totalTracks else 0,
                    sizeBytes = list.sumOf { it.sizeBytes }
                )
            }
            .sortedByDescending { it.count }

        val totalListeningMs = events.sumOf { it.playedMs }
        val totalPlays = tracks.sumOf { it.playCount }
        val streak = computeStreakDays(events, nowMs)

        val topArtists = xyz.x91m0n.oxsong.domain.artists.ArtistParser.groupTracksByArtist(tracks)
            .map { group ->
                ArtistStat(
                    artist = group.displayName,
                    playCount = group.tracks.sumOf { it.playCount },
                    trackCount = group.tracks.size
                )
            }
            .sortedWith(compareByDescending<ArtistStat> { it.playCount }.thenByDescending { it.trackCount })
            .take(5)

        val topTracks = tracks
            .filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(6)

        val earlySkipsByTrack = events
            .filter { it.wasSkipped && it.playedMs in 0..EARLY_SKIP_THRESHOLD_MS }
            .groupBy { it.trackId }

        val skipRadar = tracks
            .filter { !it.isExcludedFromShuffle }
            .mapNotNull { track ->
                val earlyList = earlySkipsByTrack[track.id].orEmpty()
                val earlyCount = earlyList.size
                val distinctDays = earlyList.map { it.startedAtMs / MS_PER_DAY }.distinct().size
                val avgSkipPos = if (earlyCount > 0) earlyList.sumOf { it.playedMs } / earlyCount else 0L
                val attempts = track.playCount + track.skipCount
                val isChronic = !track.isFavorite &&
                    earlyCount >= 3 &&
                    distinctDays >= 2 &&
                    track.skipRate >= 0.60
                val qualifies = isChronic ||
                    (!track.isFavorite && earlyCount >= 2) ||
                    (!track.isFavorite && attempts >= 3 && track.skipRate >= 0.60)
                if (qualifies) {
                    SkipCandidate(
                        track = track,
                        skipRatePercent = (track.skipRate * 100).toInt(),
                        totalAttempts = maxOf(attempts, earlyCount),
                        earlySkipCount = earlyCount,
                        distinctSkipDays = distinctDays,
                        avgSkipPositionMs = avgSkipPos,
                        isChronic = isChronic
                    )
                } else {
                    null
                }
            }
            .sortedWith(
                compareByDescending<SkipCandidate> { it.isChronic }
                    .thenByDescending { it.earlySkipCount }
                    .thenByDescending { it.skipRatePercent }
            )

        return AudioDnaReport(
            totalTracks = totalTracks,
            totalSizeBytes = totalSize,
            avgBitrateKbps = avgBitrate,
            losslessCount = losslessCount,
            losslessPercent = losslessPercent,
            formatShares = shares,
            totalListeningMs = totalListeningMs,
            totalPlays = totalPlays,
            listeningStreakDays = streak,
            topArtists = topArtists,
            topTracks = topTracks,
            skipRadar = skipRadar
        )
    }

    fun computeYearReview(
        tracks: List<TrackEntity>,
        events: List<PlayEventEntity>,
        year: Int = 2026,
        nowMs: Long = System.currentTimeMillis()
    ): YearReviewReport {
        val cal = Calendar.getInstance()
        val yearEvents = events.filter { ev ->
            cal.timeInMillis = ev.startedAtMs
            cal.get(Calendar.YEAR) == year
        }.ifEmpty { events }

        val totalTracks = tracks.size
        val totalSizeBytes = tracks.sumOf { it.sizeBytes }
        val totalListeningMs = yearEvents.sumOf { it.playedMs }
        val totalPlays = tracks.sumOf { it.playCount }
        val totalSkips = tracks.sumOf { it.skipCount }
        val totalAttempts = totalPlays + totalSkips
        val overallSkipRatePercent = if (totalAttempts > 0) (totalSkips * 100) / totalAttempts else 0

        val artistGroups = xyz.x91m0n.oxsong.domain.artists.ArtistParser.groupTracksByArtist(tracks)
        val uniqueArtists = artistGroups.size
        val avgTrackDurationMs = if (totalTracks > 0) tracks.sumOf { it.durationMs } / totalTracks else 0L

        val losslessTracks = tracks.filter { it.isLossless }
        val losslessCount = losslessTracks.size
        val losslessPercent = if (totalTracks > 0) (losslessCount * 100) / totalTracks else 0
        val losslessSizeBytes = losslessTracks.sumOf { it.sizeBytes }
        val bitrates = tracks.map { it.bitrateBps / 1000 }.filter { it > 0 }
        val avgBitrateKbps = if (bitrates.isNotEmpty()) bitrates.average().toInt() else 0
        val maxSampleRateHz = tracks.maxOfOrNull { it.sampleRateHz } ?: 0
        val maxBitDepth = tracks.maxOfOrNull { it.bitDepth } ?: 0
        val streak = computeStreakDays(yearEvents, nowMs)
        val favoritesCount = tracks.count { it.isFavorite }

        val hourly = IntArray(24)
        val weekday = IntArray(7) // 0=Пн .. 6=Вс
        for (ev in yearEvents) {
            if (!ev.wasSkipped) {
                if (ev.hourOfDay in 0..23) hourly[ev.hourOfDay]++
                val idx = ((ev.dayOfWeek - Calendar.MONDAY) + 7) % 7
                if (idx in 0..6) weekday[idx]++
            }
        }
        val peakHour = hourly.indices.maxByOrNull { hourly[it] } ?: 20
        val peakWeekdayIndex = weekday.indices.maxByOrNull { weekday[it] } ?: 4

        val topArtists = xyz.x91m0n.oxsong.domain.artists.ArtistParser.groupTracksByArtist(tracks)
            .map { group ->
                ArtistStat(
                    artist = group.displayName,
                    playCount = group.tracks.sumOf { it.playCount },
                    trackCount = group.tracks.size
                )
            }
            .sortedWith(compareByDescending<ArtistStat> { it.playCount }.thenByDescending { it.trackCount })
            .take(5)

        val topTracks = tracks
            .sortedWith(compareByDescending<TrackEntity> { it.playCount }.thenByDescending { it.isFavorite }.thenByDescending { it.lastPlayedAtMs })
            .take(5)

        val topAlbums = tracks
            .filter { it.album.isNotBlank() }
            .groupBy { it.album to it.artist }
            .entries
            .filter { it.value.size >= 2 || it.value.sumOf { t -> t.playCount } > 0 }
            .map { (key, list) ->
                AlbumStat(
                    album = key.first,
                    artist = key.second,
                    playCount = list.sumOf { it.playCount },
                    trackCount = list.size,
                    coverTrack = list.firstOrNull()
                )
            }
            .sortedWith(compareByDescending<AlbumStat> { it.playCount }.thenByDescending { it.trackCount })
            .take(5)

        val hasListening = yearEvents.any { !it.wasSkipped }
        val (personaTitle, personaSubtitle) = when {
            losslessPercent >= 65 && avgBitrateKbps >= 700 ->
                "Хранитель Lossless" to "$losslessPercent% коллекции в чистом FLAC / ALAC без потерь"
            hasListening && (peakHour >= 22 || peakHour <= 4) ->
                "Ночной меломан" to "Пик прослушиваний приходится на ${"%02d:00".format(peakHour)} — время для наушников"
            hasListening && peakHour in 5..10 ->
                "Утренняя волна" to "Музыка задаёт ритм дня с самого утра (${"%02d:00".format(peakHour)})"
            totalAttempts >= 15 && overallSkipRatePercent <= 12 ->
                "Слушаю целиком" to "Всего $overallSkipRatePercent% пропусков — уважаете каждый трек"
            uniqueArtists >= 40 ->
                "Охотник за звуком" to "В вашей библиотеке сразу $uniqueArtists разных исполнителей"
            else ->
                "В своём ритме" to "$totalTracks треков собраны вручную — никакой чужой ленты"
        }

        return YearReviewReport(
            year = year,
            totalTracks = totalTracks,
            totalSizeBytes = totalSizeBytes,
            totalListeningMs = totalListeningMs,
            totalPlays = totalPlays,
            totalSkips = totalSkips,
            overallSkipRatePercent = overallSkipRatePercent,
            uniqueArtists = uniqueArtists,
            avgTrackDurationMs = avgTrackDurationMs,
            losslessCount = losslessCount,
            losslessPercent = losslessPercent,
            losslessSizeBytes = losslessSizeBytes,
            avgBitrateKbps = avgBitrateKbps,
            maxSampleRateHz = maxSampleRateHz,
            maxBitDepth = maxBitDepth,
            listeningStreakDays = streak,
            favoritesCount = favoritesCount,
            hourlyDistribution = hourly.toList(),
            weekdayDistribution = weekday.toList(),
            peakHour = peakHour,
            peakWeekdayIndex = peakWeekdayIndex,
            topArtists = topArtists,
            topTracks = topTracks,
            topAlbums = topAlbums,
            personaTitle = personaTitle,
            personaSubtitle = personaSubtitle
        )
    }

    private fun computeStreakDays(events: List<PlayEventEntity>, nowMs: Long): Int {
        if (events.isEmpty()) return 0
        val daySet = events.map { it.startedAtMs / MS_PER_DAY }.toHashSet()
        var currentDay = nowMs / MS_PER_DAY
        if (currentDay !in daySet && (currentDay - 1) !in daySet) return 0
        if (currentDay !in daySet) currentDay -= 1
        var streak = 0
        while (currentDay in daySet) {
            streak++
            currentDay--
        }
        return streak
    }

    private fun formatBucket(codec: String): String = when (codec.uppercase()) {
        "FLAC", "ALAC", "WAV", "AIFF", "APE", "DSD" -> if (codec == "FLAC") "FLAC" else "WAV/ALAC"
        "MP3" -> "MP3"
        "OGG", "OPUS" -> "OGG/OPUS"
        "M4A", "AAC" -> "M4A/AAC"
        else -> codec.ifBlank { "OTHER" }
    }

    private fun circularHourDiff(a: Int, b: Int): Int {
        val diff = abs(a - b)
        return minOf(diff, 24 - diff)
    }

    companion object {
        private const val MS_PER_DAY = 86_400_000L
        const val EARLY_SKIP_THRESHOLD_MS = 15_000L

        /**
         * Vibe-aware filter: flags a track as chronically skipped ONLY when it was skipped
         * early (<= earlyThresholdMs) at least 3 times across at least 2 distinct calendar days,
         * has overall skipRate >= 60%, and is NOT favorited.
         */
        fun computeChronicSkipIds(
            tracks: List<TrackEntity>,
            events: List<PlayEventEntity>,
            earlyThresholdMs: Long = EARLY_SKIP_THRESHOLD_MS
        ): Set<Long> {
            val earlyByTrack = events
                .filter { it.wasSkipped && it.playedMs in 0..earlyThresholdMs }
                .groupBy { it.trackId }
            if (earlyByTrack.isEmpty()) return emptySet()

            return tracks
                .filter { track ->
                    if (track.isFavorite || track.isExcludedFromShuffle) return@filter false
                    val list = earlyByTrack[track.id].orEmpty()
                    if (list.size < 3) return@filter false
                    val distinctDays = list.map { it.startedAtMs / MS_PER_DAY }.distinct().size
                    distinctDays >= 2 && track.skipRate >= 0.60
                }
                .map { it.id }
                .toSet()
        }
    }
}
