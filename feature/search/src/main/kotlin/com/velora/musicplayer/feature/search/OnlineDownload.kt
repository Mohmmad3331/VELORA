package com.velora.musicplayer.feature.search

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import com.velora.musicplayer.core.common.OnlineTrack

/** Saves a song to Music/VELORA through the system downloader. Only used for files the artist allows to be downloaded. */
@Suppress("DEPRECATION")
internal fun downloadOnlineTrack(context: Context, track: OnlineTrack, startedMessage: String, failedMessage: String) {
    val url = track.downloadUrl
    if (url == null) { Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show(); return }
    try {
        val name = "${track.artist} - ${track.title}".replace(Regex("[\\\\/:*?\"<>|]"), "_").take(120) + ".mp3"
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "VELORA/$name")
        request.allowScanningByMediaScanner()
        context.getSystemService(DownloadManager::class.java).enqueue(request)
        Toast.makeText(context, startedMessage, Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, failedMessage, Toast.LENGTH_SHORT).show()
    }
}
