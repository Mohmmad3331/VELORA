package com.velora.musicplayer.core.lyricsai

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.velora.musicplayer.core.data.LyricsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.asCoroutineDispatcher
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream

enum class GenPhase { Idle, Downloading, Decoding, Transcribing, Done, Failed }
enum class GenError { Network, Decode, Engine, Empty, TooLong, Auth, RateLimit }

/** Which recognizer turns the song's audio into text. */
enum class SpeechEngine { Whisper, TinyAsr, Cloud }

data class GenState(
    val phase: GenPhase = GenPhase.Idle,
    val progress: Float = 0f,
    val trackId: Long? = null,
    val error: GenError? = null,
) {
    val busy: Boolean get() = phase == GenPhase.Downloading || phase == GenPhase.Decoding || phase == GenPhase.Transcribing
}

/**
 * Creates time-synced (LRC) lyrics from the song's own audio with Whisper running on the device.
 * Only the one-time model download uses the network. Results are saved through [LyricsRepository]
 * and can be edited like any other lyrics.
 */
class LyricsGenerator(
    private val context: Context,
    private val lyrics: LyricsRepository,
    cloud: Flow<CloudConfig?> = flowOf(null),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The user's own speech-to-text API key, if one was saved in Settings. */
    private val cloudConfig: StateFlow<CloudConfig?> = cloud.stateIn(scope, SharingStarted.Eagerly, null)
    val cloudReady: StateFlow<Boolean> = cloudConfig.map { it != null }.stateIn(scope, SharingStarted.Eagerly, false)
    private var job: Job? = null
    private val modelDir = File(context.filesDir, "whisper").apply { mkdirs() }
    private val tinyDir = File(context.filesDir, "tinyasr").apply { mkdirs() }

    private val _state = MutableStateFlow(GenState())
    val state: StateFlow<GenState> = _state.asStateFlow()

    private val _installed = MutableStateFlow(scanInstalled())
    val installed: StateFlow<Set<WhisperModel>> = _installed.asStateFlow()

    /** False on devices that are not 64-bit ARM. */
    val engineAvailable: Boolean get() = WhisperNative.available

    /** TinyASR needs its native library (64-bit ARM builds only). */
    val tinyAsrAvailable: Boolean get() = TinyAsrNative.available

    private fun tinyInstalledNow() = TinyAsrFile.entries.all { File(tinyDir, it.local).length() >= it.minBytes }
    private val _tinyInstalled = MutableStateFlow(tinyInstalledNow())
    val tinyAsrInstalled: StateFlow<Boolean> = _tinyInstalled.asStateFlow()

    fun deleteTinyAsr() {
        TinyAsrFile.entries.forEach { File(tinyDir, it.local).delete() }
        _tinyInstalled.value = tinyInstalledNow()
    }

    fun downloadTinyAsr() {
        if (_state.value.busy) return
        job = scope.launch {
            _state.value = GenState(GenPhase.Downloading)
            var doneBefore = 0L
            var ok = true
            try {
                for (f in TinyAsrFile.entries) {
                    if (File(tinyDir, f.local).length() >= f.minBytes) { doneBefore += f.approxBytes; continue }
                    val base = doneBefore
                    if (!downloadGz(f) { got -> _state.value = GenState(GenPhase.Downloading, ((base + got).toFloat() / TinyAsrFile.totalApproxBytes).coerceIn(0f, 1f)) }) { ok = false; break }
                    doneBefore += f.approxBytes
                }
            } catch (e: CancellationException) { throw e } catch (_: Exception) { ok = false }
            _tinyInstalled.value = tinyInstalledNow()
            _state.value = if (ok) GenState() else GenState(GenPhase.Failed, error = GenError.Network)
        }
    }

    /** Downloads one gzipped file from the first mirror that works and stores it unpacked. */
    private suspend fun downloadGz(f: TinyAsrFile, onBytes: (Long) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val target = File(tinyDir, f.local)
        val part = File(tinyDir, f.local + ".part")
        for (url in f.urls) {
            if (!isActive) break
            val conn = try { URL(url).openConnection() as HttpURLConnection } catch (_: Exception) { continue }
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = true
                if (conn.responseCode != 200) continue
                var got = 0L
                val counted = object : java.io.FilterInputStream(conn.inputStream) {
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        val n = super.read(b, off, len)
                        if (n > 0) { got += n; onBytes(got) }
                        return n
                    }
                }
                GZIPInputStream(counted, 64 * 1024).use { input ->
                    part.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (!isActive) return@withContext false
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                        }
                    }
                }
                if (part.length() < f.minBytes) { part.delete(); continue }
                target.delete()
                if (part.renameTo(target)) return@withContext true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                part.delete()
            } finally {
                conn.disconnect()
            }
        }
        part.delete()
        false
    }

    private fun file(m: WhisperModel) = File(modelDir, m.fileName)
    private fun scanInstalled() = WhisperModel.entries.filter { file(it).length() >= it.minBytes }.toSet()

    fun deleteModel(model: WhisperModel) {
        file(model).delete()
        _installed.value = scanInstalled()
    }

    fun dismiss() { if (!_state.value.busy) _state.value = GenState() }

    fun cancel() {
        WhisperNative.abort()
        job?.cancel()
        _state.value = GenState()
    }

    fun downloadModel(model: WhisperModel) {
        if (_state.value.busy) return
        job = scope.launch {
            _state.value = GenState(GenPhase.Downloading)
            val ok = try { download(model) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
            _installed.value = scanInstalled()
            _state.value = if (ok) GenState() else GenState(GenPhase.Failed, error = GenError.Network)
        }
    }

    private suspend fun download(model: WhisperModel): Boolean = withContext(Dispatchers.IO) {
        val target = file(model)
        val part = File(modelDir, model.fileName + ".part")
        val conn = URL(model.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            if (conn.responseCode != 200) return@withContext false
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: (model.approxMb * 1_000_000L)
            var done = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (!isActive) return@withContext false
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        _state.value = GenState(GenPhase.Downloading, (done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            if (part.length() < model.minBytes) { part.delete(); return@withContext false }
            target.delete()
            part.renameTo(target)
        } finally {
            conn.disconnect()
            if (!isActive) part.delete()
        }
    }

    /** [language] is a Whisper code such as "fa" or "en", or "auto". */
    fun generate(trackId: Long, model: WhisperModel, language: String, engine: SpeechEngine = SpeechEngine.Whisper) {
        if (_state.value.busy) return
        val cloudCfg = if (engine == SpeechEngine.Cloud) cloudConfig.value else null
        if (engine == SpeechEngine.Cloud && cloudCfg == null) { _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Auth); return }
        val tiny = engine == SpeechEngine.TinyAsr
        if (tiny && (!TinyAsrNative.available || !tinyInstalledNow())) { _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Engine); return }
        if (cloudCfg == null && !tiny && !WhisperNative.available) { _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Engine); return }
        job = scope.launch {
            try {
                _state.value = GenState(GenPhase.Decoding, trackId = trackId)
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, trackId)
                val samples = try {
                    AudioDecoder.decode(context, uri) { !isActive }
                } catch (_: AudioTooLongException) {
                    _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.TooLong); return@launch
                } catch (_: Exception) { null }
                if (samples == null || samples.isEmpty()) {
                    if (isActive) _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Decode)
                    return@launch
                }

                _state.value = GenState(GenPhase.Transcribing, trackId = trackId)
                val segments = if (cloudCfg != null) {
                    try {
                        withContext(Dispatchers.IO) {
                            CloudTranscriber.transcribe(cloudCfg, samples, language, { !isActive }) { }
                        }
                    } catch (e: CloudException) {
                        if (isActive) _state.value = GenState(GenPhase.Failed, trackId = trackId, error = e.error)
                        return@launch
                    }
                } else if (tiny) {
                    // A thread of its own: tinyasr pins the calling thread to the fast cores.
                    val executor = Executors.newSingleThreadExecutor()
                    val dispatcher = executor.asCoroutineDispatcher()
                    try {
                        withContext(dispatcher) {
                            TinyAsrEngine.transcribe(tinyDir, samples, language, { !isActive }) { p ->
                                _state.value = GenState(GenPhase.Transcribing, p, trackId)
                            }
                        }
                    } finally {
                        dispatcher.close()
                    }
                } else withContext(Dispatchers.Default) {
                    val handle = WhisperNative.init(file(model).absolutePath)
                    if (handle == 0L) return@withContext null
                    try {
                        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
                        WhisperNative.transcribe(handle, samples, language, threads)
                    } finally {
                        WhisperNative.free(handle)
                    }
                }
                if (!isActive) return@launch
                if (segments == null) { _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Engine); return@launch }

                val lrc = toLrc(segments)
                if (lrc.isBlank()) { _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Empty); return@launch }
                lyrics.save(trackId, lrc)
                _state.value = GenState(GenPhase.Done, trackId = trackId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _state.value = GenState(GenPhase.Failed, trackId = trackId, error = GenError.Engine)
            }
        }
    }

    companion object {
        private val noise = Regex("^[\\[(\\*♪ ].*[\\])\\*♪ ]$")

        /** Turns "startMs\u0001text" segments into LRC, dropping sound tags and runaway repeats. */
        internal fun toLrc(segments: Array<String>): String {
            val lines = ArrayList<String>()
            var last = ""
            var repeats = 0
            for (raw in segments) {
                val sep = raw.indexOf('\u0001')
                if (sep < 0) continue
                val ms = raw.substring(0, sep).toLongOrNull() ?: continue
                val text = raw.substring(sep + 1).trim()
                if (text.isEmpty() || noise.matches(text)) continue
                repeats = if (text == last) repeats + 1 else 0
                last = text
                if (repeats >= 2) continue
                val total = ms.coerceAtLeast(0)
                lines += String.format(Locale.US, "[%02d:%02d.%02d]%s", total / 60_000, total / 1000 % 60, total % 1000 / 10, text)
            }
            return lines.joinToString("\n")
        }
    }
}
