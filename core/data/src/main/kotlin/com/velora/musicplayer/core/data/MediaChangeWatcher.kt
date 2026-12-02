package com.velora.musicplayer.core.data

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Triggers a debounced rescan when the device audio library changes (auto scan). */
class MediaChangeWatcher(
    context: Context,
    private val scope: CoroutineScope,
    private val onMediaChanged: () -> Unit,
) {
    private val resolver = context.applicationContext.contentResolver
    private var debounce: Job? = null
    private var started = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            debounce?.cancel()
            debounce = scope.launch {
                delay(2_000)
                onMediaChanged()
            }
        }
    }

    fun start() {
        if (started) return
        resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        started = true
    }

    fun stop() {
        if (!started) return
        resolver.unregisterContentObserver(observer)
        debounce?.cancel()
        started = false
    }
}
