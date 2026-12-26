package com.stillmind.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class StillMindWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        StillMindWidgetUpdater.updateAsync(context, pendingResult = goAsync())
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        StillMindWidgetUpdater.updateAsync(context, pendingResult = goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SHUFFLE) {
            StillMindWidgetUpdater.updateAsync(
                context = context,
                shuffle = true,
                pendingResult = goAsync(),
            )
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_SHUFFLE = "com.stillmind.app.widget.ACTION_SHUFFLE"
    }
}
