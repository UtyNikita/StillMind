package com.stillmind.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.stillmind.app.AppContainer
import com.stillmind.app.ui.challenge.ChallengeViewModel
import com.stillmind.app.ui.notifications.NotificationsViewModel
import com.stillmind.app.ui.screen.ScreenTimeViewModel
import com.stillmind.app.ui.settings.SettingsViewModel

class StillMindViewModelFactory(
    private val container: AppContainer,
    private val appContext: android.content.Context,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel = when {
            modelClass.isAssignableFrom(ChallengeViewModel::class.java) ->
                ChallengeViewModel(container, appContext)
            modelClass.isAssignableFrom(NotificationsViewModel::class.java) ->
                NotificationsViewModel(container, appContext)
            modelClass.isAssignableFrom(ScreenTimeViewModel::class.java) ->
                ScreenTimeViewModel(container, appContext)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container, appContext)
            else -> error("Unknown ViewModel ${modelClass.name}")
        }
        return viewModel as T
    }
}
