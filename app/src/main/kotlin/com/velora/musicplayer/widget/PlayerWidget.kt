package com.velora.musicplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.velora.musicplayer.MainActivity
import com.velora.musicplayer.R
import com.velora.musicplayer.VeloraApplication
import com.velora.musicplayer.core.playback.PlayerState

/**
 * Basic home-screen controls: title/artist plus previous, play/pause and next. Actions go to the
 * same in-process [com.velora.musicplayer.core.playback.PlayerController] the app uses. The
 * widget has no artwork or queue view.
 */
class PlayerWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = (context.applicationContext as VeloraApplication).container.player.state.value
        ids.forEach { manager.updateAppWidget(it, build(context, state)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val player = (context.applicationContext as VeloraApplication).container.player
        when (intent.action) {
            ACTION_PLAY_PAUSE -> player.togglePlayPause()
            ACTION_NEXT -> player.next()
            ACTION_PREVIOUS -> player.previous()
        }
    }

    companion object {
        private const val ACTION_PLAY_PAUSE = "com.velora.musicplayer.widget.PLAY_PAUSE"
        private const val ACTION_NEXT = "com.velora.musicplayer.widget.NEXT"
        private const val ACTION_PREVIOUS = "com.velora.musicplayer.widget.PREVIOUS"

        /** Called by the app whenever playback state changes. */
        fun refresh(context: Context, state: PlayerState) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlayerWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(context, state)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun build(context: Context, state: PlayerState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_player)
            views.setTextViewText(
                R.id.widget_title,
                if (state.hasMedia) state.title else context.getString(com.velora.musicplayer.core.designsystem.R.string.widget_idle),
            )
            views.setTextViewText(R.id.widget_artist, if (state.hasMedia) state.artist else "")
            views.setImageViewResource(R.id.widget_play, if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
            views.setOnClickPendingIntent(R.id.widget_play, action(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, action(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, action(context, ACTION_PREVIOUS, 3))
            val open = PendingIntent.getActivity(
                context, 4, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            return views
        }

        private fun action(context: Context, action: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code, Intent(context, PlayerWidget::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
