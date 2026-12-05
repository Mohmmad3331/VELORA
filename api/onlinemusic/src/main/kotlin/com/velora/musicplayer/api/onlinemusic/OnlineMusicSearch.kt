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

/** An artist found online; [refs] maps source name to that source's artist id so one profile can merge several catalogues. */
data class OnlineArtist(val name: String, val imageUrl: String?, val refs: Map<String, String>)

/**
 * Free, key-less music search across several catalogues, queried in parallel:
 *  - Audius: independent artists, full-length streaming
 *  - Deezer: huge catalogue, 30-second previews
 *  - iTunes: huge catalogue, 30-second previews
 * Only the search text is sent. A source that fails never blocks the others.
 */
class OnlineMusicSearch(private val appName: String = "VELORA") {
    private companion object { val AUDIUS_HOSTS = listOf("https://api.audius.co", "https://discoveryprovider.audius.co") }


    suspend fun search(query: String, perSource: Int = 12): OnlineSearchResult = coroutineScope {
        val q = query.trim()
        val jobs = listOf(
            "Audius" to async(Dispatchers.IO) { runCatching { audius(q, perSource) } },
            "Deezer" to async(Dispatchers.IO) { runCatching { deezer(q, perSource) } },
            "iTunes" to async(Dispatchers.IO) { runCatching { itunes(q, perSource) } },
            "Archive" to async(Dispatchers.IO) { runCatching { archive(q) } },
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

    suspend fun searchArtists(query: String): List<OnlineArtist> = coroutineScope {
        val q = query.trim()
        val jobs = listOf(
            async(Dispatchers.IO) { runCatching { deezerArtists(q) } },
            async(Dispatchers.IO) { runCatching { audiusArtists(q) } },
            async(Dispatchers.IO) { runCatching { itunesArtists(q) } },
        )
        val byName = LinkedHashMap<String, OnlineArtist>()
        for (job in jobs) for (a in job.await().getOrDefault(emptyList())) {
            val k = a.name.lowercase().filter { it.isLetterOrDigit() }
            if (k.isEmpty()) continue
            val old = byName[k]
            byName[k] = if (old == null) a else old.copy(imageUrl = old.imageUrl ?: a.imageUrl, refs = old.refs + a.refs)
        }
        byName.values.toList().take(8)
    }

    /** Every song of [artist] from all linked catalogues, newest release first. Full-length sources win duplicates. */
    suspend fun artistTracks(artist: OnlineArtist): List<OnlineTrack> = coroutineScope {
        val jobs = artist.refs.map { (source, id) ->
            async(Dispatchers.IO) {
                runCatching {
                    when (source) {
                        "audius" -> audiusTracks(id)
                        "deezer" -> deezerTracks(id)
                        "itunes" -> itunesTracks(id)
                        else -> emptyList()
                    }
                }.getOrDefault(emptyList())
            }
        }
        val order = listOf("audius", "deezer", "itunes")
        val all = jobs.flatMap { it.await() }.sortedBy { order.indexOf(it.source) }
        val seen = HashSet<String>()
        // The key drops "(feat. …)"/"- remastered" style suffixes so a single and its album copy collapse to one row.
        all.filter { seen.add(titleKey(it)) }.sortedByDescending { it.releaseDate.ifBlank { "0000" } }
    }

    private fun titleKey(t: OnlineTrack) = t.title.lowercase().replace(Regex("[\\(\\[].*?[\\)\\]]"), "").replace(Regex("\\s-\\s.*"), "").filter { it.isLetterOrDigit() }

    private fun deezerArtists(q: String): List<OnlineArtist> {
        val arr = json(get("https://api.deezer.com/search/artist?q=${enc(q)}&limit=6")).optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            OnlineArtist(o.optString("name"), o.optString("picture_big").ifBlank { null }, mapOf("deezer" to o.optLong("id").toString()))
        }
    }

    private fun itunesArtists(q: String): List<OnlineArtist> {
        val arr = json(get("https://itunes.apple.com/search?term=${enc(q)}&media=music&entity=musicArtist&limit=6")).optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optLong("artistId", 0L)
            if (id == 0L) null else OnlineArtist(o.optString("artistName"), null, mapOf("itunes" to id.toString()))
        }
    }

    private fun audiusArtists(q: String): List<OnlineArtist> {
        val arr = audiusGet("/v1/users/search?query=${enc(q)}&limit=6").first.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            if (o.optInt("track_count", 1) <= 0) return@mapNotNull null
            val pic = o.optJSONObject("profile_picture")
            OnlineArtist(o.optString("name"), pic?.optString("480x480")?.ifBlank { null } ?: pic?.optString("150x150")?.ifBlank { null }, mapOf("audius" to o.optString("id")))
        }
    }

    private fun deezerTracks(artistId: String): List<OnlineTrack> {
        val albums = json(get("https://api.deezer.com/artist/$artistId/albums?limit=100")).optJSONArray("data") ?: return emptyList()
        val list = (0 until albums.length()).mapNotNull { albums.optJSONObject(it) }
            .sortedByDescending { it.optString("release_date") }.take(20)
        val out = ArrayList<OnlineTrack>()
        for (a in list) {
            val tracks = try { json(get("https://api.deezer.com/album/${a.optLong("id")}/tracks?limit=100")).optJSONArray("data") } catch (e: IOException) { null } ?: continue
            for (i in 0 until tracks.length()) {
                val o = tracks.optJSONObject(i) ?: continue
                val preview = o.optString("preview")
                if (preview.isBlank()) continue
                out += OnlineTrack(
                    "deezer", o.optLong("id").toString(), o.optString("title"), o.optJSONObject("artist")?.optString("name").orEmpty(),
                    a.optString("title"), o.optLong("duration", 30L) * 1000L, a.optString("cover_big").ifBlank { null }, preview, true,
                    a.optString("release_date").take(10),
                )
            }
        }
        return out
    }

    private fun itunesTracks(artistId: String): List<OnlineTrack> {
        val arr = json(get("https://itunes.apple.com/lookup?id=$artistId&entity=song&limit=200")).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<OnlineTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("wrapperType") != "track") continue
            val preview = o.optString("previewUrl")
            if (preview.isBlank()) continue
            out += OnlineTrack(
                "itunes", o.optLong("trackId").toString(), o.optString("trackName"), o.optString("artistName"), o.optString("collectionName"),
                o.optLong("trackTimeMillis", 30_000L), o.optString("artworkUrl100").ifBlank { null }?.replace("100x100bb", "400x400bb"), preview, true,
                o.optString("releaseDate").take(10),
            )
        }
        return out
    }

    private fun audiusTracks(userId: String): List<OnlineTrack> {
        val (root, host) = audiusGet("/v1/users/$userId/tracks?limit=100&sort=date")
        return parseAudiusTracks(root.optJSONArray("data"), host)
    }

    private fun audiusGet(path: String): Pair<JSONObject, String> {
        var last: IOException? = null
        val sep = if ('?' in path) "&" else "?"
        for (host in AUDIUS_HOSTS) {
            try { return json(get("$host$path${sep}app_name=${enc(appName)}")) to host } catch (e: IOException) { last = e }
        }
        throw last ?: IOException("Audius unavailable")
    }

    private fun parseAudiusTracks(arr: org.json.JSONArray?, host: String): List<OnlineTrack> {
        if (arr == null) return emptyList()
        val out = ArrayList<OnlineTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!o.optBoolean("is_streamable", true) || o.optBoolean("is_stream_gated", false) || o.optBoolean("is_unlisted", false)) continue
            val id = o.optString("id"); if (id.isBlank()) continue
            val art = o.optJSONObject("artwork")
            val dl = o.optJSONObject("download")
            // Offer saving only when the artist enabled downloads and it isn't follow/purchase gated.
            val downloadable = (o.optBoolean("is_downloadable", false) || dl?.optBoolean("is_downloadable", false) == true) &&
                dl?.optBoolean("requires_follow", false) != true && !o.optBoolean("is_download_gated", false)
            val date = (o.optString("release_date").ifBlank { o.optString("created_at") }).take(10)
            val stream = "$host/v1/tracks/$id/stream?app_name=${enc(appName)}"
            out += OnlineTrack(
                "audius", id, o.optString("title"), o.optJSONObject("user")?.optString("name").orEmpty(), "",
                o.optLong("duration", 0L) * 1000L,
                art?.optString("480x480")?.ifBlank { null } ?: art?.optString("150x150")?.ifBlank { null },
                stream, false, date, if (downloadable) "$host/v1/tracks/$id/download?app_name=${enc(appName)}" else null,
            )
        }
        return out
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

    // ---- Internet Archive (Creative Commons / public-domain audio, free to download) --------------

    private fun archive(q: String): List<OnlineTrack> {
        val clean = q.replace(Regex("[^\\p{L}\\p{N} ]"), " ").trim()
        if (clean.isBlank()) return emptyList()
        val query = "($clean) AND mediatype:audio AND (licenseurl:*creativecommons.org* OR licenseurl:*publicdomain*)"
        val url = "https://archive.org/advancedsearch.php?q=${enc(query)}&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=date&fl[]=licenseurl&rows=5&sort[]=downloads+desc&output=json"
        val docs = json(get(url)).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
        val out = ArrayList<OnlineTrack>()
        for (i in 0 until docs.length()) {
            val d = docs.optJSONObject(i) ?: continue
            val id = d.optString("identifier")
            if (id.isBlank() || d.optString("licenseurl").isBlank()) continue
            val files = try { json(get("https://archive.org/metadata/${enc(id)}")).optJSONArray("files") } catch (e: IOException) { null } ?: continue
            val itemTitle = d.optString("title")
            val creator = d.optString("creator")
            var taken = 0
            for (k in 0 until files.length()) {
                val f = files.optJSONObject(k) ?: continue
                val name = f.optString("name")
                if (!name.endsWith(".mp3", ignoreCase = true) || f.optString("source") == "derivative" && name.contains("_64kb", true)) continue
                val fileUrl = "https://archive.org/download/${enc(id)}/" + name.split('/').joinToString("/") { enc(it).replace("+", "%20") }
                val len = f.optString("length").toDoubleOrNull() ?: 0.0
                out += OnlineTrack(
                    "archive", "$id/$name", f.optString("title").ifBlank { name.substringBeforeLast('.') },
                    f.optString("creator").ifBlank { creator }, itemTitle,
                    (len * 1000).toLong(), "https://archive.org/services/img/${enc(id)}", fileUrl, false,
                    d.optString("date").take(10), fileUrl,
                )
                if (++taken >= 6) break
            }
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
