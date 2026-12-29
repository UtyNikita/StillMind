package com.stillmind.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.stillmind.app.AppContainer
import com.stillmind.app.ui.challenge.ChallengeViewModel
import com.stillmind.app.ui.coach.CoachViewModel
import com.stillmind.app.ui.notifications.NotificationsViewModel
import com.stillmind.app.ui.onboarding.OnboardingViewModel
import com.stillmind.app.ui.pause.MindfulnessPauseViewModel
import com.stillmind.app.ui.plan.PlanViewModel
import com.stillmind.app.ui.screen.ScreenTimeViewModel
import com.stillmind.app.ui.settings.SettingsViewModel
import com.stillmind.app.util.AppLocale

class StillMindViewModelFactory(
    private val container: AppContainer,
    appContext: Context,
) : ViewModelProvider.Factory {
    private val localizedContext = AppLocale.localizedContext(appContext)

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel = when {
            modelClass.isAssignableFrom(ChallengeViewModel::class.java) ->
                ChallengeViewModel(container, localizedContext)
            modelClass.isAssignableFrom(NotificationsViewModel::class.java) ->
                NotificationsViewModel(container, localizedContext)
            modelClass.isAssignableFrom(ScreenTimeViewModel::class.java) ->
                ScreenTimeViewModel(container, localizedContext)
            modelClass.isAssignableFrom(MindfulnessPauseViewModel::class.java) ->
                MindfulnessPauseViewModel(container, localizedContext)
            modelClass.isAssignableFrom(PlanViewModel::class.java) ->
                PlanViewModel(container, localizedContext)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(container, localizedContext)
            modelClass.isAssignableFrom(CoachViewModel::class.java) ->
                CoachViewModel(container, localizedContext)
            modelClass.isAssignableFrom(OnboardingViewModel::class.java) ->
                OnboardingViewModel(container, localizedContext)
            else -> error("Unknown ViewModel ${modelClass.name}")
        }
        return viewModel as T
    }
}
