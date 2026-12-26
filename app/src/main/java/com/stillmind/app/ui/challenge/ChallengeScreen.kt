package com.stillmind.app.ui.challenge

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.R
import com.stillmind.app.domain.ChallengePhase
import com.stillmind.app.ui.components.AppPickerDialog
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.ScreenHeader
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun ChallengeScreen(viewModel: ChallengeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot = state.snapshot
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshAlternatives()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            viewModel.consumeMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.challenge_title),
            subtitle = stringResource(R.string.challenge_subtitle),
        )

        when (snapshot.phase) {
            ChallengePhase.NOT_CONFIGURED -> {
                QuietCard {
                    Text(stringResource(R.string.challenge_empty_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.challenge_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = viewModel::openSetup, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.challenge_start))
                    }
                }
            }
            else -> ChallengeDashboard(state, viewModel)
        }

        ReintroductionProtocolSection(state, viewModel)

        OfflineAlternativesSection(state, viewModel)
    }

    if (state.setupVisible) {
        ChallengeSetupDialog(
            initial = snapshot.config,
            defaultRules = viewModel.defaultRules(),
            defaultActivities = viewModel.defaultActivities(),
            apps = state.installedApps,
            onDismiss = viewModel::closeSetup,
            onSave = viewModel::saveChallenge,
        )
    }

    if (state.pauseVisible) {
        AlertDialog(
            onDismissRequest = viewModel::closePause,
            title = { Text(stringResource(R.string.challenge_pause_title)) },
            text = {
                Text(
                    if (state.pauseLoading) stringResource(R.string.challenge_pause_loading) else state.pauseText,
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::closePause) {
                    Text(stringResource(R.string.challenge_pause_close))
                }
            },
        )
    }
}

@Composable
private fun ChallengeDashboard(state: ChallengeUiState, viewModel: ChallengeViewModel) {
    val snapshot = state.snapshot
    val config = snapshot.config ?: return
    var kept by remember(snapshot.todayCheckIn) { mutableStateOf(snapshot.todayCheckIn?.keptRules ?: true) }
    var note by remember(snapshot.todayCheckIn) { mutableStateOf(snapshot.todayCheckIn?.note.orEmpty()) }

    QuietCard {
        val dayText = when (snapshot.phase) {
            ChallengePhase.NOT_STARTED -> stringResource(
                R.string.challenge_day_pending,
                config.startDate.format(DateTimeFormatter.ISO_DATE),
            )
            ChallengePhase.COMPLETED -> stringResource(R.string.challenge_completed)
            else -> stringResource(R.string.challenge_day, snapshot.currentDay)
        }
        Text(dayText, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "${stringResource(R.string.challenge_streak)}: ${stringResource(R.string.challenge_streak_value, snapshot.streak)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (snapshot.phase == ChallengePhase.COMPLETED) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.challenge_completed_body))
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = viewModel::requestPause, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.challenge_pause))
        }
    }

    if (snapshot.phase == ChallengePhase.ACTIVE) {
        QuietCard {
            Text(stringResource(R.string.challenge_checkin_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            val status = when {
                snapshot.todayCheckIn == null -> stringResource(R.string.challenge_status_none)
                snapshot.todayCheckIn.keptRules -> stringResource(R.string.challenge_status_kept)
                else -> stringResource(R.string.challenge_status_slipped)
            }
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = kept,
                    onClick = { kept = true },
                    label = { Text(stringResource(R.string.challenge_kept)) },
                )
                FilterChip(
                    selected = !kept,
                    onClick = { kept = false },
                    label = { Text(stringResource(R.string.challenge_slipped)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.challenge_note_label)) },
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { viewModel.saveCheckIn(kept, note) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.challenge_save_checkin))
            }
        }
    }

    QuietCard {
        Text(stringResource(R.string.challenge_rules_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        config.rules.forEach { Text("• $it") }
    }
    QuietCard {
        Text(stringResource(R.string.challenge_activities_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        config.offlineActivities.forEach { Text("• $it") }
    }
    QuietCard {
        Text(stringResource(R.string.challenge_limited_apps_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (config.limitedApps.isEmpty()) {
            Text(stringResource(R.string.challenge_no_limited_apps), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            config.limitedApps.forEach { packageName ->
                val label = state.installedApps.firstOrNull { it.packageName == packageName }?.label ?: packageName
                Text("• $label")
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = viewModel::openSetup, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (snapshot.phase == ChallengePhase.COMPLETED) {
                    stringResource(R.string.challenge_restart)
                } else {
                    stringResource(R.string.challenge_edit)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChallengeSetupDialog(
    initial: com.stillmind.app.domain.ChallengeConfig?,
    defaultRules: List<String>,
    defaultActivities: List<String>,
    apps: List<com.stillmind.app.domain.InstalledApp>,
    onDismiss: () -> Unit,
    onSave: (LocalDate, String, String, List<String>) -> Unit,
) {
    var startDate by remember { mutableStateOf(initial?.startDate ?: LocalDate.now()) }
    var rules by remember { mutableStateOf((initial?.rules ?: defaultRules).joinToString("\n")) }
    var activities by remember { mutableStateOf((initial?.offlineActivities ?: defaultActivities).joinToString("\n")) }
    var limited by remember { mutableStateOf(initial?.limitedApps?.toSet() ?: emptySet()) }
    var showDate by remember { mutableStateOf(false) }
    var showApps by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.challenge_setup_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.challenge_start_date)}: $startDate")
                }
                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.challenge_rules_title)) },
                    placeholder = { Text(stringResource(R.string.challenge_rules_hint)) },
                    minLines = 4,
                )
                OutlinedTextField(
                    value = activities,
                    onValueChange = { activities = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.challenge_activities_title)) },
                    placeholder = { Text(stringResource(R.string.challenge_activities_hint)) },
                    minLines = 4,
                )
                OutlinedButton(onClick = { showApps = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${stringResource(R.string.challenge_pick_apps)} (${limited.size})")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(startDate, rules, activities, limited.toList()) }) {
                Text(stringResource(R.string.challenge_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )

    if (showDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = startDate.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            startDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        showDate = false
                    },
                ) { Text(stringResource(R.string.challenge_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.challenge_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showApps) {
        AppPickerDialog(
            apps = apps,
            initiallySelected = limited,
            onDismiss = { showApps = false },
            onConfirm = {
                limited = it
                showApps = false
            },
        )
    }
}
