package com.jinatra.cuelist.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.jinatra.cuelist.MainActivity
import com.jinatra.cuelist.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * The home-screen widget.
 *
 * Written with [RemoteViews] rather than Glance: the whole thing is one figure and three lines,
 * and a Compose runtime on the home screen for that would be a megabyte and a new set of
 * theming rules for no gain. What it costs instead is that the colours have to be applied by
 * hand, which is the loop below.
 *
 * It follows the app's accent and its light-or-dark choice. A widget that ignored both would be
 * the one surface in CueList that did.
 */
class RoadWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // The library is a suspending read from DataStore and onUpdate cannot wait, so the
        // work is launched and the widget is filled in when the read lands. Android keeps the
        // process alive long enough for this; if it does not, the next update draws it.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val store = CueStore(context)
            val library = store.library.first()
            val settings = store.settings.first()
            val view = WidgetView.of(library, LocalDate.now())
            ids.forEach { id -> manager.updateAppWidget(id, build(context, view, settings)) }
        }
    }

    private fun build(context: Context, view: WidgetView.View, settings: Settings): RemoteViews {
        // "Follow the phone" has to be honoured here too, or the widget would be the one
        // surface that stayed dark when the phone went light.
        val dark = if (settings.followSystem) {
            val mode = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK
            mode == Configuration.UI_MODE_NIGHT_YES
        } else {
            settings.dark
        }
        val ink = if (dark) 0xFFF4F4F6.toInt() else 0xFF131316.toInt()
        val dim = if (dark) 0xFF9A9AA4.toInt() else 0xFF5C5C66.toInt()
        val accent = settings.accent.accent(dark).toArgb()

        val r = RemoteViews(context.packageName, R.layout.widget_road)
        r.setInt(
            R.id.widget_root, "setBackgroundResource",
            if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light,
        )

        r.setTextViewText(R.id.widget_head, view.headline)
        r.setTextColor(R.id.widget_head, accent)
        r.setViewVisibility(
            R.id.widget_head,
            if (view.headline.isEmpty()) View.GONE else View.VISIBLE,
        )
        r.setTextViewText(R.id.widget_sub, view.sub)
        r.setTextColor(R.id.widget_sub, dim)

        r.setViewVisibility(R.id.widget_empty, if (view.isEmpty) View.VISIBLE else View.GONE)
        if (view.isEmpty) {
            r.setTextViewText(
                R.id.widget_empty,
                "Nothing on your list is out or dated. Open CueList to add something.",
            )
            r.setTextColor(R.id.widget_empty, dim)
        }

        val rows = listOf(
            Triple(R.id.widget_row1, R.id.widget_name1, R.id.widget_what1),
            Triple(R.id.widget_row2, R.id.widget_name2, R.id.widget_what2),
            Triple(R.id.widget_row3, R.id.widget_name3, R.id.widget_what3),
        )
        rows.forEachIndexed { i, (row, name, what) ->
            val line = view.lines.getOrNull(i)
            if (line == null) {
                r.setViewVisibility(row, View.GONE)
            } else {
                r.setViewVisibility(row, View.VISIBLE)
                r.setTextViewText(name, line.name)
                r.setTextColor(name, ink)
                r.setTextViewText(what, line.what)
                r.setTextColor(what, dim)
                // Each line opens its own title rather than just the app: tapping the name of
                // the thing you want is the whole reason to look at a widget instead of the
                // launcher icon beside it.
                r.setOnClickPendingIntent(row, open(context, line.titleId))
            }
        }
        r.setOnClickPendingIntent(R.id.widget_root, open(context, null))
        return r
    }

    private fun open(context: Context, titleId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (titleId != null) putExtra(EXTRA_TITLE, titleId)
            // Without a distinct action every row would reuse the same PendingIntent and the
            // last extras written would win for all of them.
            action = "$ACTION_OPEN:${titleId.orEmpty()}"
        }
        return PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val EXTRA_TITLE = "com.jinatra.cuelist.OPEN_TITLE"
        private const val ACTION_OPEN = "com.jinatra.cuelist.OPEN"

        /**
         * Redraw every placed widget. Called after any change to the library, because a widget
         * showing last night's count is worse than no widget.
         */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, RoadWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, RoadWidget::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                },
            )
        }
    }
}
