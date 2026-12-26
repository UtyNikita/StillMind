package com.stillmind.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.stillmind.app.MainActivity
import com.stillmind.app.R
import com.stillmind.app.domain.StillMindWidgetDisplay
import com.stillmind.app.util.AppLocale

object StillMindWidgetRenderer {
    private const val COMPACT_MAX_WIDTH_DP = 180

    fun layoutFor(options: Bundle?): Int {
        val minWidth = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        return if (minWidth in 1 until COMPACT_MAX_WIDTH_DP) {
            R.layout.widget_stillmind_compact
        } else {
            R.layout.widget_stillmind
        }
    }

    fun render(
        context: Context,
        appWidgetId: Int,
        display: StillMindWidgetDisplay,
        options: Bundle?,
    ): RemoteViews {
        val localized = AppLocale.wrap(context)
        val views = RemoteViews(localized.packageName, layoutFor(options))
        views.setTextViewText(R.id.widget_title, localized.getString(R.string.widget_title))
        views.setTextViewText(R.id.widget_challenge, display.challengeLabel)
        views.setProgressBar(
            R.id.widget_progress,
            display.challengeProgressMax.coerceAtLeast(1),
            display.challengeProgress.coerceAtLeast(0),
            false,
        )
        views.setContentDescription(R.id.widget_progress, localized.getString(R.string.widget_progress_cd))
        views.setTextViewText(R.id.widget_screen_time, display.screenTimeLabel)
        views.setTextViewText(R.id.widget_offline_text, display.alternativeTitle)

        val quietLabel = display.quietHoursLabel
        if (quietLabel.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_quiet_pill, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_quiet_pill, View.VISIBLE)
            views.setTextViewText(R.id.widget_quiet_pill, quietLabel)
        }

        val switchesLabel = display.offlineSwitchesLabel
        if (switchesLabel.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_offline_count, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_offline_count, View.VISIBLE)
            views.setTextViewText(R.id.widget_offline_count, switchesLabel)
        }

        views.setContentDescription(R.id.widget_root, localized.getString(R.string.widget_open_cd))
        views.setContentDescription(R.id.widget_shuffle, localized.getString(R.string.widget_shuffle_cd))
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(localized, appWidgetId))
        views.setOnClickPendingIntent(R.id.widget_shuffle, shuffleIntent(localized, appWidgetId))
        return views
    }

    private fun openAppIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun shuffleIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, StillMindWidgetProvider::class.java).apply {
            action = StillMindWidgetProvider.ACTION_SHUFFLE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getBroadcast(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
