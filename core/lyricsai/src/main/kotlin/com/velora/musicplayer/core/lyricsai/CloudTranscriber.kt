package com.velora.musicplayer.core.lyricsai

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Connection settings for an OpenAI-compatible `/audio/transcriptions` endpoint. */
data class CloudConfig(val apiKey: String, val baseUrl: String, val model: String)

internal class CloudException(val error: GenError) : Exception()

/**
 * Speech-to-text through the user's own API key. No model download is needed; the song's audio
 * (16 kHz mono) is uploaded in chunks only when the user presses Generate.
 */
internal object CloudTranscriber {
    private const val RATE = 16_000
    private const val CHUNK_SECONDS = 8 * 60 // ~15 MB per request, below the common 25 MB limit

    /** Returns "startMs\u0001text" segments, the same format the on-device engine produces. */
    fun transcribe(
        cfg: CloudConfig,
        samples: FloatArray,
        language: String,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit,
    ): Array<String> {
        val out = ArrayList<String>()
        val chunk = RATE * CHUNK_SECONDS
        val parts = (samples.size + chunk - 1) / chunk
        for (i in 0 until parts) {
            if (isCancelled()) throw CloudException(GenError.Network)
            val from = i * chunk
            val to = minOf(samples.size, from + chunk)
            val offsetMs = from * 1000L / RATE
            val json = post(cfg, wav(samples, from, to), language)
            val segs = json.optJSONArray("segments")
            if (segs != null && segs.length() > 0) {
                for (k in 0 until segs.length()) {
                    val seg = segs.getJSONObject(k)
                    val ms = offsetMs + (seg.optDouble("start", 0.0) * 1000).toLong()
                    val text = seg.optString("text").trim()
                    if (text.isNotEmpty()) out += "$ms\u0001$text"
                }
            } else {
                val text = json.optString("text").trim()
                if (text.isNotEmpty()) out += "$offsetMs\u0001$text"
            }
            onProgress((i + 1f) / parts)
        }
        return out.toTypedArray()
    }

    private fun wav(s: FloatArray, from: Int, to: Int): ByteArray {
        val n = to - from
        val buf = ByteBuffer.allocate(44 + n * 2).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + n * 2).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(n * 2)
        for (i in from until to) buf.putShort((s[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        return buf.array()
    }

    private fun post(cfg: CloudConfig, audio: ByteArray, language: String): JSONObject {
        val boundary = "velora" + UUID.randomUUID().toString().replace("-", "")
        val body = ByteArrayOutputStream(audio.size + 1024)
        fun field(name: String, value: String) {
            body.write("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
        }
        field("model", cfg.model)
        field("response_format", "verbose_json")
        if (language != "auto") field("language", language)
        body.write("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"audio.wav\"\r\nContent-Type: audio/wav\r\n\r\n".toByteArray())
        body.write(audio)
        body.write("\r\n--$boundary--\r\n".toByteArray())
        val bytes = body.toByteArray()

        val conn = try {
            URL(cfg.baseUrl.trimEnd('/') + "/audio/transcriptions").openConnection() as HttpURLConnection
        } catch (_: Exception) { throw CloudException(GenError.Network) }
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.connectTimeout = 20_000
            conn.readTimeout = 240_000
            conn.setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
            conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            if (code == 401 || code == 403) throw CloudException(GenError.Auth)
            if (code == 429) throw CloudException(GenError.RateLimit)
            if (code !in 200..299) throw CloudException(GenError.Network)
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(text)
        } catch (e: CloudException) {
            throw e
        } catch (_: Exception) {
            throw CloudException(GenError.Network)
        } finally {
            conn.disconnect()
        }
    }
}
