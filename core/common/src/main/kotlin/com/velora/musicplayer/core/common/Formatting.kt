package com.velora.musicplayer.core.common

import java.util.Locale

/** "m:ss" or "h:mm:ss", digits follow the default locale. */
fun formatDuration(ms: Long, locale: Locale = Locale.getDefault()): String {
    val totalSec = ms.coerceAtLeast(0) / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(locale, "%d:%02d:%02d", h, m, s)
    else String.format(locale, "%d:%02d", m, s)
}

enum class GreetingPeriod { Morning, Afternoon, Evening, Night }

fun greetingPeriod(hourOfDay: Int): GreetingPeriod = when (hourOfDay) {
    in 5..11 -> GreetingPeriod.Morning
    in 12..16 -> GreetingPeriod.Afternoon
    in 17..20 -> GreetingPeriod.Evening
    else -> GreetingPeriod.Night
}

/** Escapes LIKE wildcards so user input is matched literally (use with ESCAPE '\'). */
fun escapeLike(input: String): String =
    input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** Reads at most [max] bytes (InputStream.readNBytes needs API 33, so it is avoided). */
fun java.io.InputStream.readLimited(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (total < max) {
        val n = read(buffer, 0, minOf(buffer.size, max - total))
        if (n < 0) break
        out.write(buffer, 0, n)
        total += n
    }
    return out.toByteArray()
}
