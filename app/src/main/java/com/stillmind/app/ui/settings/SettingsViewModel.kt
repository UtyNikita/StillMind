package com.stillmind.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.ReminderSettings
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val hasApiKey: Boolean = false,
    val apiKeyDraft: String = "",
    val model: String = SecureApiKeyStore.DEFAULT_MODEL,
    val reminders: ReminderSettings = ReminderSettings(),
    val listenerGranted: Boolean = false,
    val usageGranted: Boolean = false,
    val postGranted: Boolean = false,
    val checkingKey: Boolean = false,
    val message: String? = null,
)

class SettingsViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(
        SettingsUiState(hasApiKey = container.apiKeyStore.hasApiKey()),
    )

    val uiState: StateFlow<SettingsUiState> = combine(
        container.settingsStore.reminderSettings,
        extra,
    ) { reminders, local ->
        local.copy(
            reminders = reminders,
            hasApiKey = container.apiKeyStore.hasApiKey(),
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), extra.value)

    fun onApiKeyDraftChange(value: String) {
        extra.value = extra.value.copy(apiKeyDraft = value)
    }

    fun saveApiKey() {
        container.apiKeyStore.setApiKey(extra.value.apiKeyDraft)
        extra.value = extra.value.copy(
            apiKeyDraft = "",
            hasApiKey = container.apiKeyStore.hasApiKey(),
            message = context.getString(R.string.settings_api_saved),
        )
    }

    fun clearApiKey() {
        container.apiKeyStore.clear()
        extra.value = extra.value.copy(
            apiKeyDraft = "",
            hasApiKey = false,
            message = context.getString(R.string.settings_api_cleared),
        )
    }

    fun checkApiKey() {
        extra.value = extra.value.copy(checkingKey = true)
        viewModelScope.launch {
            val result = container.openAiClient.validateKey()
            val message = when (result) {
                is AiCallResult.Success -> context.getString(R.string.settings_api_ok)
                AiCallResult.MissingKey -> context.getString(R.string.settings_api_missing)
                is AiCallResult.Failure -> context.getString(R.string.settings_api_fail)
            }
            extra.value = extra.value.copy(checkingKey = false, message = message)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setRemindersEnabled(enabled)
            container.reminderScheduler.rescheduleAll()
        }
    }

    fun setMorning(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setMorningTime(hour, minute)
            container.reminderScheduler.rescheduleAll()
        }
    }

    fun setEvening(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setEveningTime(hour, minute)
            container.reminderScheduler.rescheduleAll()
        }
    }

    fun setDigest(hour: Int, minute: Int) {
        viewModelScope.launch {
            container.settingsStore.setDigestTime(hour, minute)
            container.reminderScheduler.rescheduleAll()
        }
    }

    fun refreshPermissions() {
        extra.value = extra.value.copy(
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
        )
    }

    fun consumeMessage() {
        extra.value = extra.value.copy(message = null)
    }
}
