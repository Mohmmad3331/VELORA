package com.velora.musicplayer.feature.lyrics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.velora.musicplayer.core.common.LrcParser
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.playback.PlayerController
import java.util.Locale

/** "mm:ss.xx", the time format of LRC tags. */
internal fun formatLrcTime(ms: Long): String {
    val t = ms.coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d.%02d", t / 60_000, t / 1000 % 60, t % 1000 / 10)
}

private val timeInput = Regex("""^\s*(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\s*$""")

/** Milliseconds for "mm:ss", "mm:ss.x", "mm:ss.xx" or "mm:ss.xxx"; null when it is not a valid time. */
internal fun parseLrcTime(s: String): Long? {
    val m = timeInput.find(s) ?: return null
    val frac = m.groupValues[3]
    val fracMs = when (frac.length) { 0 -> 0L; 1 -> frac.toLong() * 100; 2 -> frac.toLong() * 10; else -> frac.take(3).toLong() }
    return m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + fracMs
}

private class EditRow(val id: Long, time: String, text: String) {
    var time by mutableStateOf(time)
    var text by mutableStateOf(text)
}

private val metaLine = Regex("""^\[(?!offset:)[A-Za-z]+:.*]$""", RegexOption.IGNORE_CASE)

/**
 * Line-by-line lyrics editor: every line has its own time, which can be typed or set to the current playback
 * position, so synced lyrics stay in sync while their text is corrected.
 */
@Composable
internal fun LyricsEditorDialog(
    player: PlayerController,
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val position by player.position.collectAsStateWithLifecycle()
    val ids = remember { longArrayOf(0L) }
    val rows = remember {
        mutableStateListOf<EditRow>().also { list ->
            val parsed = LrcParser.parse(initialText)
            parsed.lines.forEach { list += EditRow(ids[0]++, if (parsed.synced) formatLrcTime(it.timeMs) else "", it.text) }
            if (list.isEmpty()) list += EditRow(ids[0]++, "", "")
        }
    }
    val meta = remember { initialText.lines().map { it.trim() }.filter { metaLine.matches(it) } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().imePadding(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lyrics_edit_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            stringResource(R.string.lyrics_editor_now, formatLrcTime(position)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
                    TextButton(onClick = { onSave(buildLrc(meta, rows.map { it.time to it.text })) }) { Text(stringResource(R.string.action_save)) }
                }
                Text(stringResource(R.string.lyrics_editor_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rows, key = { it.id }) { row ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(
                                value = row.time,
                                onValueChange = { row.time = it.take(10) },
                                singleLine = true,
                                isError = row.time.isNotBlank() && parseLrcTime(row.time) == null,
                                placeholder = { Text("00:00.00", fontFamily = FontFamily.Monospace, fontSize = 13.sp) },
                                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, textDirection = TextDirection.Ltr),
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                modifier = Modifier.width(112.dp),
                            )
                            IconButton(onClick = { row.time = formatLrcTime(position) }) {
                                Icon(Icons.Rounded.Schedule, stringResource(R.string.lyrics_editor_set_now), tint = MaterialTheme.colorScheme.primary)
                            }
                            OutlinedTextField(
                                value = row.text,
                                onValueChange = { row.text = it.take(500) },
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                            )
                            IconButton(onClick = { if (rows.size > 1) rows.remove(row) else { row.time = ""; row.text = "" } }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.lyrics_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { rows += EditRow(ids[0]++, "", "") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, null)
                    Text(stringResource(R.string.lyrics_editor_add), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

/**
 * Builds LRC from rows of (time, text). With at least one valid time the result is synced: a line without a time
 * takes the time of the line above it. With none it is plain text. Blank text rows are dropped.
 */
internal fun buildLrc(meta: List<String>, rows: List<Pair<String, String>>): String {
    val filled = rows.filter { it.second.isNotBlank() }
    val anyTimed = filled.any { parseLrcTime(it.first) != null }
    val body = if (!anyTimed) {
        filled.map { it.second.trim() }
    } else {
        var last = 0L
        filled.map { (time, text) ->
            val t = parseLrcTime(time) ?: last
            last = t
            "[${formatLrcTime(t)}]${text.trim()}"
        }
    }
    return (meta + body).joinToString("\n")
}
