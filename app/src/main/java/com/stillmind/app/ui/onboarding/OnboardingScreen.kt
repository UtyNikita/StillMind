package com.stillmind.app.ui.onboarding

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.BuildConfig
import com.stillmind.app.R
import com.stillmind.app.domain.AppLanguage
import com.stillmind.app.ui.components.AppPickerDialog
import com.stillmind.app.ui.components.QuietCard

@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onDiscussPlan: () -> Unit,
    onDiscussChallenge: () -> Unit,
    onFinished: () -> Unit,
    onLanguageChanged: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val page = viewModel.pages.getOrElse(state.pageIndex) { OnboardingPage.WELCOME }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }
    var showApps by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        LinearProgressIndicator(
            progress = { (state.pageIndex + 1f) / viewModel.pages.size },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (page) {
                OnboardingPage.WELCOME -> ExplainPage(
                    title = stringResource(R.string.onboarding_welcome_title),
                    body = stringResource(R.string.onboarding_welcome_body),
                )
                OnboardingPage.FEATURE_CHALLENGE -> ExplainPage(
                    title = stringResource(R.string.onboarding_challenge_title),
                    body = stringResource(R.string.onboarding_challenge_body),
                )
                OnboardingPage.FEATURE_NOTIFICATIONS -> ExplainPage(
                    title = stringResource(R.string.onboarding_notifications_title),
                    body = stringResource(R.string.onboarding_notifications_body),
                )
                OnboardingPage.FEATURE_PAUSE -> ExplainPage(
                    title = stringResource(R.string.onboarding_pause_title),
                    body = stringResource(R.string.onboarding_pause_body),
                )
                OnboardingPage.FEATURE_ALTERNATIVES -> ExplainPage(
                    title = stringResource(R.string.onboarding_alternatives_title),
                    body = stringResource(R.string.onboarding_alternatives_body),
                )
                OnboardingPage.FEATURE_PLAN -> ExplainPage(
                    title = stringResource(R.string.onboarding_plan_title),
                    body = stringResource(R.string.onboarding_plan_body),
                )
                OnboardingPage.FEATURE_SCREEN -> ExplainPage(
                    title = stringResource(R.string.onboarding_screen_title),
                    body = stringResource(R.string.onboarding_screen_body),
                )
                OnboardingPage.FEATURE_WIDGET -> ExplainPage(
                    title = stringResource(R.string.onboarding_widget_title),
                    body = stringResource(R.string.onboarding_widget_body),
                )
                OnboardingPage.FEATURE_AI -> ExplainPage(
                    title = stringResource(R.string.onboarding_ai_title),
                    body = stringResource(
                        if (BuildConfig.STILLMIND_PROXY_URL.isBlank()) {
                            R.string.onboarding_ai_body_no_server
                        } else {
                            R.string.onboarding_ai_body
                        },
                    ),
                )
                OnboardingPage.LANGUAGE -> LanguagePage(state.language) { language ->
                    viewModel.setLanguage(language)
                    onLanguageChanged()
                }
                OnboardingPage.PERMISSIONS -> PermissionsPage(
                    step = state.permissionStep,
                    listenerGranted = state.listenerGranted,
                    usageGranted = state.usageGranted,
                    accessibilityGranted = state.accessibilityGranted,
                    postGranted = state.postGranted,
                    onGrant = {
                        when (state.permissionStep) {
                            0 -> context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            1 -> context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                            2 -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    },
                    onSkip = viewModel::nextPermission,
                )
                OnboardingPage.TOGGLES -> TogglesPage(
                    quietHours = state.quietHoursEnabled,
                    digest = state.digestEnabled,
                    onQuietHours = viewModel::setQuietHours,
                    onDigest = viewModel::setDigest,
                )
                OnboardingPage.API_KEY -> ApiKeyPage(
                    draft = state.apiKeyDraft,
                    hasKey = state.hasApiKey,
                    aiSource = state.aiSource,
                    onDraft = viewModel::onApiKeyDraft,
                    onSave = viewModel::saveApiKey,
                )
                OnboardingPage.PLAN_SETUP -> PlanSetupPage(
                    state = state,
                    viewModel = viewModel,
                    onDiscuss = onDiscussPlan,
                )
                OnboardingPage.CHALLENGE_SETUP -> ChallengeSetupPage(
                    state = state,
                    viewModel = viewModel,
                    onDiscuss = onDiscussChallenge,
                    onPickApps = { showApps = true },
                )
                OnboardingPage.CHECKIN -> CheckInPage(
                    enabled = state.checkInEnabled,
                    onEnabled = viewModel::setCheckInEnabled,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = viewModel::back, enabled = state.pageIndex > 0) {
                Text(stringResource(R.string.onboarding_back))
            }
            if (page != OnboardingPage.CHECKIN) {
                TextButton(onClick = {
                    if (page == OnboardingPage.PLAN_SETUP) viewModel.savePlanDraft()
                    if (page == OnboardingPage.CHALLENGE_SETUP) viewModel.saveChallengeDraft()
                    if (page.ordinal < OnboardingPage.LANGUAGE.ordinal) viewModel.skipToSetup()
                    else viewModel.next()
                }) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }
            Button(
                onClick = {
                    when (page) {
                        OnboardingPage.PERMISSIONS -> {
                            if (state.permissionStep < 3) viewModel.nextPermission() else viewModel.next()
                        }
                        OnboardingPage.PLAN_SETUP -> {
                            viewModel.savePlanDraft()
                            viewModel.next()
                        }
                        OnboardingPage.CHALLENGE_SETUP -> {
                            viewModel.saveChallengeDraft()
                            viewModel.next()
                        }
                        OnboardingPage.CHECKIN -> {
                            viewModel.completeOnboarding()
                            onFinished()
                        }
                        else -> viewModel.next()
                    }
                },
            ) {
                Text(
                    stringResource(
                        if (page == OnboardingPage.CHECKIN) {
                            R.string.onboarding_finish
                        } else {
                            R.string.onboarding_next
                        },
                    ),
                )
            }
        }
    }

    if (showApps) {
        AppPickerDialog(
            apps = state.installedApps,
            initiallySelected = state.limitedApps,
            onDismiss = { showApps = false },
            onConfirm = {
                viewModel.onLimitedApps(it)
                showApps = false
            },
        )
    }
}

@Composable
fun WhatsNewScreen(
    onContinue: () -> Unit,
    onOpenIntro: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.whats_new_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        QuietCard {
            Text(stringResource(R.string.whats_new_coach_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.whats_new_coach_body))
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.whats_new_continue))
        }
        OutlinedButton(onClick = onOpenIntro, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.whats_new_open_intro))
        }
    }
}

@Composable
private fun ExplainPage(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LanguagePage(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Text(stringResource(R.string.onboarding_language_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_language_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    AppLanguage.entries.forEach { language ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected == language, onClick = { onSelect(language) })
            Text(
                when (language) {
                    AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system)
                    AppLanguage.RUSSIAN -> stringResource(R.string.settings_language_ru)
                    AppLanguage.ENGLISH -> stringResource(R.string.settings_language_en)
                    AppLanguage.GERMAN -> stringResource(R.string.settings_language_de)
                },
            )
        }
    }
}

@Composable
private fun PermissionsPage(
    step: Int,
    listenerGranted: Boolean,
    usageGranted: Boolean,
    accessibilityGranted: Boolean,
    postGranted: Boolean,
    onGrant: () -> Unit,
    onSkip: () -> Unit,
) {
    val title: Int
    val why: Int
    val granted: Boolean
    when (step) {
        0 -> {
            title = R.string.onboarding_perm_listener_title
            why = R.string.onboarding_perm_listener_why
            granted = listenerGranted
        }
        1 -> {
            title = R.string.onboarding_perm_usage_title
            why = R.string.onboarding_perm_usage_why
            granted = usageGranted
        }
        2 -> {
            title = R.string.onboarding_perm_accessibility_title
            why = R.string.onboarding_perm_accessibility_why
            granted = accessibilityGranted
        }
        else -> {
            title = R.string.onboarding_perm_post_title
            why = R.string.onboarding_perm_post_why
            granted = postGranted
        }
    }
    Text(stringResource(R.string.onboarding_permissions_title), style = MaterialTheme.typography.headlineSmall)
    QuietCard {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(why), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            if (granted) stringResource(R.string.settings_permission_on) else stringResource(R.string.settings_permission_off),
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_grant))
        }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_skip_permission))
        }
    }
}

@Composable
private fun TogglesPage(
    quietHours: Boolean,
    digest: Boolean,
    onQuietHours: (Boolean) -> Unit,
    onDigest: (Boolean) -> Unit,
) {
    Text(stringResource(R.string.onboarding_toggles_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_toggles_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuietCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.onboarding_toggle_quiet))
            Switch(checked = quietHours, onCheckedChange = onQuietHours)
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.onboarding_toggle_digest))
            Switch(checked = digest, onCheckedChange = onDigest)
        }
    }
}

@Composable
private fun ApiKeyPage(
    draft: String,
    hasKey: Boolean,
    aiSource: com.stillmind.app.domain.AiSource,
    onDraft: (String) -> Unit,
    onSave: () -> Unit,
) {
    Text(stringResource(R.string.onboarding_key_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_key_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (hasKey) {
        Text(stringResource(R.string.settings_api_status_saved), color = MaterialTheme.colorScheme.primary)
    } else if (aiSource == com.stillmind.app.domain.AiSource.STILLMIND_SERVER) {
        Text(stringResource(R.string.onboarding_key_server), color = MaterialTheme.colorScheme.primary)
    }
    OutlinedTextField(
        value = draft,
        onValueChange = onDraft,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.settings_api_key)) },
        singleLine = true,
    )
    Button(onClick = onSave, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_api_save))
    }
}

@Composable
private fun PlanSetupPage(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel,
    onDiscuss: () -> Unit,
) {
    Text(stringResource(R.string.onboarding_plan_setup_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_plan_setup_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        value = state.goalTitle,
        onValueChange = viewModel::onGoalTitle,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_goal_1)) },
    )
    OutlinedTextField(
        value = state.goalStrategy,
        onValueChange = viewModel::onGoalStrategy,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_strategy_1)) },
    )
    OutlinedTextField(
        value = state.secondGoalTitle,
        onValueChange = viewModel::onSecondGoalTitle,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_goal_2)) },
    )
    OutlinedTextField(
        value = state.secondGoalStrategy,
        onValueChange = viewModel::onSecondGoalStrategy,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_strategy_2)) },
    )
    OutlinedTextField(
        value = state.blockActivity,
        onValueChange = viewModel::onBlockActivity,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_week_block)) },
        placeholder = { Text(state.alternativeHint) },
    )
    OutlinedButton(onClick = onDiscuss, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.onboarding_discuss_plan))
    }
}

@Composable
private fun ChallengeSetupPage(
    state: OnboardingUiState,
    viewModel: OnboardingViewModel,
    onDiscuss: () -> Unit,
    onPickApps: () -> Unit,
) {
    Text(stringResource(R.string.onboarding_challenge_setup_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_challenge_setup_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    OutlinedTextField(
        value = state.rulesText,
        onValueChange = viewModel::onRules,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.challenge_rules_title)) },
        minLines = 4,
    )
    OutlinedTextField(
        value = state.exceptionsText,
        onValueChange = viewModel::onExceptions,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_exceptions)) },
        minLines = 2,
    )
    OutlinedTextField(
        value = state.activitiesText,
        onValueChange = viewModel::onActivities,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.challenge_activities_title)) },
        minLines = 3,
    )
    OutlinedButton(onClick = onPickApps, modifier = Modifier.fillMaxWidth()) {
        Text("${stringResource(R.string.challenge_pick_apps)} (${state.limitedApps.size})")
    }
    OutlinedButton(onClick = onDiscuss, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.onboarding_discuss_challenge))
    }
}

@Composable
private fun CheckInPage(enabled: Boolean, onEnabled: (Boolean) -> Unit) {
    Text(stringResource(R.string.onboarding_checkin_title), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.onboarding_checkin_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    QuietCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.settings_coach_checkin))
            Switch(checked = enabled, onCheckedChange = onEnabled)
        }
    }
}
