package com.velora.musicplayer.core.lyricsai

/** Multilingual ggml models published by the whisper.cpp project. */
enum class WhisperModel(val fileName: String, val approxMb: Int) {
    Base("ggml-base.bin", 148),
    Small("ggml-small.bin", 488);

    val url: String get() = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$fileName"
    val minBytes: Long get() = approxMb * 1_000_000L / 2
}
