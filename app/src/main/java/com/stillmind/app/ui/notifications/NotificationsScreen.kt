package com.stillmind.app.ui.notifications

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import com.stillmind.app.domain.DigestSchedule
import com.stillmind.app.domain.DigestSummary
import com.stillmind.app.domain.LatestDigest
import com.stillmind.app.domain.QuietHoursLogic
import com.stillmind.app.domain.QuietHoursWindow
import com.stillmind.app.ui.components.AppPickerDialog
import com.stillmind.app.ui.components.PermissionBanner
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.ScreenHeader
import com.stillmind.app.ui.components.TimeRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(viewModel: NotificationsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showApps by remember { mutableStateOf(false) }
    var editingStart by remember { mutableStateOf(false) }
    var editingEnd by remember { mutableStateOf(false) }
    var editingDigestTime by remember { mutableStateOf(false) }
    var digestItemsExpanded by remember { mutableStateOf(false) }
    var editingQuietWindow by remember { mutableStateOf<QuietHoursWindow?>(null) }
    var creatingQuietWindow by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermission()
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
            title = stringResource(R.string.notifications_title),
            subtitle = stringResource(R.string.notifications_subtitle),
        )
        PermissionBanner(
            message = if (state.listenerGranted) {
                stringResource(R.string.notifications_permission_granted)
            } else {
                stringResource(R.string.notifications_permission_missing)
            },
            actionLabel = stringResource(R.string.notifications_open_access),
            granted = state.listenerGranted,
            onAction = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
        )
        QuietCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.notifications_filter_enabled))
                Switch(checked = state.filter.enabled, onCheckedChange = viewModel::setFilterEnabled)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.notifications_schedule_enabled))
                Switch(checked = state.filter.scheduleEnabled, onCheckedChange = viewModel::setScheduleEnabled)
            }
            if (state.filter.scheduleEnabled) {
                Spacer(Modifier.height(12.dp))
                TimeRow(
                    label = stringResource(R.string.notifications_schedule_start),
                    value = formatMinutes(state.filter.startMinutes),
                    onClick = { editingStart = true },
                )
                Spacer(Modifier.height(8.dp))
                TimeRow(
                    label = stringResource(R.string.notifications_schedule_end),
                    value = formatMinutes(state.filter.endMinutes),
                    onClick = { editingEnd = true },
                )
            }
        }
        QuietCard {
            Text(stringResource(R.string.notifications_noisy_apps), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (state.filter.noisyPackages.isEmpty()) {
                Text(
                    stringResource(R.string.notifications_no_apps),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.filter.noisyPackages.forEach { pkg ->
                    val label = state.installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                    Text("• $label")
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { showApps = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.notifications_pick_apps))
            }
        }
        QuietHoursCard(
            state = state,
            onEnabledChange = viewModel::setQuietHoursEnabled,
            onAllowWhitelistedChange = viewModel::setQuietHoursAllowWhitelistedApps,
            onWindowEnabledChange = viewModel::setQuietHoursWindowEnabled,
            onEditWindow = { editingQuietWindow = it },
            onAddWindow = { creatingQuietWindow = true },
        )
        DigestCard(
            state = state,
            itemsExpanded = digestItemsExpanded,
            onToggleExpanded = { digestItemsExpanded = !digestItemsExpanded },
            onEnabledChange = viewModel::setDigestEnabled,
            onPreset = { hour -> viewModel.setDigestTime(hour, 0) },
            onPickTime = { editingDigestTime = true },
            onCompile = viewModel::compileDigestNow,
            onClear = viewModel::clearDigestQueue,
        )
        QuietCard {
            Text(stringResource(R.string.notifications_log_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (state.groups.isEmpty()) {
                Text(
                    stringResource(R.string.notifications_digest_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.groups.forEach { group ->
                    CapturedGroup(group)
                }
            }
            if (state.groups.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = viewModel::clearCaptured, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.notifications_clear))
                }
            }
        }
    }

    if (showApps) {
        AppPickerDialog(
            apps = state.installedApps,
            initiallySelected = state.filter.noisyPackages,
            onDismiss = { showApps = false },
            onConfirm = {
                viewModel.setNoisyPackages(it)
                showApps = false
            },
        )
    }

    if (editingStart) {
        TimePickerDialog(
            initialMinutes = state.filter.startMinutes,
            onDismiss = { editingStart = false },
            onConfirm = { minutes ->
                viewModel.setSchedule(minutes, state.filter.endMinutes)
                editingStart = false
            },
        )
    }
    if (editingEnd) {
        TimePickerDialog(
            initialMinutes = state.filter.endMinutes,
            onDismiss = { editingEnd = false },
            onConfirm = { minutes ->
                viewModel.setSchedule(state.filter.startMinutes, minutes)
                editingEnd = false
            },
        )
    }
    if (editingDigestTime) {
        TimePickerDialog(
            initialMinutes = state.digest.hour * 60 + state.digest.minute,
            onDismiss = { editingDigestTime = false },
            onConfirm = { minutes ->
                viewModel.setDigestTime(minutes / 60, minutes % 60)
                editingDigestTime = false
            },
        )
    }
    editingQuietWindow?.let { window ->
        QuietHoursWindowDialog(
            initial = window,
            isNew = false,
            onDismiss = { editingQuietWindow = null },
            onSave = {
                viewModel.saveQuietHoursWindow(it)
                editingQuietWindow = null
            },
            onDelete = if (window.isCustom) {
                {
                    viewModel.deleteQuietHoursWindow(window.id)
                    editingQuietWindow = null
                }
            } else {
                null
            },
        )
    }
    if (creatingQuietWindow) {
        QuietHoursWindowDialog(
            initial = QuietHoursLogic.newCustomWindow(),
            isNew = true,
            onDismiss = { creatingQuietWindow = false },
            onSave = {
                viewModel.saveQuietHoursWindow(it)
                creatingQuietWindow = false
            },
            onDelete = null,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun DigestCard(
    state: NotificationsUiState,
    itemsExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onPreset: (Int) -> Unit,
    onPickTime: () -> Unit,
    onCompile: () -> Unit,
    onClear: () -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.notifications_digest_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.digest_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.digest_enabled))
            Switch(checked = state.digest.enabled, onCheckedChange = onEnabledChange)
        }
        Spacer(Modifier.height(12.dp))
        TimeRow(
            label = stringResource(R.string.digest_delivery_time),
            value = formatMinutes(state.digest.hour * 60 + state.digest.minute),
            onClick = onPickTime,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DigestSchedule.PRESET_HOURS.forEach { hour ->
                val selected = state.digest.hour == hour && state.digest.minute == 0
                FilterChip(
                    selected = selected,
                    onClick = { onPreset(hour) },
                    label = { Text(formatMinutes(hour * 60)) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (state.digestQueue.isEmpty()) {
                stringResource(R.string.digest_queue_empty)
            } else {
                stringResource(R.string.digest_queue_count, state.digestQueue.size)
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onCompile,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.digestLoading,
        ) {
            if (state.digestLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.notifications_digest_loading))
            } else {
                Text(stringResource(R.string.digest_compile_now))
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onClear,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.digestQueue.isNotEmpty() && !state.digestLoading,
        ) {
            Text(stringResource(R.string.digest_clear))
        }
        state.digestStatus?.let { status ->
            Spacer(Modifier.height(8.dp))
            Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.latestDigest?.let { digest ->
            Spacer(Modifier.height(16.dp))
            LatestDigestSection(
                digest = digest,
                expanded = itemsExpanded,
                onToggleExpanded = onToggleExpanded,
            )
        }
    }
}

@Composable
private fun LatestDigestSection(
    digest: LatestDigest,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    val stamp = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(digest.generatedAt).atZone(ZoneId.systemDefault()))
    Text(stringResource(R.string.digest_latest_title), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
    Text(
        stringResource(R.string.digest_latest_meta, stamp, digest.itemCount),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        if (digest.fromAi) stringResource(R.string.ai_badge) else stringResource(R.string.digest_local_badge),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(8.dp))
    Text(digest.summary)
    if (digest.items.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onToggleExpanded) {
            Text(
                if (expanded) {
                    stringResource(R.string.digest_hide_items)
                } else {
                    stringResource(R.string.digest_show_items)
                },
            )
        }
        if (expanded) {
            DigestSummary.groups(digest.items).forEach { group ->
                CapturedGroup(group)
            }
        }
    }
}

@Composable
private fun CapturedGroup(group: com.stillmind.app.domain.NotificationGroup) {
    Text(
        "${group.appLabel} · ${stringResource(R.string.notifications_group_count, group.items.size)}",
        style = MaterialTheme.typography.titleSmall,
    )
    group.items.take(8).forEach { item ->
        val stamp = DateTimeFormatter.ofPattern("HH:mm")
            .format(Instant.ofEpochMilli(item.postedAt).atZone(ZoneId.systemDefault()))
        Text(
            "${item.title.ifBlank { item.appLabel }} — ${item.text}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.notifications_captured_at, stamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(8.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = true,
    )
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            androidx.compose.material3.TextButton(
                onClick = { onConfirm(pickerState.hour * 60 + pickerState.minute) },
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.challenge_cancel))
            }
        },
        text = { TimePicker(state = pickerState) },
    )
}

private fun formatMinutes(total: Int): String {
    val hour = total / 60
    val minute = total % 60
    return "%02d:%02d".format(hour, minute)
}
