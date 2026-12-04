package com.velora.musicplayer.api.lyrics

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class LrcLibHttpException(val code: Int) : IOException("LRCLIB HTTP $code")
class LrcLibRateLimitException(val retryAfterMs: Long) : IOException("LRCLIB rate limit")

/**
 * Small LRCLIB client on plain HttpURLConnection (the same stack the rest of VELORA uses, so no
 * extra HTTP library is pulled in). Public API, no key required: https://lrclib.net/docs
 *
 * Blocking: call from a background dispatcher only.
 */
class LrcLibApi(
    private val baseUrl: String = "https://lrclib.net",
    private val userAgent: String = "VELORA-MusicPlayer/1.0 (https://github.com/Mohmmad3331/VELORA)",
) : LyricsProvider {
    override val name: String = "LRCLIB"

    @Throws(IOException::class)
    override fun search(song: SongInfo): List<Lyrics> = searchLrcLib(song, includeAlbum = true).ifEmpty {
        if (song.albumName.isNullOrBlank()) emptyList() else searchLrcLib(song, includeAlbum = false)
    }

    @Throws(IOException::class)
    fun searchLrcLib(song: SongInfo, includeAlbum: Boolean = true): List<Lyrics> {
        val query = buildString {
            append("track_name=").append(enc(song.trackName))
            if (!LyricsMatcher.isUnknownArtist(song.artistName)) append("&artist_name=").append(enc(song.artistName))
            if (includeAlbum && !song.albumName.isNullOrBlank()) append("&album_name=").append(enc(song.albumName))
        }
        val conn = (URL("$baseUrl/api/search?$query").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", userAgent)
        }
        try {
            val code = conn.responseCode
            if (code == 429) {
                val seconds = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull() ?: 60L
                throw LrcLibRateLimitException(seconds.coerceIn(5L, 3_600L) * 1000L)
            }
            if (code !in 200..299) throw LrcLibHttpException(code)
            val body = conn.inputStream.use { readCapped(it, MAX_BODY_CHARS) }
            if (body.isBlank()) throw IOException("LRCLIB returned an empty response")
            val array = try { JSONArray(body) } catch (e: Exception) { throw IOException("LRCLIB returned malformed JSON", e) }
            return buildList {
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.let(::parse)?.let(::add)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun readCapped(stream: java.io.InputStream, maxChars: Int): String {
        val reader = stream.bufferedReader(Charsets.UTF_8)
        val out = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = reader.read(buf)
            if (n < 0) break
            out.append(buf, 0, n)
            if (out.length > maxChars) throw IOException("LRCLIB response too large")
        }
        return out.toString()
    }

    private fun parse(json: JSONObject): Lyrics? {
        val track = str(json, "trackName").orEmpty()
        val artist = str(json, "artistName").orEmpty()
        if (track.isBlank()) return null
        return Lyrics(
            id = if (json.has("id") && !json.isNull("id")) json.optLong("id") else null,
            trackName = track,
            artistName = artist,
            albumName = str(json, "albumName")?.takeIf { it.isNotBlank() },
            durationSeconds = if (json.has("duration") && !json.isNull("duration")) json.optDouble("duration") else null,
            plainLyrics = str(json, "plainLyrics")?.takeIf { it.isNotBlank() },
            syncedLyrics = str(json, "syncedLyrics")?.takeIf { it.isNotBlank() },
            instrumental = json.optBoolean("instrumental", false),
        )
    }

    /** org.json returns the string "null" for JSON null; treat it as missing. */
    private fun str(json: JSONObject, key: String): String? =
        if (!json.has(key) || json.isNull(key)) null else json.optString(key)

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val MAX_BODY_CHARS = 4_000_000
    }
}
