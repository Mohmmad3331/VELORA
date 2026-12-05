package com.velora.musicplayer.api.onlinemusic

import com.velora.musicplayer.core.common.OnlineTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

data class OnlineSearchResult(val tracks: List<OnlineTrack>, val failedSources: List<String>, val offline: Boolean)

/**
 * Free, key-less music search across several catalogues, queried in parallel:
 *  - Audius: independent artists, full-length streaming
 *  - Deezer: huge catalogue, 30-second previews
 *  - iTunes: huge catalogue, 30-second previews
 * Only the search text is sent. A source that fails never blocks the others.
 */
class OnlineMusicSearch(private val appName: String = "VELORA") {

    suspend fun search(query: String, perSource: Int = 12): OnlineSearchResult = coroutineScope {
        val q = query.trim()
        val jobs = listOf(
            "Audius" to async(Dispatchers.IO) { runCatching { audius(q, perSource) } },
            "Deezer" to async(Dispatchers.IO) { runCatching { deezer(q, perSource) } },
            "iTunes" to async(Dispatchers.IO) { runCatching { itunes(q, perSource) } },
        )
        val lists = ArrayList<List<OnlineTrack>>()
        val failed = ArrayList<String>()
        var offline = 0
        for ((name, job) in jobs) {
            val r = job.await()
            r.onSuccess { lists += it }.onFailure {
                failed += name
                if (it is UnknownHostException) offline++
            }
        }
        // Dedupe by title+artist keeping the first (full-length sources are listed first), then interleave for variety.
        val seen = HashSet<String>()
        val deduped = lists.map { list -> list.filter { seen.add(key(it)) } }
        val merged = ArrayList<OnlineTrack>()
        var i = 0
        while (deduped.any { i < it.size }) {
            deduped.forEach { if (i < it.size) merged += it[i] }
            i++
        }
        OnlineSearchResult(merged, failed, offline == jobs.size)
    }

    private fun key(t: OnlineTrack) = (t.title + "|" + t.artist).lowercase().filter { it.isLetterOrDigit() }

    // ---- Audius ------------------------------------------------------------------------------

    private fun audius(q: String, limit: Int): List<OnlineTrack> {
        var last: IOException? = null
        for (host in listOf("https://api.audius.co", "https://discoveryprovider.audius.co")) {
            try {
                val body = get("$host/v1/tracks/search?query=${enc(q)}&limit=$limit&app_name=${enc(appName)}")
                val arr = json(body).optJSONArray("data") ?: return emptyList()
                val out = ArrayList<OnlineTrack>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    if (!o.optBoolean("is_streamable", true) || o.optBoolean("is_stream_gated", false) || o.optBoolean("is_unlisted", false)) continue
                    val id = o.optString("id"); if (id.isBlank()) continue
                    val art = o.optJSONObject("artwork")
                    out += OnlineTrack(
                        source = "audius", sourceId = id,
                        title = o.optString("title"), artist = o.optJSONObject("user")?.optString("name").orEmpty(), album = "",
                        durationMs = o.optLong("duration", 0L) * 1000L,
                        artworkUrl = art?.optString("480x480")?.ifBlank { null } ?: art?.optString("150x150")?.ifBlank { null },
                        streamUrl = "$host/v1/tracks/$id/stream?app_name=${enc(appName)}",
                        isPreview = false,
                    )
                }
                return out
            } catch (e: IOException) {
                last = e
            }
        }
        throw last ?: IOException("Audius unavailable")
    }

    // ---- Deezer ------------------------------------------------------------------------------

    private fun deezer(q: String, limit: Int): List<OnlineTrack> {
        val root = json(get("https://api.deezer.com/search?q=${enc(q)}&limit=$limit"))
        if (root.has("error")) throw IOException("Deezer error")
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<OnlineTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val preview = o.optString("preview"); if (preview.isBlank()) continue
            val album = o.optJSONObject("album")
            out += OnlineTrack(
                source = "deezer", sourceId = o.optLong("id").toString(),
                title = o.optString("title"), artist = o.optJSONObject("artist")?.optString("name").orEmpty(),
                album = album?.optString("title").orEmpty(),
                durationMs = o.optLong("duration", 30L) * 1000L,
                artworkUrl = album?.optString("cover_big")?.ifBlank { null } ?: album?.optString("cover_medium")?.ifBlank { null },
                streamUrl = preview, isPreview = true,
            )
        }
        return out
    }

    // ---- iTunes ------------------------------------------------------------------------------

    private fun itunes(q: String, limit: Int): List<OnlineTrack> {
        val arr = json(get("https://itunes.apple.com/search?term=${enc(q)}&media=music&entity=song&limit=$limit")).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<OnlineTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val preview = o.optString("previewUrl"); if (preview.isBlank()) continue
            out += OnlineTrack(
                source = "itunes", sourceId = o.optLong("trackId").toString(),
                title = o.optString("trackName"), artist = o.optString("artistName"), album = o.optString("collectionName"),
                durationMs = o.optLong("trackTimeMillis", 30_000L),
                artworkUrl = o.optString("artworkUrl100").ifBlank { null }?.replace("100x100bb", "400x400bb"),
                streamUrl = preview, isPreview = true,
            )
        }
        return out
    }

    // ---- HTTP --------------------------------------------------------------------------------

    private fun enc(v: String) = URLEncoder.encode(v, "UTF-8")

    private fun json(body: String): JSONObject = try { JSONObject(body) } catch (e: Exception) { throw IOException("malformed JSON", e) }

    private fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("User-Agent", "VELORA/1.0 (Android music player)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) throw IOException("HTTP ${conn.responseCode}")
            val reader = conn.inputStream.bufferedReader(Charsets.UTF_8)
            val sb = StringBuilder(); val buf = CharArray(8192)
            while (true) {
                val n = reader.read(buf); if (n < 0) break
                sb.append(buf, 0, n); if (sb.length > 1_500_000) throw IOException("response too large")
            }
            return sb.toString()
        } finally {
            conn.disconnect()
        }
    }
}
