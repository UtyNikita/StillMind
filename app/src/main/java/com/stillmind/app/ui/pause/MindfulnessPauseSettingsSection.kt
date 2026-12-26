package com.stillmind.app.ui.pause

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.stillmind.app.R
import com.stillmind.app.domain.MindfulnessPauseLogic
import com.stillmind.app.ui.components.AppPickerDialog
import com.stillmind.app.ui.components.QuietCard

@Composable
fun MindfulnessPauseSettingsSection(viewModel: MindfulnessPauseViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showApps by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    QuietCard {
        Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.pause_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.pause_enabled),
                modifier = Modifier.weight(1f),
            )
            Switch(checked = state.pause.enabled, onCheckedChange = viewModel::setEnabled)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (state.accessibilityGranted) {
                stringResource(R.string.pause_accessibility_on)
            } else {
                stringResource(R.string.pause_accessibility_off)
            },
            color = if (state.accessibilityGranted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.pause_open_accessibility))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.pause_restricted_settings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    QuietCard {
        Text(stringResource(R.string.pause_apps_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (state.pause.monitoredPackages.isEmpty()) {
            Text(
                stringResource(R.string.pause_no_apps),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.pause.monitoredPackages.forEach { pkg ->
                val label = state.installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                Text("• $label")
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { showApps = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.pause_pick_apps))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.pause_duration_title), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MindfulnessPauseLogic.PAUSE_DURATION_OPTIONS.forEach { seconds ->
                FilterChip(
                    selected = state.pause.pauseDurationSeconds == seconds,
                    onClick = { viewModel.setPauseDurationSeconds(seconds) },
                    label = { Text(stringResource(R.string.pause_duration_seconds, seconds)) },
                )
            }
        }
    }

    QuietCard {
        Text(stringResource(R.string.pause_today_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.pause_today_intercepted, state.pause.totalAttemptsToday))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.pause_today_saved, state.pause.preventedCount))
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.pause_today_continued, state.pause.continuedCount),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showApps) {
        AppPickerDialog(
            apps = state.installedApps,
            initiallySelected = state.pause.monitoredPackages,
            title = stringResource(R.string.pause_pick_apps),
            onDismiss = { showApps = false },
            onConfirm = {
                viewModel.setMonitoredPackages(it)
                showApps = false
            },
        )
    }
}
