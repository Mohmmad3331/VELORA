package com.velora.musicplayer.api.lyrics

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** A lyrics source. Blocking; call from a background dispatcher. Network problems surface as IOException. */
interface LyricsProvider {
    val name: String
    @Throws(IOException::class)
    fun search(song: SongInfo): List<Lyrics>
}

internal object Http {
    const val BROWSER_UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String> = emptyMap(), maxChars: Int = 2_000_000): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", BROWSER_UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            val code = conn.responseCode
            if (code == 429) throw LrcLibRateLimitException(60_000L)
            if (code !in 200..299) throw IOException("HTTP $code")
            val reader = conn.inputStream.bufferedReader(Charsets.UTF_8)
            val out = StringBuilder()
            val buf = CharArray(8192)
            while (true) {
                val n = reader.read(buf)
                if (n < 0) break
                out.append(buf, 0, n)
                if (out.length > maxChars) throw IOException("response too large")
            }
            return out.toString()
        } finally {
            conn.disconnect()
        }
    }

    fun json(body: String): JSONObject = try { JSONObject(body) } catch (e: Exception) { throw IOException("malformed JSON", e) }
}

private fun looksSynced(lrc: String) = Regex("""\[\d{1,3}:\d{2}""").containsMatchIn(lrc)

private fun fromLrc(track: String, artist: String, album: String?, durationMs: Long?, id: Long?, lrc: String): Lyrics? {
    val text = lrc.trim()
    if (text.isBlank()) return null
    val synced = looksSynced(text)
    return Lyrics(
        id = id, trackName = track, artistName = artist, albumName = album?.takeIf { it.isNotBlank() },
        durationSeconds = durationMs?.let { it / 1000.0 },
        plainLyrics = if (synced) null else text,
        syncedLyrics = if (synced) text else null,
    )
}

/** NetEase Cloud Music: large catalogue, time-synced (LRC) lyrics, no key. */
class NeteaseProvider : LyricsProvider {
    override val name = "NetEase"
    private val headers = mapOf("Referer" to "https://music.163.com/", "Accept" to "application/json")

    override fun search(song: SongInfo): List<Lyrics> {
        val q = listOf(song.trackName, song.artistName.takeUnless { LyricsMatcher.isUnknownArtist(it) }.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
        val body = Http.get("https://music.163.com/api/search/get/web?csrf_token=&hlpretag=&hlposttag=&s=${Http.enc(q)}&type=1&offset=0&total=true&limit=6", headers)
        val songs = Http.json(body).optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
        val out = ArrayList<Lyrics>()
        for (i in 0 until minOf(songs.length(), 6)) {
            val s = songs.optJSONObject(i) ?: continue
            val id = s.optLong("id", -1).takeIf { it > 0 } ?: continue
            val title = s.optString("name")
            val artists = s.optJSONArray("artists")
            val artist = buildList { if (artists != null) for (k in 0 until artists.length()) artists.optJSONObject(k)?.optString("name")?.let(::add) }.joinToString(", ")
            val album = s.optJSONObject("album")?.optString("name")
            val dur = s.optLong("duration", 0).takeIf { it > 0 }
            val meta = Lyrics(null, title, artist, album, dur?.let { it / 1000.0 }, "x", null)
            // Only download lyrics for plausible candidates (keeps requests low).
            if (LyricsMatcher.score(song, meta) < LyricsMatcher.MIN_SCORE) continue
            val lyric = try {
                Http.json(Http.get("https://music.163.com/api/song/lyric?id=$id&lv=1&kv=1&tv=-1", headers)).optJSONObject("lrc")?.optString("lyric").orEmpty()
            } catch (e: IOException) { continue }
            fromLrc(title, artist, album, dur, id, lyric)?.let(out::add)
            if (out.any { it.isSynced }) break
        }
        return out
    }
}

/** Kugou: synced lyrics for a wide regional catalogue, no key. */
class KugouProvider : LyricsProvider {
    override val name = "Kugou"

    override fun search(song: SongInfo): List<Lyrics> {
        val kw = listOf(song.artistName.takeUnless { LyricsMatcher.isUnknownArtist(it) }.orEmpty(), song.trackName).filter { it.isNotBlank() }.joinToString(" - ")
        val dur = (song.durationSeconds ?: 0) * 1000
        val body = Http.get("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=${Http.enc(kw)}&duration=$dur&hash=")
        val cands = Http.json(body).optJSONArray("candidates") ?: return emptyList()
        val out = ArrayList<Lyrics>()
        for (i in 0 until minOf(cands.length(), 5)) {
            val c = cands.optJSONObject(i) ?: continue
            val id = c.optString("id"); val key = c.optString("accesskey")
            if (id.isBlank() || key.isBlank()) continue
            val title = c.optString("song"); val artist = c.optString("singer")
            val ms = c.optLong("duration", 0).takeIf { it > 0 }
            val meta = Lyrics(null, title, artist, null, ms?.let { it / 1000.0 }, "x", null)
            if (LyricsMatcher.score(song, meta) < LyricsMatcher.MIN_SCORE) continue
            val content = try {
                Http.json(Http.get("https://lyrics.kugou.com/download?ver=1&client=pc&id=${Http.enc(id)}&accesskey=${Http.enc(key)}&fmt=lrc&charset=utf8")).optString("content")
            } catch (e: IOException) { continue }
            if (content.isBlank()) continue
            val lrc = try { String(Base64.decode(content, Base64.DEFAULT), Charsets.UTF_8) } catch (e: IllegalArgumentException) { continue }
            fromLrc(title, artist, null, ms, null, lrc)?.let(out::add)
            if (out.any { it.isSynced }) break
        }
        return out
    }
}

/** lyrics.ovh: plain text only; last resort when nobody has a synced version. */
class LyricsOvhProvider : LyricsProvider {
    override val name = "lyrics.ovh"

    override fun search(song: SongInfo): List<Lyrics> {
        if (LyricsMatcher.isUnknownArtist(song.artistName)) return emptyList()
        val body = try {
            Http.get("https://api.lyrics.ovh/v1/${Http.enc(song.artistName)}/${Http.enc(song.trackName)}", mapOf("Accept" to "application/json"))
        } catch (e: IOException) {
            if (e.message?.startsWith("HTTP 404") == true) return emptyList() else throw e
        }
        val text = Http.json(body).optString("lyrics").trim()
        if (text.isBlank()) return emptyList()
        return listOf(Lyrics(null, song.trackName, song.artistName, song.albumName, song.durationSeconds?.toDouble(), text, null))
    }
}
