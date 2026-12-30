package com.velora.musicplayer.core.lyricsai

import org.json.JSONArray
import java.io.File

/** JNI bridge to tinyasr (Telegram's on-device speech recognition, GPL-3.0-or-later). */
internal object TinyAsrNative {
    val available: Boolean = try {
        System.loadLibrary("velora_tinyasr")
        true
    } catch (_: Throwable) {
        false
    }

    external fun load(asrPath: String, vadPath: String): Long
    external fun lastError(): String
    external fun free(handle: Long)
    external fun langs(handle: Long): String
    external fun setThreads(handle: Long, threads: Int)
    external fun pinBigCores(): Int
    external fun detect(lidPath: String, vadPath: String, samples: FloatArray, candidates: String): String
    external fun fileNew(handle: Long, lang: String, beam: Int): Long
    external fun fileSetContext(file: Long, title: ByteArray, description: ByteArray, caption: ByteArray)
    external fun filePush(file: Long, samples: FloatArray, offset: Int, count: Int)
    external fun fileNext(file: Long): ByteArray?
    external fun fileFinish(file: Long)
    external fun fileProgress(file: Long): Float
    external fun fileFree(file: Long)
}

/**
 * The files of the English + Persian pack from TelegramMessenger/TinyASR (all GPL-3.0-or-later, Silero VAD is MIT).
 * They are published gzipped; they are unpacked once while downloading.
 */
internal enum class TinyAsrFile(val remote: String, val local: String, val approxBytes: Long, val minBytes: Long) {
    Model("en-fa.tzf.gz", "en-fa.tzf", 30_100_000L, 10_000_000L),
    Vad("silero_vad.onnx.gz", "silero_vad.onnx", 1_940_000L, 500_000L),
    Lang("tinylid.bin.gz", "tinylid.bin", 3_880_000L, 500_000L);

    /** Hugging Face first, the project's GitHub repository as a fallback (some networks block one of them). */
    val urls: List<String>
        get() = listOf(
            "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/$remote",
            "https://github.com/dkaraush/tinyasr/raw/main/models/$remote",
        )

    companion object {
        val totalApproxBytes: Long = entries.sumOf { it.approxBytes }
    }
}

/** Text that guides recognition toward the right words: song title, artist and any lyrics we already have. */
internal class TinyContext(val title: String = "", val artist: String = "", val knownLyrics: String = "")

internal object TinyAsrEngine {
    private const val CHUNK = 16_000 * 3

    /** Wider than the library's default (4) for fewer wrong words; slower but fine for an offline job. */
    private const val BEAM = 8

    /** Picks the model's code for [requested] ("fa", "en" or "auto"); null if the language cannot be decided. */
    private fun pickLanguage(requested: String, modelLangs: List<String>, samples: FloatArray, dir: File): String? {
        fun match(code: String) = modelLangs.firstOrNull { it.equals(code, true) }
            ?: modelLangs.firstOrNull { it.startsWith("$code-", true) }
        if (requested != "auto") return match(requested) ?: modelLangs.firstOrNull()
        val lid = File(dir, TinyAsrFile.Lang.local)
        if (lid.length() > 0) {
            val found = TinyAsrNative.detect(
                lid.path, File(dir, TinyAsrFile.Vad.local).path, samples, modelLangs.joinToString(","),
            )
            if (found.isNotBlank()) return match(found) ?: found
        }
        return match("fa") ?: modelLangs.firstOrNull()
    }

    /**
     * Transcribes 16 kHz mono [samples]. Returns "startMs\u0001text" lines (the format [LyricsGenerator.toLrc]
     * takes), with the recognized words grouped into lyric lines, or null on failure / cancellation. Call it from a thread of its own: it pins that thread to the fast cores.
     */
    fun transcribe(
        dir: File,
        samples: FloatArray,
        language: String,
        context: TinyContext,
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit,
    ): Array<String>? {
        val handle = TinyAsrNative.load(File(dir, TinyAsrFile.Model.local).path, File(dir, TinyAsrFile.Vad.local).path)
        if (handle == 0L) return null
        try {
            val big = TinyAsrNative.pinBigCores()
            TinyAsrNative.setThreads(handle, if (big > 0) big.coerceAtMost(4) else 2)
            val modelLangs = TinyAsrNative.langs(handle).split(',').filter { it.isNotBlank() }
            val lang = pickLanguage(language, modelLangs, samples, dir) ?: return null
            if (isCancelled()) return null
            val file = TinyAsrNative.fileNew(handle, lang, BEAM)
            if (file == 0L) return null
            TinyAsrNative.fileSetContext(
                file,
                context.title.toByteArray(Charsets.UTF_8),
                context.artist.toByteArray(Charsets.UTF_8),
                context.knownLyrics.toByteArray(Charsets.UTF_8),
            )
            try {
                val out = ArrayList<TinyPiece>()
                fun drain() {
                    while (true) {
                        val bytes = TinyAsrNative.fileNext(file) ?: break
                        parse(String(bytes, Charsets.UTF_8), out)
                    }
                }
                var pos = 0
                while (pos < samples.size) {
                    if (isCancelled()) return null
                    val n = minOf(CHUNK, samples.size - pos)
                    TinyAsrNative.filePush(file, samples, pos, n)
                    pos += n
                    drain()
                    onProgress(pos.toFloat() / samples.size * 0.97f)
                }
                if (isCancelled()) return null
                TinyAsrNative.fileFinish(file)
                drain()
                onProgress(1f)
                return groupWordsIntoLines(out)
            } finally {
                TinyAsrNative.fileFree(file)
            }
        } finally {
            TinyAsrNative.free(handle)
        }
    }

    /** Pieces arrive as a JSON array of {"text","start","end"} with seconds (usually one word each). */
    private fun parse(json: String, out: MutableList<TinyPiece>) {
        val arr = try { JSONArray(json) } catch (_: Exception) { return }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text").trim()
            if (text.isEmpty()) continue
            val start = (o.optDouble("start", 0.0) * 1000).toLong().coerceAtLeast(0)
            val end = (o.optDouble("end", o.optDouble("start", 0.0)) * 1000).toLong().coerceAtLeast(start)
            out += TinyPiece(start, end, text)
        }
    }
}

/** One recognized piece (normally a word) with its time span in milliseconds. */
internal data class TinyPiece(val startMs: Long, val endMs: Long, val text: String)

/**
 * tinyasr returns words; lyrics need lines. A new line starts after a pause, after sentence-ending punctuation,
 * or when the line gets long. Each line takes the start time of its first word. Output is "startMs\u0001text".
 */
internal fun groupWordsIntoLines(
    pieces: List<TinyPiece>,
    pauseMs: Long = 700,
    maxWords: Int = 7,
    maxChars: Int = 42,
): Array<String> {
    val lines = ArrayList<String>()
    val enders = ".!?؟؛;…"
    var start = 0L
    var lastEnd = 0L
    val words = ArrayList<String>()
    var chars = 0
    fun flush() {
        if (words.isNotEmpty()) lines += "$start\u0001${words.joinToString(" ")}"
        words.clear()
        chars = 0
    }
    for (p in pieces) {
        if (words.isNotEmpty()) {
            val pause = p.startMs - lastEnd > pauseMs
            val long = words.size >= maxWords || chars + 1 + p.text.length > maxChars
            val sentenceEnd = words.last().trimEnd('"', '»', ')').lastOrNull()?.let { it in enders } == true
            if (pause || long || sentenceEnd) flush()
        }
        if (words.isEmpty()) start = p.startMs
        words += p.text
        chars += p.text.length + 1
        lastEnd = p.endMs
    }
    flush()
    return lines.toTypedArray()
}
