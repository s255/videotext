package de.st3f1n.videotext

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class TodoWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateWidgets(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle,
    ) {
        manager.updateAppWidget(id, render(context, newOptions))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DELETE) {
            val id = intent.getStringExtra(EXTRA_ID) ?: return
            TodoStore.delete(context, id)
            updateWidgets(context)
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val EXTRA_ID = "todo_id"
        const val EXTRA_GROK = "grok_id"
        const val EXTRA_NEW = "focus_new"
        private const val ACTION_DELETE = "de.st3f1n.videotext.DELETE"
        private val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

        fun updateWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val name = ComponentName(context, TodoWidget::class.java)
            val ids = manager.getAppWidgetIds(name)
            for (id in ids) {
                manager.updateAppWidget(id, render(context, manager.getAppWidgetOptions(id)))
            }
        }

        private fun render(context: Context, options: Bundle): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget)
            val time = LocalTime.now().format(clock)
            views.setTextViewText(R.id.header, "100  VIDEOTEXT  $time")
            views.removeAllViews(R.id.rows)

            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val room = (height - 72).coerceAtLeast(32)
            val maxRows = (room / 32).coerceIn(1, 16)
            val todos = TodoStore.load(context)
            val shown = todos.take(maxRows)

            if (shown.isEmpty()) {
                views.addView(R.id.rows, note(context, "KEINE EINTRÄGE", "#FFFFFF"))
            } else {
                shown.forEach { todo -> views.addView(R.id.rows, row(context, todo)) }
            }
            val rest = todos.size - shown.size
            if (rest > 0) {
                val more = note(context, "+$rest", "#FFFF00")
                more.setOnClickPendingIntent(R.id.row_text, openApp(context, new = false, grokId = null))
                views.addView(R.id.rows, more)
            }
            views.setOnClickPendingIntent(R.id.neu, openApp(context, new = true, grokId = null))
            views.setOnClickPendingIntent(R.id.header, openApp(context, new = false, grokId = null))
            return views
        }

        private fun row(context: Context, todo: Todo): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_row)
            views.setTextViewText(R.id.row_text, todo.text.uppercase(Locale.GERMAN))
            views.setOnClickPendingIntent(R.id.row_text, openApp(context, new = false, grokId = null))
            views.setOnClickPendingIntent(R.id.row_grok, openApp(context, new = false, grokId = todo.id))
            views.setOnClickPendingIntent(R.id.row_delete, delete(context, todo.id))
            return views
        }

        private fun note(context: Context, text: String, color: String): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_row)
            views.setTextViewText(R.id.row_text, text)
            views.setTextColor(R.id.row_text, android.graphics.Color.parseColor(color))
            views.setViewVisibility(R.id.row_grok, android.view.View.GONE)
            views.setViewVisibility(R.id.row_delete, android.view.View.GONE)
            return views
        }

        private fun openApp(context: Context, new: Boolean, grokId: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_NEW, new)
                if (grokId != null) putExtra(EXTRA_GROK, grokId)
            }
            val code = (grokId?.hashCode() ?: 0) xor if (new) 17 else 3
            return PendingIntent.getActivity(
                context,
                code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun delete(context: Context, id: String): PendingIntent {
            val intent = Intent(context, TodoWidget::class.java).apply {
                action = ACTION_DELETE
                putExtra(EXTRA_ID, id)
            }
            return PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
