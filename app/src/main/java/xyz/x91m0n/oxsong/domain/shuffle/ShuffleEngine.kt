package xyz.x91m0n.oxsong.domain.shuffle

import xyz.x91m0n.oxsong.data.db.TrackEntity
import java.security.SecureRandom
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

interface RandomSource {
    fun nextInt(bound: Int): Int
    fun nextDouble(): Double
    fun nextBytes(array: ByteArray)
}

class SecureRandomSource(
    private val rng: SecureRandom = SecureRandom()
) : RandomSource {
    override fun nextInt(bound: Int): Int = rng.nextInt(bound)
    override fun nextDouble(): Double = rng.nextDouble()
    override fun nextBytes(array: ByteArray) = rng.nextBytes(array)
}

/**
 * Transparent, auditable shuffle engine addressing hidden bias and clustering issues.
 * All four modes draw entropy from OS CSPRNG ([SecureRandom]) by default.
 */
class ShuffleEngine(
    private val random: RandomSource = SecureRandomSource()
) {
    fun dealDeck(
        tracks: List<TrackEntity>,
        mode: ShuffleMode,
        nowMs: Long = System.currentTimeMillis(),
        lastPlayedTrackId: Long? = null,
        cycleNumber: Int = 1,
        chronicSkipTrackIds: Set<Long> = emptySet()
    ): DealtDeck {
        val eligible = tracks.filterNot { it.isExcludedFromShuffle }.ifEmpty { tracks }
        if (eligible.isEmpty()) {
            return DealtDeck(
                mode = mode,
                seedHex = entropyFingerprint(),
                cycleNumber = cycleNumber,
                consecutiveArtistClumps = 0,
                entries = emptyList()
            )
        }

        // Favorites are always immune to chronic-skip demotion.
        val demoteIds = if (chronicSkipTrackIds.isEmpty()) {
            emptySet()
        } else {
            eligible
                .filter { it.id in chronicSkipTrackIds && !it.isFavorite }
                .map { it.id }
                .toSet()
        }

        val ordered: List<DealtTrack> = when (mode) {
            ShuffleMode.TRUE_CSPRNG_DECK -> dealTrueCsprngDeckWithDemotion(eligible, lastPlayedTrackId, demoteIds)
            ShuffleMode.ANTI_CLUMP_FAIR -> dealAntiClumpFairWithDemotion(eligible, lastPlayedTrackId, demoteIds)
            ShuffleMode.FORGOTTEN_GEMS -> dealForgottenGems(eligible, nowMs, lastPlayedTrackId, demoteIds)
            ShuffleMode.PURE_MEMORYLESS -> dealMemoryless(eligible, lastPlayedTrackId)
        }

        val byId = eligible.associateBy { it.id }
        val clumps = countConsecutiveArtistClumps(ordered.mapNotNull { byId[it.trackId] })

        return DealtDeck(
            mode = mode,
            seedHex = entropyFingerprint(),
            cycleNumber = cycleNumber,
            consecutiveArtistClumps = clumps,
            entries = ordered
        )
    }

    private fun dealTrueCsprngDeckWithDemotion(
        tracks: List<TrackEntity>,
        lastPlayedTrackId: Long?,
        demoteIds: Set<Long>
    ): List<DealtTrack> {
        if (demoteIds.isEmpty() || demoteIds.size >= tracks.size) {
            return dealTrueCsprngDeck(tracks, lastPlayedTrackId)
        }
        val mainPool = tracks.filterNot { it.id in demoteIds }
        val tailPool = tracks.filter { it.id in demoteIds }
        val mainDealt = dealTrueCsprngDeck(mainPool, lastPlayedTrackId)
        val tailDealt = dealTrueCsprngDeck(tailPool, null).map { it.copy(reason = "В хвост (скипы)") }
        return mainDealt + tailDealt
    }

    private fun dealAntiClumpFairWithDemotion(
        tracks: List<TrackEntity>,
        lastPlayedTrackId: Long?,
        demoteIds: Set<Long>
    ): List<DealtTrack> {
        if (demoteIds.isEmpty() || demoteIds.size >= tracks.size) {
            return dealAntiClumpFair(tracks, lastPlayedTrackId)
        }
        val mainPool = tracks.filterNot { it.id in demoteIds }
        val tailPool = tracks.filter { it.id in demoteIds }
        val mainDealt = dealAntiClumpFair(mainPool, lastPlayedTrackId)
        val tailDealt = dealAntiClumpFair(tailPool, null).map { it.copy(reason = "В хвост (скипы)") }
        return mainDealt + tailDealt
    }

    private fun dealTrueCsprngDeck(
        tracks: List<TrackEntity>,
        lastPlayedTrackId: Long?
    ): List<DealtTrack> {
        val list = tracks.toMutableList()
        fisherYates(list)
        if (list.size > 1 && lastPlayedTrackId != null && list.first().id == lastPlayedTrackId) {
            val swapIdx = 1 + random.nextInt(list.size - 1)
            val tmp = list[0]
            list[0] = list[swapIdx]
            list[swapIdx] = tmp
        }
        return list.mapIndexed { idx, track ->
            DealtTrack(trackId = track.id, reason = "#${idx + 1}")
        }
    }

    /**
     * Groups tracks by normalized primary artist, CSPRNG-shuffles within each artist,
     * places each artist's tracks evenly across [0, 1) with a random phase offset,
     * then runs a greedy non-adjacent swap pass to eliminate remaining boundary clumps.
     */
    private fun dealAntiClumpFair(
        tracks: List<TrackEntity>,
        lastPlayedTrackId: Long?
    ): List<DealtTrack> {
        val groups = tracks.groupBy { normalizePrimaryArtist(it.artist) }
        val keyed = ArrayList<Pair<Double, TrackEntity>>(tracks.size)
        for ((_, groupTracks) in groups) {
            val shuffled = groupTracks.toMutableList()
            fisherYates(shuffled)
            val m = shuffled.size
            val offset = random.nextDouble()
            for (i in shuffled.indices) {
                val jitter = (random.nextDouble() - 0.5) * (0.45 / m)
                val pos = (i.toDouble() / m + offset + jitter).mod(1.0)
                keyed += pos to shuffled[i]
            }
        }
        keyed.sortBy { it.first }
        val result = keyed.map { it.second }.toMutableList()

        // Greedy pass to break any remaining consecutive artist repeats
        for (i in 1 until result.size) {
            val prevArtist = normalizePrimaryArtist(result[i - 1].artist)
            if (normalizePrimaryArtist(result[i].artist) == prevArtist) {
                val candidateIdx = ((i + 1) until result.size).firstOrNull { j ->
                    val candidateArtist = normalizePrimaryArtist(result[j].artist)
                    candidateArtist != prevArtist &&
                        (j + 1 >= result.size || normalizePrimaryArtist(result[j + 1].artist) != prevArtist)
                }
                if (candidateIdx != null) {
                    val tmp = result[i]
                    result[i] = result[candidateIdx]
                    result[candidateIdx] = tmp
                }
            }
        }

        if (result.size > 1 && lastPlayedTrackId != null && result.first().id == lastPlayedTrackId) {
            val swapIdx = (1 until result.size).firstOrNull { idx ->
                result[idx].id != lastPlayedTrackId &&
                    (result.size <= 2 || normalizePrimaryArtist(result[idx].artist) != normalizePrimaryArtist(result[1].artist))
            } ?: (1 + random.nextInt(result.size - 1))
            val tmp = result[0]
            result[0] = result[swapIdx]
            result[swapIdx] = tmp
        }

        return result.mapIndexed { idx, track ->
            val count = groups[normalizePrimaryArtist(track.artist)]?.size ?: 1
            val reason = if (count > 1) "Разнесено · #${idx + 1}" else "#${idx + 1}"
            DealtTrack(trackId = track.id, reason = reason)
        }
    }

    /**
     * Efraimidis-Spirakis weighted sampling without replacement using CSPRNG.
     * Prioritizes tracks with fewer plays, longer time since last play, and lower skip rate.
     */
    private fun dealForgottenGems(
        tracks: List<TrackEntity>,
        nowMs: Long,
        lastPlayedTrackId: Long?,
        demoteIds: Set<Long> = emptySet()
    ): List<DealtTrack> {
        val weighted = tracks.map { track ->
            val daysSinceLast = if (track.lastPlayedAtMs <= 0L) {
                120.0
            } else {
                max(0.0, (nowMs - track.lastPlayedAtMs).toDouble() / MS_PER_DAY)
            }
            val chronicFactor = if (track.id in demoteIds) 2.5 else 1.0
            val weight = (1.0 + ln(1.0 + daysSinceLast)) /
                ((1.0 + track.playCount).pow(0.85) * (1.0 + 0.6 * track.skipRate) * chronicFactor)
            // Clamp u away from 0 to avoid ln(0)
            val u = random.nextDouble().coerceIn(1e-12, 1.0 - 1e-12)
            val key = ln(u) / weight.coerceAtLeast(1e-6)
            Triple(key, daysSinceLast.toInt(), track)
        }.sortedByDescending { it.first }
            .toMutableList()

        if (weighted.size > 1 && lastPlayedTrackId != null && weighted.first().third.id == lastPlayedTrackId) {
            val swapIdx = 1 + random.nextInt(weighted.size - 1)
            val tmp = weighted[0]
            weighted[0] = weighted[swapIdx]
            weighted[swapIdx] = tmp
        }

        return weighted.map { (_, daysSince, track) ->
            val reason = when {
                track.id in demoteIds -> "В хвост (скипы)"
                track.playCount == 0 -> "0 прослушиваний"
                track.lastPlayedAtMs <= 0L -> "Забытая полка"
                daysSince >= 7 -> "Не играл $daysSince дн."
                else -> "Редко звучал · ${track.playCount}x"
            }
            DealtTrack(trackId = track.id, reason = reason)
        }
    }

    /**
     * Independent uniform CSPRNG draws for a preview deck of size N (memoryless except
     * preventing exact back-to-back repeats when N > 1).
     */
    private fun dealMemoryless(
        tracks: List<TrackEntity>,
        lastPlayedTrackId: Long?
    ): List<DealtTrack> {
        val n = tracks.size
        val result = ArrayList<DealtTrack>(n)
        var prevId = lastPlayedTrackId
        repeat(n) {
            var picked = tracks[random.nextInt(n)]
            if (n > 1) {
                var guard = 0
                while (picked.id == prevId && guard++ < 8) {
                    picked = tracks[random.nextInt(n)]
                }
            }
            prevId = picked.id
            result += DealtTrack(trackId = picked.id, reason = "Случайный")
        }
        return result
    }

    fun countConsecutiveArtistClumps(ordered: List<TrackEntity>): Int {
        var clumps = 0
        for (i in 1 until ordered.size) {
            if (normalizePrimaryArtist(ordered[i].artist) == normalizePrimaryArtist(ordered[i - 1].artist)) {
                clumps++
            }
        }
        return clumps
    }

    fun entropyFingerprint(): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02X".format(it) }
        return "0x$hex"
    }

    private fun <T> fisherYates(list: MutableList<T>) {
        for (i in list.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            if (i != j) {
                val tmp = list[i]
                list[i] = list[j]
                list[j] = tmp
            }
        }
    }

    companion object {
        private const val MS_PER_DAY = 86_400_000.0

        fun normalizePrimaryArtist(artist: String): String {
            return artist
                .lowercase()
                .split(Regex("\\s*(?:&|,|feat\\.|ft\\.| x |×)\\s*"))
                .firstOrNull()
                ?.trim()
                .orEmpty()
                .ifBlank { "unknown" }
        }
    }
}
