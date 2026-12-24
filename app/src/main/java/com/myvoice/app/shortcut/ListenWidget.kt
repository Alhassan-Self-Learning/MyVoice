package com.myvoice.app.shortcut

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.myvoice.app.R

/** One button on the home screen that starts listening. */
class ListenWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_listen)
        views.setOnClickPendingIntent(android.R.id.background, ListenActivity.pendingIntent(context))
        manager.updateAppWidget(ids, views)
    }
}
