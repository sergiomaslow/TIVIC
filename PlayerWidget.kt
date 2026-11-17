package mx.carrusel.sonoro

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.widget.RemoteViews

/** Widget de pantalla de inicio con título, artista y botones anterior, reproducir y siguiente. */
class PlayerWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(id, build(context))
        }
    }

    companion object {
        private const val PREFS = "widget"

        fun refresh(ctx: Context, title: String, artist: String, playing: Boolean) {
            val app = ctx.applicationContext
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("title", title)
                .putString("artist", artist)
                .putBoolean("playing", playing)
                .apply()
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, PlayerWidget::class.java))
            for (id in ids) {
                manager.updateAppWidget(id, build(app))
            }
        }

        private fun build(ctx: Context): RemoteViews {
            val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val playing = p.getBoolean("playing", false)
            val views = RemoteViews(ctx.packageName, R.layout.widget)
            views.setTextViewText(R.id.w_title, p.getString("title", "Carrusel Sonoro"))
            views.setTextViewText(R.id.w_artist, p.getString("artist", "Toca para abrir"))
            views.setImageViewResource(R.id.w_play, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
            views.setOnClickPendingIntent(R.id.w_prev, keyIntent(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS, 1))
            views.setOnClickPendingIntent(R.id.w_play, keyIntent(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, 2))
            views.setOnClickPendingIntent(R.id.w_next, keyIntent(ctx, KeyEvent.KEYCODE_MEDIA_NEXT, 3))

            val open = PendingIntent.getActivity(
                ctx,
                4,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.w_title, open)
            views.setOnClickPendingIntent(R.id.w_artist, open)
            return views
        }

        private fun keyIntent(ctx: Context, keyCode: Int, request: Int): PendingIntent {
            val intent = Intent(ctx, PlaybackService::class.java)
            intent.action = Intent.ACTION_MEDIA_BUTTON
            intent.putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            return PendingIntent.getForegroundService(
                ctx,
                request,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
