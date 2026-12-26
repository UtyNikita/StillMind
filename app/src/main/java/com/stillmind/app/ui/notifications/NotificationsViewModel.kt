package com.stillmind.app.ui.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.domain.DigestItem
import com.stillmind.app.domain.DigestRunResult
import com.stillmind.app.domain.DigestSettings
import com.stillmind.app.domain.FilterSettings
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.domain.LatestDigest
import com.stillmind.app.domain.NotificationFilterLogic
import com.stillmind.app.domain.NotificationGroup
import com.stillmind.app.domain.QuietHoursLogic
import com.stillmind.app.domain.QuietHoursSettings
import com.stillmind.app.domain.QuietHoursStatus
import com.stillmind.app.domain.QuietHoursWindow
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.util.PermissionStatus
import com.stillmind.app.widget.StillMindWidgetUpdater
import com.stillmind.app.worker.DigestCopyFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class NotificationsUiState(
    val listenerGranted: Boolean = false,
    val filter: FilterSettings = FilterSettings(),
    val groups: List<NotificationGroup> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val digest: DigestSettings = DigestSettings(),
    val digestQueue: List<DigestItem> = emptyList(),
    val latestDigest: LatestDigest? = null,
    val digestLoading: Boolean = false,
    val digestStatus: String? = null,
    val quietHours: QuietHoursSettings = QuietHoursSettings(),
    val quietHoursStatus: QuietHoursStatus = QuietHoursStatus.Off,
)

class NotificationsViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(NotificationsUiState())
    private val nowTick = MutableStateFlow(LocalDateTime.now())

    val uiState: StateFlow<NotificationsUiState> = combine(
        combine(
            container.settingsStore.filterSettings,
            container.repository.capturedNotifications,
            container.settingsStore.digestSettings,
            container.repository.digestQueue,
            container.repository.latestDigest,
        ) { filter, captured, digest, queue, latest ->
            DigestScreenData(filter, captured, digest, queue, latest)
        },
        container.settingsStore.quietHoursSettings,
        extra,
        nowTick,
    ) { data, quietHours, local, now ->
        local.copy(
            filter = data.filter,
            groups = NotificationFilterLogic.groupByApp(data.captured),
            digest = data.digest,
            digestQueue = data.queue,
            latestDigest = data.latest,
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            quietHours = quietHours,
            quietHoursStatus = QuietHoursLogic.status(quietHours, now),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsUiState())

    init {
        viewModelScope.launch {
            extra.value = extra.value.copy(installedApps = InstalledApps.launcherApps(context))
        }
        viewModelScope.launch {
            while (isActive) {
                delay(15_000)
                nowTick.value = LocalDateTime.now()
            }
        }
    }

    fun refreshPermission() {
        extra.value = extra.value.copy(
            listenerGranted = PermissionStatus.hasNotificationListener(context),
        )
        nowTick.value = LocalDateTime.now()
    }

    fun setFilterEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setFilterEnabled(enabled) }
    }

    fun setScheduleEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setScheduleEnabled(enabled) }
    }

    fun setSchedule(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch { container.settingsStore.setSchedule(startMinutes, endMinutes) }
    }

    fun setNoisyPackages(packages: Set<String>) {
        viewModelScope.launch { container.settingsStore.setNoisyPackages(packages) }
    }

    fun setDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setDigestEnabled(enabled)
            container.digestScheduler.reschedule()
        }
    }

    fun setDigestTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setDigestTime(hour, minute)
            container.digestScheduler.reschedule()
        }
    }

    fun compileDigestNow() {
        if (extra.value.digestLoading) return
        extra.value = extra.value.copy(digestLoading = true, digestStatus = null)
        viewModelScope.launch {
            val result = container.digestRunner.run(
                manual = true,
                copy = DigestCopyFactory.from(AppLocale.wrap(context)),
            )
            extra.value = extra.value.copy(
                digestLoading = false,
                digestStatus = if (result is DigestRunResult.Empty) {
                    AppLocale.wrap(context).getString(R.string.digest_empty_manual)
                } else {
                    null
                },
            )
        }
    }

    fun clearDigestQueue() {
        viewModelScope.launch {
            container.repository.clearDigestQueue()
            extra.value = extra.value.copy(digestStatus = null)
        }
    }

    fun clearCaptured() {
        viewModelScope.launch {
            container.repository.clearCaptured()
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setQuietHoursEnabled(enabled)
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun setQuietHoursAllowWhitelistedApps(allow: Boolean) {
        viewModelScope.launch { container.settingsStore.setQuietHoursAllowWhitelistedApps(allow) }
    }

    fun setQuietHoursWindowEnabled(windowId: String, enabled: Boolean) {
        viewModelScope.launch {
            val current = container.settingsStore.currentQuietHours()
            container.settingsStore.setQuietHoursWindows(
                QuietHoursLogic.withWindowEnabled(current.windows, windowId, enabled),
            )
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun saveQuietHoursWindow(window: QuietHoursWindow) {
        viewModelScope.launch {
            val current = container.settingsStore.currentQuietHours()
            container.settingsStore.setQuietHoursWindows(
                QuietHoursLogic.upsertWindow(current.windows, window),
            )
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    fun deleteQuietHoursWindow(windowId: String) {
        viewModelScope.launch {
            val current = container.settingsStore.currentQuietHours()
            container.settingsStore.setQuietHoursWindows(
                QuietHoursLogic.deleteCustomWindow(current.windows, windowId),
            )
            StillMindWidgetUpdater.requestUpdate(context)
        }
    }

    private data class DigestScreenData(
        val filter: FilterSettings,
        val captured: List<com.stillmind.app.domain.CapturedNotification>,
        val digest: DigestSettings,
        val queue: List<DigestItem>,
        val latest: LatestDigest?,
    )
}
