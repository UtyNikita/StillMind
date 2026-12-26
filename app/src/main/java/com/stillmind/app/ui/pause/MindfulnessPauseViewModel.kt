package com.stillmind.app.ui.pause

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.domain.InstalledApp
import com.stillmind.app.domain.MindfulnessPauseLogic
import com.stillmind.app.domain.MindfulnessPauseState
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.util.PermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class MindfulnessPauseUiState(
    val pause: MindfulnessPauseState = MindfulnessPauseState(),
    val accessibilityGranted: Boolean = false,
    val installedApps: List<InstalledApp> = emptyList(),
)

class MindfulnessPauseViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MindfulnessPauseUiState())
    val uiState: StateFlow<MindfulnessPauseUiState> = _uiState

    init {
        refresh()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(installedApps = InstalledApps.launcherApps(context))
        }
    }

    fun refresh() {
        _uiState.value = _uiState.value.copy(
            pause = container.pauseSessionManager.snapshot(),
            accessibilityGranted = PermissionStatus.hasMindfulnessAccessibility(context),
        )
    }

    fun setEnabled(enabled: Boolean) {
        container.pauseSessionManager.setEnabled(enabled)
        refresh()
    }

    fun setMonitoredPackages(packages: Set<String>) {
        container.pauseSessionManager.setMonitoredPackages(packages)
        refresh()
    }

    fun setPauseDurationSeconds(seconds: Int) {
        container.pauseSessionManager.setPauseDurationSeconds(
            MindfulnessPauseLogic.normalizeDuration(seconds),
        )
        refresh()
    }
}
