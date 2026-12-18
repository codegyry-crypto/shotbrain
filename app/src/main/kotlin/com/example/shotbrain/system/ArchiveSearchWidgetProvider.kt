package com.example.shotbrain.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.shotbrain.MainActivity
import com.example.shotbrain.R

class ArchiveSearchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_search_bar)

            val searchIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_SEARCH
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val searchPending = PendingIntent.getActivity(
                context,
                REQUEST_SEARCH,
                searchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val cleanupIntent = Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_CLEANUP
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val cleanupPending = PendingIntent.getActivity(
                context,
                REQUEST_CLEANUP,
                cleanupIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            views.setOnClickPendingIntent(R.id.widget_search_trigger, searchPending)
            views.setOnClickPendingIntent(R.id.widget_cleanup_trigger, cleanupPending)
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        private const val REQUEST_SEARCH = 401
        private const val REQUEST_CLEANUP = 402
    }
}
