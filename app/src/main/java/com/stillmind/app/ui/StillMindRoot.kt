package com.stillmind.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.domain.CoachMode
import com.stillmind.app.domain.LaunchGate
import com.stillmind.app.ui.challenge.ChallengeScreen
import com.stillmind.app.ui.challenge.ChallengeViewModel
import com.stillmind.app.ui.coach.CoachScreen
import com.stillmind.app.ui.coach.CoachViewModel
import com.stillmind.app.ui.notifications.NotificationsScreen
import com.stillmind.app.ui.notifications.NotificationsViewModel
import com.stillmind.app.ui.onboarding.OnboardingScreen
import com.stillmind.app.ui.onboarding.OnboardingViewModel
import com.stillmind.app.ui.onboarding.WhatsNewScreen
import com.stillmind.app.ui.pause.MindfulnessPauseViewModel
import com.stillmind.app.ui.plan.PlanScreen
import com.stillmind.app.ui.plan.PlanViewModel
import com.stillmind.app.ui.screen.ScreenTimeScreen
import com.stillmind.app.ui.screen.ScreenTimeViewModel
import com.stillmind.app.ui.settings.SettingsScreen
import com.stillmind.app.ui.settings.SettingsViewModel

private data class Dest(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

@Composable
fun StillMindRoot(
    container: AppContainer,
    openNotificationsTick: Int = 0,
    openPlanTick: Int = 0,
    openCoachTick: Int = 0,
    coachLaunchMode: CoachMode = CoachMode.NORMAL,
    onLanguageChanged: () -> Unit = {},
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val factory = remember(container) {
        StillMindViewModelFactory(container, context.applicationContext)
    }
    val onboardingVm: OnboardingViewModel = viewModel(factory = factory)
    val coachVm: CoachViewModel = viewModel(factory = factory)
    val onboardingState by onboardingVm.uiState.collectAsStateWithLifecycle()
    val destinations = listOf(
        Dest("challenge", R.string.nav_challenge, Icons.Outlined.DateRange),
        Dest("plan", R.string.nav_plan, Icons.AutoMirrored.Filled.List),
        Dest("notifications", R.string.nav_notifications, Icons.Outlined.Notifications),
        Dest("screen", R.string.nav_screen, Icons.Outlined.Star),
        Dest("settings", R.string.nav_settings, Icons.Outlined.Settings),
    )
    val backStack by navController.currentBackStackEntryAsState()
    val current = backStack?.destination?.route ?: "challenge"
    val onCoach = current == "coach"

    LaunchedEffect(openNotificationsTick) {
        if (openNotificationsTick > 0) {
            navController.navigate("notifications") {
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(openPlanTick) {
        if (openPlanTick > 0) {
            navController.navigate("plan") {
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(openCoachTick, onboardingState.ready, onboardingState.gate) {
        if (openCoachTick > 0 && onboardingState.ready && onboardingState.gate == LaunchGate.NONE) {
            coachVm.setMode(coachLaunchMode)
            navController.navigate("coach") {
                launchSingleTop = true
            }
        }
    }

    if (!onboardingState.ready) {
        Box(Modifier.fillMaxSize())
        return
    }

    when (onboardingState.gate) {
        LaunchGate.FULL_ONBOARDING -> {
            if (onboardingState.coachOverlay) {
                CoachScreen(
                    viewModel = coachVm,
                    onBack = onboardingVm::closeCoachOverlay,
                    onOpenSettings = onboardingVm::closeCoachOverlay,
                )
            } else {
                OnboardingScreen(
                    viewModel = onboardingVm,
                    onDiscussPlan = {
                        coachVm.setMode(CoachMode.PLAN_SETUP)
                        onboardingVm.openCoachOverlay()
                    },
                    onDiscussChallenge = {
                        coachVm.setMode(CoachMode.CHALLENGE_SETUP)
                        onboardingVm.openCoachOverlay()
                    },
                    onFinished = { coachVm.setMode(CoachMode.NORMAL) },
                    onLanguageChanged = onLanguageChanged,
                )
            }
            return
        }
        LaunchGate.WHATS_NEW -> {
            WhatsNewScreen(
                onContinue = onboardingVm::completeWhatsNew,
                onOpenIntro = onboardingVm::openFullIntroFromWhatsNew,
            )
            return
        }
        LaunchGate.NONE -> Unit
    }

    Scaffold(
        bottomBar = {
            if (!onCoach) {
                NavigationBar {
                    destinations.forEach { dest ->
                        NavigationBarItem(
                            selected = current == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = stringResource(dest.labelRes)) },
                            label = { Text(stringResource(dest.labelRes)) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!onCoach) {
                FloatingActionButton(
                    onClick = {
                        coachVm.setMode(CoachMode.NORMAL)
                        navController.navigate("coach") { launchSingleTop = true }
                    },
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = stringResource(R.string.coach_open))
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "challenge",
            modifier = Modifier.padding(padding),
        ) {
            composable("challenge") {
                val vm: ChallengeViewModel = viewModel(factory = factory)
                ChallengeScreen(vm)
            }
            composable("plan") {
                val vm: PlanViewModel = viewModel(factory = factory)
                PlanScreen(vm)
            }
            composable("notifications") {
                val vm: NotificationsViewModel = viewModel(factory = factory)
                NotificationsScreen(vm)
            }
            composable("screen") {
                val vm: ScreenTimeViewModel = viewModel(factory = factory)
                val pauseVm: MindfulnessPauseViewModel = viewModel(factory = factory)
                ScreenTimeScreen(vm, pauseVm)
            }
            composable("settings") {
                val vm: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(
                    viewModel = vm,
                    onShowIntroduction = onboardingVm::replayFromSettings,
                )
            }
            composable("coach") {
                CoachScreen(
                    viewModel = coachVm,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = {
                        navController.navigate("settings") {
                            launchSingleTop = true
                        }
                    },
                )
            }
        }
    }
}
