package com.stillmind.app.ui.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.FilterSettings
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.domain.NotificationFilterLogic
import com.stillmind.app.domain.NotificationGroup
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
    val listenerGranted: Boolean = false,
    val filter: FilterSettings = FilterSettings(),
    val groups: List<NotificationGroup> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val digestLoading: Boolean = false,
    val digestText: String = "",
    val digestFromAi: Boolean = false,
)

class NotificationsViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(NotificationsUiState())

    val uiState: StateFlow<NotificationsUiState> = combine(
        container.settingsStore.filterSettings,
        container.repository.capturedNotifications,
        extra,
    ) { filter, captured, local ->
        local.copy(
            filter = filter,
            groups = NotificationFilterLogic.groupByApp(captured),
            listenerGranted = PermissionStatus.hasNotificationListener(context),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsUiState())

    init {
        viewModelScope.launch {
            extra.value = extra.value.copy(installedApps = InstalledApps.launcherApps(context))
        }
    }

    fun refreshPermission() {
        extra.value = extra.value.copy(
            listenerGranted = PermissionStatus.hasNotificationListener(context),
        )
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

    fun generateDigest() {
        extra.value = extra.value.copy(digestLoading = true, digestText = "")
        viewModelScope.launch {
            val groups = NotificationFilterLogic.groupByApp(container.repository.capturedNow())
            val fallback = AiFallback.digestText(
                header = context.getString(R.string.digest_fallback_header),
                lineTemplate = context.getString(R.string.digest_fallback_line),
                emptyText = context.getString(R.string.digest_fallback_empty),
                groups = groups,
            )
            if (groups.isEmpty() || AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                extra.value = extra.value.copy(
                    digestLoading = false,
                    digestText = fallback,
                    digestFromAi = false,
                )
                return@launch
            }
            val payload = groups.joinToString(separator = "\n\n") { group ->
                val items = group.items.take(12).joinToString("\n") { item ->
                    "- ${item.title}: ${item.text}".trim()
                }
                "${group.appLabel} (${group.items.size})\n$items"
            }
            val result = container.openAiClient.complete(
                systemPrompt = context.getString(R.string.ai_system_digest),
                userPrompt = context.getString(R.string.ai_user_digest, payload),
            )
            extra.value = extra.value.copy(
                digestLoading = false,
                digestText = (result as? AiCallResult.Success)?.text ?: fallback,
                digestFromAi = result is AiCallResult.Success,
            )
        }
    }

    fun clearCaptured() {
        viewModelScope.launch {
            container.repository.clearCaptured()
            extra.value = extra.value.copy(digestText = "")
        }
    }
}
