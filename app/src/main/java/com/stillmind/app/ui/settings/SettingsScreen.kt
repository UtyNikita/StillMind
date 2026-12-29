package com.stillmind.app.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.BuildConfig
import com.stillmind.app.R
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.AppLanguage
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.ScreenHeader
import com.stillmind.app.ui.components.TimeRow
import com.stillmind.app.ui.notifications.TimePickerDialog

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onShowIntroduction: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var editing by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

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
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.settings_title),
            subtitle = stringResource(R.string.settings_subtitle),
        )
        QuietCard {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.settings_language_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            AppLanguage.entries.forEach { language ->
                LanguageOption(
                    label = languageLabel(language),
                    selected = state.language == language,
                    onClick = { viewModel.setLanguage(language) },
                )
            }
        }

        QuietCard {
            Text(stringResource(R.string.settings_api_section), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.settings_model, state.model),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_ai_source, aiSourceLabel(state.aiSource)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            ApiKeyStatus(
                hasApiKey = state.hasApiKey,
                mask = state.apiKeyMask,
                aiSource = state.aiSource,
            )
            if (state.aiSource == AiSource.OFFLINE) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.settings_demo_mode),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (state.aiSource == AiSource.STILLMIND_SERVER) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.settings_ai_server_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.apiKeyDraft,
                onValueChange = viewModel::onApiKeyDraftChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_api_key)) },
                placeholder = {
                    Text(
                        stringResource(
                            if (state.hasApiKey) {
                                R.string.settings_api_replace_hint
                            } else {
                                R.string.settings_api_key_hint
                            },
                        ),
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = viewModel::saveApiKey,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.apiKeyDraft.isNotBlank(),
            ) {
                Text(
                    stringResource(
                        if (state.hasApiKey) R.string.settings_api_replace else R.string.settings_api_save,
                    ),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = viewModel::checkApiKey,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.checkingKey,
            ) {
                Text(
                    stringResource(
                        if (state.aiSource == AiSource.STILLMIND_SERVER) {
                            R.string.settings_ai_check_server
                        } else {
                            R.string.settings_api_check
                        },
                    ),
                )
            }
            if (state.hasApiKey) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = viewModel::clearApiKey, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.settings_api_clear))
                }
            }
            state.message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.primary)
            }
        }

        QuietCard {
            Text(stringResource(R.string.settings_coach_section), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_coach_checkin))
                Switch(checked = state.coachCheckIn.enabled, onCheckedChange = viewModel::setCoachCheckInEnabled)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_coach_checkin_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onShowIntroduction, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.settings_show_introduction))
            }
        }

        QuietCard {
            Text(stringResource(R.string.settings_reminders), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_reminders_enabled))
                Switch(checked = state.reminders.enabled, onCheckedChange = viewModel::setRemindersEnabled)
            }
            Spacer(Modifier.height(12.dp))
            TimeRow(
                label = stringResource(R.string.settings_morning),
                value = stringResource(R.string.settings_time_value, state.reminders.morningHour, state.reminders.morningMinute),
                onClick = { editing = "morning" },
            )
            Spacer(Modifier.height(8.dp))
            TimeRow(
                label = stringResource(R.string.settings_evening),
                value = stringResource(R.string.settings_time_value, state.reminders.eveningHour, state.reminders.eveningMinute),
                onClick = { editing = "evening" },
            )
            Spacer(Modifier.height(8.dp))
            TimeRow(
                label = stringResource(R.string.settings_digest),
                value = stringResource(R.string.settings_time_value, state.reminders.digestHour, state.reminders.digestMinute),
                onClick = { editing = "digest" },
            )
        }

        QuietCard {
            Text(stringResource(R.string.settings_permissions), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            PermissionLine(
                title = stringResource(R.string.settings_permission_notifications_listener),
                granted = state.listenerGranted,
                onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            )
            Spacer(Modifier.height(8.dp))
            PermissionLine(
                title = stringResource(R.string.settings_permission_usage),
                granted = state.usageGranted,
                onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
            )
            Spacer(Modifier.height(8.dp))
            PermissionLine(
                title = stringResource(R.string.settings_permission_accessibility),
                granted = state.accessibilityGranted,
                onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            )
            Spacer(Modifier.height(8.dp))
            PermissionLine(
                title = stringResource(R.string.settings_permission_post),
                granted = state.postGranted,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }

        QuietCard {
            Text(stringResource(R.string.settings_updates_section), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = viewModel::checkForUpdates,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.checkingUpdate,
            ) {
                if (state.checkingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_checking_updates))
                } else {
                    Text(stringResource(R.string.settings_check_updates))
                }
            }
            state.updateStatus?.let { status ->
                Spacer(Modifier.height(8.dp))
                Text(status, color = MaterialTheme.colorScheme.primary)
            }
            state.updateNotes?.let { notes ->
                Spacer(Modifier.height(8.dp))
                Text(
                    notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.updateDownloadUrl?.let { downloadUrl ->
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (!openHttpsUrl(context, downloadUrl)) viewModel.onUpdateLinkFailed()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.settings_download_apk)) }
            }
            val releasePageUrl = state.updateReleasePageUrl
            if (releasePageUrl != null && releasePageUrl != state.updateDownloadUrl) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        if (!openHttpsUrl(context, releasePageUrl)) viewModel.onUpdateLinkFailed()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.settings_open_release)) }
            }
        }
    }

    editing?.let { which ->
        val initial = when (which) {
            "morning" -> state.reminders.morningHour * 60 + state.reminders.morningMinute
            "evening" -> state.reminders.eveningHour * 60 + state.reminders.eveningMinute
            else -> state.reminders.digestHour * 60 + state.reminders.digestMinute
        }
        TimePickerDialog(
            initialMinutes = initial,
            onDismiss = { editing = null },
            onConfirm = { minutes ->
                val hour = minutes / 60
                val minute = minutes % 60
                when (which) {
                    "morning" -> viewModel.setMorning(hour, minute)
                    "evening" -> viewModel.setEvening(hour, minute)
                    else -> viewModel.setDigest(hour, minute)
                }
                editing = null
            },
        )
    }
}

@Composable
private fun aiSourceLabel(source: AiSource): String = stringResource(
    when (source) {
        AiSource.STILLMIND_SERVER -> R.string.settings_ai_source_server
        AiSource.USER_KEY -> R.string.settings_ai_source_key
        AiSource.OFFLINE -> R.string.settings_ai_source_offline
    },
)

@Composable
private fun ApiKeyStatus(hasApiKey: Boolean, mask: String?, aiSource: AiSource) {
    val background = if (hasApiKey || aiSource == AiSource.STILLMIND_SERVER) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val titleColor = if (hasApiKey || aiSource == AiSource.STILLMIND_SERVER) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(
                when {
                    hasApiKey -> R.string.settings_api_status_saved
                    aiSource == AiSource.STILLMIND_SERVER -> R.string.settings_api_status_server
                    else -> R.string.settings_api_status_missing
                },
            ),
            style = MaterialTheme.typography.titleSmall,
            color = titleColor,
        )
        if (hasApiKey && !mask.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.settings_api_saved_mask, mask),
                style = MaterialTheme.typography.bodySmall,
                color = titleColor,
            )
        }
    }
}

@Composable
private fun languageLabel(language: AppLanguage): String = when (language) {
    AppLanguage.SYSTEM -> stringResource(R.string.settings_language_system)
    AppLanguage.RUSSIAN -> stringResource(R.string.settings_language_ru)
    AppLanguage.ENGLISH -> stringResource(R.string.settings_language_en)
    AppLanguage.GERMAN -> stringResource(R.string.settings_language_de)
}

@Composable
private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun PermissionLine(title: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title)
            Text(
                if (granted) stringResource(R.string.settings_permission_on) else stringResource(R.string.settings_permission_off),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onClick) {
            Text(if (granted) stringResource(R.string.settings_open) else stringResource(R.string.settings_grant))
        }
    }
}

private fun openHttpsUrl(context: Context, url: String): Boolean {
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }
}
