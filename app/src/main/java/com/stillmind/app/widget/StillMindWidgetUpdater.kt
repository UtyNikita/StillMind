package com.stillmind.app.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import com.stillmind.app.StillMindApp
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.OfflineAlternativesLogic
import com.stillmind.app.domain.ScreenTimeAnalytics
import com.stillmind.app.domain.StillMindWidgetFormatter
import com.stillmind.app.domain.StillMindWidgetStateBuilder
import com.stillmind.app.ui.challenge.alternativeTitle
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

object StillMindWidgetUpdater {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestUpdate(context: Context) {
        updateAsync(context.applicationContext, shuffle = false)
    }

    fun updateAsync(
        context: Context,
        shuffle: Boolean = false,
        pendingResult: BroadcastReceiver.PendingResult? = null,
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                updateAll(appContext, shuffle)
            } finally {
                pendingResult?.finish()
            }
        }
    }

    suspend fun updateAll(context: Context, shuffle: Boolean = false) {
        val app = context.applicationContext as? StillMindApp ?: return
        val localized = AppLocale.wrap(app)
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, StillMindWidgetProvider::class.java))
        if (ids.isEmpty()) return

        val container = app.container
        val today = LocalDate.now()
        val now = LocalDateTime.now()
        val challenge = container.repository.challengeNow()
        val quietHours = container.settingsStore.currentQuietHours()
        val usageGranted = PermissionStatus.hasUsageAccess(localized)
        val todayMinutes = if (usageGranted) {
            val liveMs = container.usageStatsReader.todayByApp(emptySet()).sumOf { it.totalMs }
            val minutes = ScreenTimeAnalytics.minutesFromMs(liveMs)
            container.screenTimeHistory.mergeLive(mapOf(today to minutes))
            minutes
        } else {
            null
        }

        var alternatives = container.offlineAlternativesStore.snapshot()
        if (shuffle || StillMindWidgetStateBuilder.needsFreshAlternative(alternatives)) {
            container.offlineAlternativesStore.pick()
            alternatives = container.offlineAlternativesStore.snapshot()
        }

        val copy = StillMindWidgetCopyFactory.from(localized)
        val planned = container.leisurePlanRepository.suggestedBlockToday(now)
        val plannedLabel = planned?.let { block ->
            String.format(
                java.util.Locale.ROOT,
                copy.plannedBlock,
                LeisurePlanLogic.formatBlockTime(block),
                block.activity,
            )
        }
        val state = StillMindWidgetStateBuilder.build(
            challengeStartDate = challenge?.startDate,
            today = today,
            usageAccessGranted = usageGranted,
            todayScreenTimeMinutes = todayMinutes,
            quietHours = quietHours,
            now = now,
            alternatives = alternatives,
            plannedBlockLabel = plannedLabel,
        )
        val title = state.alternative?.let { alternativeTitle(localized, it) }
            ?: OfflineAlternativesLogic.visible(alternatives).firstOrNull()?.let { alternativeTitle(localized, it) }
        val display = StillMindWidgetFormatter.format(
            state = state,
            copy = copy,
            alternativeTitle = title,
        )

        ids.forEach { appWidgetId ->
            val views = StillMindWidgetRenderer.render(
                context = localized,
                appWidgetId = appWidgetId,
                display = display,
                options = manager.getAppWidgetOptions(appWidgetId),
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
