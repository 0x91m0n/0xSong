package xyz.x91m0n.oxsong.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import xyz.x91m0n.oxsong.MainActivity
import xyz.x91m0n.oxsong.OxSongApp
import xyz.x91m0n.oxsong.R
import xyz.x91m0n.oxsong.playback.PlaybackUiState

class OxSongWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? OxSongApp
        val state = app?.playbackController?.state?.value ?: PlaybackUiState()
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, buildViews(context, state))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? OxSongApp ?: return
        val controller = app.playbackController
        when (intent.action) {
            ACTION_TOGGLE_PLAY -> controller.togglePlayPause()
            ACTION_NEXT -> controller.next()
            ACTION_PREV -> controller.previous()
        }
    }

    companion object {
        const val ACTION_TOGGLE_PLAY = "xyz.x91m0n.oxsong.widget.TOGGLE_PLAY"
        const val ACTION_NEXT = "xyz.x91m0n.oxsong.widget.NEXT"
        const val ACTION_PREV = "xyz.x91m0n.oxsong.widget.PREV"

        fun updateAll(context: Context, state: PlaybackUiState) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, OxSongWidgetProvider::class.java))
                if (ids.isEmpty()) return
                val views = buildViews(context, state)
                for (id in ids) {
                    manager.updateAppWidget(id, views)
                }
            }
        }

        private fun buildViews(context: Context, state: PlaybackUiState): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_oxsong)
            val track = state.currentTrack
            views.setTextViewText(R.id.widget_title, track?.title ?: "0xSong")
            views.setTextViewText(R.id.widget_artist, track?.artist ?: "Нажмите, чтобы открыть")
            views.setTextViewText(R.id.widget_play, if (state.isPlaying) "⏸" else "▶")

            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)
            views.setOnClickPendingIntent(R.id.widget_prev, actionIntent(context, ACTION_PREV, 1))
            views.setOnClickPendingIntent(R.id.widget_play, actionIntent(context, ACTION_TOGGLE_PLAY, 2))
            views.setOnClickPendingIntent(R.id.widget_next, actionIntent(context, ACTION_NEXT, 3))
            return views
        }

        private fun actionIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, OxSongWidgetProvider::class.java).setAction(action)
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
    }
}
