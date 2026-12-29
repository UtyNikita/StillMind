package com.stillmind.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.BuildConfig
import com.stillmind.app.R
import com.stillmind.app.data.prefs.SecureApiKeyStore
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiErrorCodes
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.ApiKeyMasker
import com.stillmind.app.domain.AppLanguage
import com.stillmind.app.domain.CoachCheckInSettings
import com.stillmind.app.domain.ReminderSettings
import com.stillmind.app.domain.SettingsAiCardState
import com.stillmind.app.domain.StillMindQuota
import com.stillmind.app.domain.UpdateCheckResult
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.PermissionStatus
import com.stillmind.app.widget.StillMindWidgetUpdater
import com.stillmind.app.worker.NotificationChannels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val hasApiKey: Boolean = false,
    val aiSource: AiSource = AiSource.OFFLINE,
    val apiKeyMask: String? = null,
    val apiKeyDraft: String = "",
    val model: String = SecureApiKeyStore.DEFAULT_MODEL,
    val reminders: ReminderSettings = ReminderSettings(),
    val listenerGranted: Boolean = false,
    val usageGranted: Boolean = false,
    val accessibilityGranted: Boolean = false,
    val postGranted: Boolean = false,
    val checkingKey: Boolean = false,
    val message: String? = null,
    val checkingUpdate: Boolean = false,
    val updateStatus: String? = null,
    val updateDownloadUrl: String? = null,
    val updateReleasePageUrl: String? = null,
    val updateNotes: String? = null,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val coachCheckIn: CoachCheckInSettings = CoachCheckInSettings(),
    val quota: StillMindQuota? = null,
    val aiCard: SettingsAiCardState = SettingsAiCardState.from(AiSource.OFFLINE, null),
)

class SettingsViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(
        SettingsUiState(
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            apiKeyMask = ApiKeyMasker.mask(container.apiKeyStore.getApiKey()),
            language = AppLocale.current(context),
            quota = container.cachedAiQuota(),
            aiCard = SettingsAiCardState.from(container.aiSource(), container.cachedAiQuota()),
        ),
    )

    init {
        refreshAiStatus()
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        container.settingsStore.reminderSettings,
        container.settingsStore.coachCheckInSettings,
        extra,
    ) { reminders, coachCheckIn, local ->
        local.copy(
            reminders = reminders,
            coachCheckIn = coachCheckIn,
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            apiKeyMask = ApiKeyMasker.mask(container.apiKeyStore.getApiKey()),
            quota = local.quota ?: container.cachedAiQuota(),
            aiCard = SettingsAiCardState.from(
                container.aiSource(),
                local.quota ?: container.cachedAiQuota(),
            ),
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            accessibilityGranted = PermissionStatus.hasMindfulnessAccessibility(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), extra.value)

    fun onApiKeyDraftChange(value: String) {
        extra.value = extra.value.copy(apiKeyDraft = value)
    }

    fun saveApiKey() {
        val draft = extra.value.apiKeyDraft.trim()
        if (draft.isBlank()) return
        container.apiKeyStore.setApiKey(draft)
        extra.value = extra.value.copy(
            apiKeyDraft = "",
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            apiKeyMask = ApiKeyMasker.mask(container.apiKeyStore.getApiKey()),
            aiCard = SettingsAiCardState.from(container.aiSource(), extra.value.quota),
            message = localizedString(R.string.settings_api_saved),
        )
        refreshAiStatus()
    }

    fun clearApiKey() {
        container.apiKeyStore.clear()
        extra.value = extra.value.copy(
            apiKeyDraft = "",
            hasApiKey = false,
            aiSource = container.aiSource(),
            apiKeyMask = null,
            aiCard = SettingsAiCardState.from(container.aiSource(), extra.value.quota),
            message = localizedString(R.string.settings_api_cleared),
        )
        refreshAiStatus()
    }

    fun checkApiKey() {
        extra.value = extra.value.copy(checkingKey = true)
        viewModelScope.launch {
            val result = container.openAiClient.validateKey()
            val source = container.aiSource()
            val message = when (result) {
                is AiCallResult.Success -> localizedString(
                    if (source == AiSource.STILLMIND_SERVER) {
                        R.string.settings_ai_server_ok
                    } else {
                        R.string.settings_api_ok
                    },
                )
                AiCallResult.MissingKey -> localizedString(
                    if (source == AiSource.OFFLINE && container.proxyUrl.isBlank()) {
                        R.string.settings_api_missing
                    } else {
                        R.string.settings_ai_offline
                    },
                )
                is AiCallResult.Failure -> localizedString(
                    when {
                        AiErrorCodes.isDailyLimit(result.code) -> R.string.ai_daily_limit_reached
                        source == AiSource.STILLMIND_SERVER ||
                            AiErrorCodes.isUnreachable(result.code, result.reason) ->
                            R.string.ai_server_unreachable
                        else -> R.string.settings_api_fail
                    },
                )
            }
            extra.value = extra.value.copy(checkingKey = false, message = message)
            refreshAiStatus()
        }
    }

    fun refreshAiStatus() {
        extra.value = extra.value.copy(
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
            apiKeyMask = ApiKeyMasker.mask(container.apiKeyStore.getApiKey()),
            quota = extra.value.quota ?: container.cachedAiQuota(),
            aiCard = SettingsAiCardState.from(
                container.aiSource(),
                extra.value.quota ?: container.cachedAiQuota(),
            ),
        )
        if (container.aiSource() != AiSource.STILLMIND_SERVER) return
        viewModelScope.launch {
            val quota = container.refreshAiQuota() ?: container.cachedAiQuota()
            extra.value = extra.value.copy(
                quota = quota,
                aiCard = SettingsAiCardState.from(container.aiSource(), quota),
            )
        }
    }

    fun setCoachCheckInEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setCoachCheckInEnabled(enabled)
            container.coachCheckInScheduler.reschedule()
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
            container.digestScheduler.reschedule()
        }
    }

    fun checkForUpdates() {
        if (extra.value.checkingUpdate) return
        extra.value = extra.value.copy(
            checkingUpdate = true,
            updateStatus = localizedString(R.string.settings_checking_updates),
            updateDownloadUrl = null,
            updateReleasePageUrl = null,
            updateNotes = null,
        )
        viewModelScope.launch {
            val result = container.githubReleasesClient.checkForUpdate(BuildConfig.VERSION_NAME)
            extra.value = when (result) {
                is UpdateCheckResult.Available -> extra.value.copy(
                    checkingUpdate = false,
                    updateStatus = localizedString(R.string.settings_update_available, result.latestTag),
                    updateDownloadUrl = result.downloadUrl,
                    updateReleasePageUrl = result.releasePageUrl,
                    updateNotes = result.notes?.take(280),
                )
                UpdateCheckResult.UpToDate -> extra.value.copy(
                    checkingUpdate = false,
                    updateStatus = localizedString(R.string.settings_up_to_date),
                    updateDownloadUrl = null,
                    updateReleasePageUrl = null,
                    updateNotes = null,
                )
                UpdateCheckResult.NoReleases -> extra.value.copy(
                    checkingUpdate = false,
                    updateStatus = localizedString(R.string.settings_no_releases),
                    updateDownloadUrl = null,
                    updateReleasePageUrl = null,
                    updateNotes = null,
                )
                UpdateCheckResult.Failed -> extra.value.copy(
                    checkingUpdate = false,
                    updateStatus = localizedString(R.string.settings_update_network_error),
                    updateDownloadUrl = null,
                    updateReleasePageUrl = null,
                    updateNotes = null,
                )
            }
        }
    }

    fun onUpdateLinkFailed() {
        extra.value = extra.value.copy(
            updateStatus = localizedString(R.string.settings_open_link_failed),
        )
    }

    fun setLanguage(language: AppLanguage) {
        extra.value = extra.value.copy(
            language = language,
            message = null,
            updateStatus = null,
        )
        AppLocale.apply(language, context)
        NotificationChannels.ensure(context)
        StillMindWidgetUpdater.requestUpdate(context)
    }

    fun refreshPermissions() {
        extra.value = extra.value.copy(
            listenerGranted = PermissionStatus.hasNotificationListener(context),
            usageGranted = PermissionStatus.hasUsageAccess(context),
            accessibilityGranted = PermissionStatus.hasMindfulnessAccessibility(context),
            postGranted = PermissionStatus.hasPostNotifications(context),
            language = AppLocale.current(context),
        )
        refreshAiStatus()
    }

    fun consumeMessage() {
        extra.value = extra.value.copy(message = null)
    }

    private fun localizedString(id: Int, vararg args: Any): String {
        val localized = AppLocale.wrap(context)
        return if (args.isEmpty()) localized.getString(id) else localized.getString(id, *args)
    }
}
