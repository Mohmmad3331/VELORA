package com.velora.musicplayer.core.lyricsai

/** JNI bridge to whisper.cpp. [available] is false on devices the library was not built for. */
internal object WhisperNative {
    val available: Boolean = try {
        System.loadLibrary("velora_whisper")
        true
    } catch (_: Throwable) {
        false
    }

    external fun init(path: String): Long
    external fun free(handle: Long)
    external fun abort()

    /** Each entry is "startMs\u0001text". Null means failure or abort. */
    external fun transcribe(handle: Long, samples: FloatArray, language: String, threads: Int): Array<String>?
}
