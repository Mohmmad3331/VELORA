package com.velora.musicplayer.core.common

data class LyricLine(val timeMs: Long, val text: String)
data class ParsedLyrics(val lines: List<LyricLine>, val synced: Boolean)

/** Parser for LRC ("[mm:ss.xx] text") lyrics; falls back to plain lines when there are no timestamps. */
object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""^\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)
    private val metaTag = Regex("""^\[[A-Za-z]+:.*]$""")

    fun parse(raw: String): ParsedLyrics {
        var offset = 0L
        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<LyricLine>()
        for (rawLine in raw.lineSequence()) {
            val line = rawLine.trim().removePrefix("﻿")
            if (line.isEmpty()) continue
            val offsetMatch = offsetTag.find(line)
            if (offsetMatch != null) {
                offset = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) {
                if (!metaTag.matches(line)) plain += LyricLine(0L, line)
                continue
            }
            val text = line.substring(matches.last().range.last + 1).trim()
            for (m in matches) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val fracMs = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
                timed += LyricLine((min * 60_000 + sec * 1000 + fracMs - offset).coerceAtLeast(0L), text)
            }
        }
        return if (timed.isNotEmpty()) ParsedLyrics(timed.sortedBy { it.timeMs }, true) else ParsedLyrics(plain, false)
    }

    /** Index of the line being sung at [positionMs] (+ user offset), or -1 before the first line. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var result = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) { result = mid; lo = mid + 1 } else hi = mid - 1
        }
        return result
    }
}
