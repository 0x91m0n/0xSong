package xyz.x91m0n.oxsong.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import xyz.x91m0n.oxsong.domain.shuffle.ShuffleEngine
import java.util.concurrent.TimeUnit

/**
 * Fetches synced lyrics from LRCLIB and artist portraits from Deezer's public search API.
 * Strictly read-only, non-fatal (returns null on offline / timeout / missing match).
 */
class OnlineMetadataClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLyrics(
        artist: String,
        title: String,
        album: String,
        durationSec: Int
    ): String? = withContext(Dispatchers.IO) {
        val cleanArtist = primaryArtistDisplay(artist)
        val cleanTitle = cleanTrackTitle(title)
        if (cleanTitle.isBlank()) return@withContext null

        // 1. Exact LRCLIB /api/get
        runCatching {
            val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("artist_name", cleanArtist)
                .addQueryParameter("track_name", cleanTitle)
                .apply {
                    if (album.isNotBlank() && album != "Неизвестный альбом") {
                        addQueryParameter("album_name", album)
                    }
                    if (durationSec > 0) {
                        addQueryParameter("duration", durationSec.toString())
                    }
                }
                .build()
            val body = executeGet(url.toString())
            if (body != null) {
                parseLrclibObject(body)?.let { return@withContext it }
            }
        }

        // 2. Fallback LRCLIB /api/search
        runCatching {
            val q = "$cleanArtist $cleanTitle".trim()
            val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", q)
                .build()
            val body = executeGet(url.toString())
            if (body != null) {
                parseLrclibSearchArray(body)?.let { return@withContext it }
            }
        }

        null
    }

    suspend fun fetchArtistPhotoUrl(artistName: String): String? = withContext(Dispatchers.IO) {
        val cleanArtist = primaryArtistDisplay(artistName)
        if (cleanArtist.isBlank() || cleanArtist == "Неизвестный артист") return@withContext null
        runCatching {
            val url = "https://api.deezer.com/search/artist".toHttpUrl().newBuilder()
                .addQueryParameter("q", cleanArtist)
                .addQueryParameter("limit", "1")
                .build()
            val body = executeGet(url.toString()) ?: return@withContext null
            parseDeezerArtistPhoto(body)
        }.getOrNull()
    }

    private fun executeGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "0xSong/1.2 (Android Music Player)")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string()
        }
    }

    internal fun parseLrclibObject(rawJson: String): String? {
        return runCatching {
            val obj = json.parseToJsonElement(rawJson).jsonObject
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.takeIf {
                it.isNotBlank() && it != "null"
            }
            if (synced != null) return synced
            obj["plainLyrics"]?.jsonPrimitive?.content?.takeIf {
                it.isNotBlank() && it != "null"
            }
        }.getOrNull()
    }

    internal fun parseLrclibSearchArray(rawJson: String): String? {
        return runCatching {
            val arr = json.parseToJsonElement(rawJson).jsonArray
            if (arr.isEmpty()) return null
            // Prefer first result containing syncedLyrics
            for (el in arr) {
                val obj = el.jsonObject
                val synced = obj["syncedLyrics"]?.jsonPrimitive?.content?.takeIf {
                    it.isNotBlank() && it != "null"
                }
                if (synced != null) return synced
            }
            // Otherwise first plainLyrics
            for (el in arr) {
                val obj = el.jsonObject
                val plain = obj["plainLyrics"]?.jsonPrimitive?.content?.takeIf {
                    it.isNotBlank() && it != "null"
                }
                if (plain != null) return plain
            }
            null
        }.getOrNull()
    }

    internal fun parseDeezerArtistPhoto(rawJson: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val first = root["data"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
            val candidates = listOf("picture_big", "picture_xl", "picture_medium")
            for (key in candidates) {
                val url = first[key]?.jsonPrimitive?.content?.takeIf {
                    it.startsWith("https://") && !it.endsWith("/artist//") && !it.contains("/0/")
                }
                if (url != null) return url
            }
            null
        }.getOrNull()
    }

    companion object {
        fun primaryArtistDisplay(artist: String): String {
            return artist
                .split(Regex("\\s*(?:&|,|feat\\.|ft\\.| x |×)\\s*", RegexOption.IGNORE_CASE))
                .firstOrNull()
                ?.trim()
                .orEmpty()
                .ifBlank { ShuffleEngine.normalizePrimaryArtist(artist) }
        }

        fun cleanTrackTitle(title: String): String {
            return title
                .replace(Regex("\\s*[\\[(](?:prod\\.|feat\\.|ft\\.|official|audio|remaster|explicit).*?[\\])]", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifBlank { title.trim() }
        }
    }
}
