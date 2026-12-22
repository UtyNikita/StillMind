package com.stillmind.app.ui.screen

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.domain.AiFallback
import com.stillmind.app.domain.AppUsage
import com.stillmind.app.domain.DayUsage
import com.stillmind.app.domain.ScreenTimeFormatter
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class ScreenTimeUiState(
    val usageGranted: Boolean = false,
    val todayApps: List<AppUsage> = emptyList(),
    val week: List<DayUsage> = emptyList(),
    val todayTotalMs: Long = 0,
    val reviewLoading: Boolean = false,
    val reviewText: String = "",
    val reviewFromAi: Boolean = false,
)

class ScreenTimeViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ScreenTimeUiState())
    val uiState: StateFlow<ScreenTimeUiState> = _uiState

    fun refresh() {
        viewModelScope.launch {
            val granted = PermissionStatus.hasUsageAccess(context)
            if (!granted) {
                _uiState.value = _uiState.value.copy(usageGranted = false, todayApps = emptyList(), week = emptyList())
                return@launch
            }
            val limited = container.repository.challenge.first()?.limitedApps.orEmpty().toSet()
            val (apps, week) = withContext(Dispatchers.IO) {
                container.usageStatsReader.todayByApp(limited) to container.usageStatsReader.lastSevenDays()
            }
            _uiState.value = _uiState.value.copy(
                usageGranted = true,
                todayApps = apps,
                week = week,
                todayTotalMs = apps.sumOf { it.totalMs },
            )
        }
    }

    fun requestReview() {
        _uiState.value = _uiState.value.copy(reviewLoading = true, reviewText = "")
        viewModelScope.launch {
            val today = LocalDate.now()
            val checkIn = container.repository.todayCheckIn(today)
            val totalLabel = formatDuration(_uiState.value.todayTotalMs)
            val checkInLabel = when {
                checkIn == null -> context.getString(R.string.checkin_none_short)
                checkIn.keptRules -> context.getString(R.string.checkin_kept_short)
                else -> context.getString(R.string.checkin_slipped_short)
            }
            val fallbackStatus = when {
                checkIn == null -> context.getString(R.string.review_fallback_none)
                checkIn.keptRules -> context.getString(R.string.review_fallback_kept)
                else -> context.getString(R.string.review_fallback_slipped)
            }
            val fallback = context.getString(R.string.review_fallback, totalLabel, fallbackStatus)
            if (AiFallback.shouldUseDemo(container.apiKeyStore.getApiKey())) {
                _uiState.value = _uiState.value.copy(
                    reviewLoading = false,
                    reviewText = fallback,
                    reviewFromAi = false,
                )
                return@launch
            }
            val none = context.getString(R.string.ai_none)
            val top = _uiState.value.todayApps.take(5).joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val limited = _uiState.value.todayApps.filter { it.limited }
                .joinToString { "${it.label} ${formatDuration(it.totalMs)}" }
                .ifBlank { none }
            val result = container.openAiClient.complete(
                systemPrompt = context.getString(R.string.ai_system_review),
                userPrompt = context.getString(
                    R.string.ai_user_review,
                    totalLabel,
                    top,
                    limited,
                    checkInLabel,
                ),
            )
            _uiState.value = _uiState.value.copy(
                reviewLoading = false,
                reviewText = (result as? AiCallResult.Success)?.text ?: fallback,
                reviewFromAi = result is AiCallResult.Success,
            )
        }
    }

    fun formatDuration(totalMs: Long): String {
        val (hours, minutes) = ScreenTimeFormatter.hoursAndMinutes(totalMs)
        return if (hours > 0) {
            context.getString(R.string.screen_hours_minutes, hours, minutes)
        } else {
            context.getString(R.string.screen_minutes_only, minutes)
        }
    }
}
