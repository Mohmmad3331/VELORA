package com.velora.musicplayer.core.lyricsai

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder

internal class AudioTooLongException : Exception()

/** Decodes any supported audio file to 16 kHz mono float PCM, the input Whisper expects. */
internal object AudioDecoder {
    private const val TARGET_RATE = 16_000
    const val MAX_SECONDS = 15 * 60

    fun decode(context: Context, uri: Uri, isCancelled: () -> Boolean): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val trackIndex = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            val format = extractor.getTrackFormat(trackIndex)
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            codec = MediaCodec.createDecoderByType(mime).also {
                it.configure(format, null, null, 0)
                it.start()
            }

            var channels = format.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 2)
            var sourceRate = format.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44_100)
            val out = FloatBuilder(TARGET_RATE * 240)
            var ratio = sourceRate.toDouble() / TARGET_RATE
            var globalIndex = 0L
            var outCount = 0L
            var nextOut = 0.0
            var previous = 0f

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (isCancelled()) return null
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buf = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        channels = f.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channels)
                        sourceRate = f.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sourceRate)
                        ratio = sourceRate.toDouble() / TARGET_RATE
                    }
                    outIndex >= 0 -> {
                        val buf = codec.getOutputBuffer(outIndex)!!
                        val shorts = buf.order(ByteOrder.nativeOrder()).asShortBuffer()
                        val frames = shorts.remaining() / channels
                        for (f in 0 until frames) {
                            var sum = 0
                            for (c in 0 until channels) sum += shorts.get(f * channels + c).toInt()
                            val sample = sum / channels / 32768f
                            while (nextOut <= globalIndex) {
                                val frac = (nextOut - (globalIndex - 1)).toFloat()
                                out.add(previous + (sample - previous) * frac)
                                outCount++
                                nextOut = outCount * ratio
                            }
                            previous = sample
                            globalIndex++
                        }
                        if (out.size > TARGET_RATE * MAX_SECONDS) throw AudioTooLongException()
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            return out.toArray()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int =
        if (containsKey(key)) getInteger(key) else default

    private class FloatBuilder(initial: Int) {
        private var data = FloatArray(initial)
        var size = 0
            private set

        fun add(v: Float) {
            if (size == data.size) data = data.copyOf(data.size * 2)
            data[size++] = v
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }
}
