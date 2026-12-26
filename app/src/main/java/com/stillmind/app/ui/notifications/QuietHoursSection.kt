package com.stillmind.app.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stillmind.app.R
import com.stillmind.app.domain.QuietHoursLogic
import com.stillmind.app.domain.QuietHoursPreset
import com.stillmind.app.domain.QuietHoursStatus
import com.stillmind.app.domain.QuietHoursWindow
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.TimeRow
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuietHoursCard(
    state: NotificationsUiState,
    onEnabledChange: (Boolean) -> Unit,
    onAllowWhitelistedChange: (Boolean) -> Unit,
    onWindowEnabledChange: (String, Boolean) -> Unit,
    onEditWindow: (QuietHoursWindow) -> Unit,
    onAddWindow: () -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.quiet_hours_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.quiet_hours_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.quiet_hours_enabled),
                modifier = Modifier.weight(1f),
            )
            Switch(checked = state.quietHours.enabled, onCheckedChange = onEnabledChange)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = quietHoursStatusLabel(state.quietHoursStatus),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        state.quietHours.windows.forEach { window ->
            QuietHoursWindowRow(
                window = window,
                onEnabledChange = { onWindowEnabledChange(window.id, it) },
                onClick = { onEditWindow(window) },
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(onClick = onAddWindow, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.quiet_hours_add_window))
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.quiet_hours_allow_whitelisted))
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.quiet_hours_allow_whitelisted_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.quietHours.allowWhitelistedApps,
                onCheckedChange = onAllowWhitelistedChange,
            )
        }
    }
}

@Composable
private fun QuietHoursWindowRow(
    window: QuietHoursWindow,
    onEnabledChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(quietHoursWindowName(window), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                stringResource(
                    R.string.quiet_hours_window_meta,
                    formatClock(window.startHour, window.startMinute),
                    formatClock(window.endHour, window.endMinute),
                    quietHoursDaysSummary(window.daysOfWeek),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = window.enabled, onCheckedChange = onEnabledChange)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QuietHoursWindowDialog(
    initial: QuietHoursWindow,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (QuietHoursWindow) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var startMinutes by remember(initial.id) { mutableStateOf(initial.startMinutes) }
    var endMinutes by remember(initial.id) { mutableStateOf(initial.endMinutes) }
    var days by remember(initial.id) { mutableStateOf(initial.daysOfWeek) }
    var editingStart by remember { mutableStateOf(false) }
    var editingEnd by remember { mutableStateOf(false) }
    val defaultName = quietHoursDefaultName(initial.preset)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isNew) R.string.quiet_hours_new_window else R.string.quiet_hours_edit_window,
                ),
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name.ifBlank { defaultName },
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.quiet_hours_window_name)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                TimeRow(
                    label = stringResource(R.string.quiet_hours_start),
                    value = formatMinutesClock(startMinutes),
                    onClick = { editingStart = true },
                )
                Spacer(Modifier.height(8.dp))
                TimeRow(
                    label = stringResource(R.string.quiet_hours_end),
                    value = formatMinutesClock(endMinutes),
                    onClick = { editingEnd = true },
                )
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.quiet_hours_days), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day.value in days
                        FilterChip(
                            selected = selected,
                            onClick = {
                                days = if (selected) days - day.value else days + day.value
                            },
                            label = { Text(quietHoursDayLabel(day.value)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val resolvedName = name.trim().ifBlank { defaultName }
                    val storedName = if (initial.preset != QuietHoursPreset.CUSTOM && resolvedName == defaultName) {
                        ""
                    } else {
                        resolvedName
                    }
                    onSave(
                        initial.copy(
                            name = storedName,
                            startHour = startMinutes / 60,
                            startMinute = startMinutes % 60,
                            endHour = endMinutes / 60,
                            endMinute = endMinutes % 60,
                            daysOfWeek = days.ifEmpty { QuietHoursLogic.ALL_DAYS },
                        ),
                    )
                },
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.quiet_hours_delete))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.challenge_cancel))
                }
            }
        },
    )

    if (editingStart) {
        TimePickerDialog(
            initialMinutes = startMinutes,
            onDismiss = { editingStart = false },
            onConfirm = { minutes ->
                startMinutes = minutes
                editingStart = false
            },
        )
    }
    if (editingEnd) {
        TimePickerDialog(
            initialMinutes = endMinutes,
            onDismiss = { editingEnd = false },
            onConfirm = { minutes ->
                endMinutes = minutes
                editingEnd = false
            },
        )
    }
}

@Composable
fun quietHoursWindowName(window: QuietHoursWindow): String {
    if (window.name.isNotBlank()) return window.name
    return quietHoursDefaultName(window.preset)
}

@Composable
fun quietHoursDefaultName(preset: QuietHoursPreset): String = when (preset) {
    QuietHoursPreset.MORNING_FOCUS -> stringResource(R.string.quiet_hours_preset_morning)
    QuietHoursPreset.SLEEP_NIGHT -> stringResource(R.string.quiet_hours_preset_sleep)
    QuietHoursPreset.CUSTOM -> stringResource(R.string.quiet_hours_preset_custom)
}

@Composable
private fun quietHoursStatusLabel(status: QuietHoursStatus): String {
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    return when (status) {
        QuietHoursStatus.Off -> stringResource(R.string.quiet_hours_status_off)
        is QuietHoursStatus.Active -> stringResource(
            R.string.quiet_hours_status_active,
            status.endsAt.format(timeFormatter),
        )
        is QuietHoursStatus.Inactive -> {
            val next = status.nextStartsAt
            if (next == null) {
                stringResource(R.string.quiet_hours_status_idle)
            } else {
                stringResource(R.string.quiet_hours_status_next, next.format(timeFormatter))
            }
        }
    }
}

@Composable
private fun quietHoursDaysSummary(days: Set<Int>): String {
    val normalized = QuietHoursLogic.normalizeDays(days)
    return when (normalized) {
        QuietHoursLogic.ALL_DAYS -> stringResource(R.string.quiet_hours_days_every)
        QuietHoursLogic.WEEKDAYS -> stringResource(R.string.quiet_hours_days_weekdays)
        setOf(DayOfWeek.SATURDAY.value, DayOfWeek.SUNDAY.value) ->
            stringResource(R.string.quiet_hours_days_weekend)
        else -> DayOfWeek.entries
            .filter { it.value in normalized }
            .map { quietHoursDayLabel(it.value) }
            .joinToString(separator = ", ")
            .ifBlank { stringResource(R.string.quiet_hours_days_none) }
    }
}

@Composable
private fun quietHoursDayLabel(day: Int): String = when (day) {
    DayOfWeek.MONDAY.value -> stringResource(R.string.quiet_hours_day_mon)
    DayOfWeek.TUESDAY.value -> stringResource(R.string.quiet_hours_day_tue)
    DayOfWeek.WEDNESDAY.value -> stringResource(R.string.quiet_hours_day_wed)
    DayOfWeek.THURSDAY.value -> stringResource(R.string.quiet_hours_day_thu)
    DayOfWeek.FRIDAY.value -> stringResource(R.string.quiet_hours_day_fri)
    DayOfWeek.SATURDAY.value -> stringResource(R.string.quiet_hours_day_sat)
    else -> stringResource(R.string.quiet_hours_day_sun)
}

private fun formatClock(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

private fun formatMinutesClock(total: Int): String = formatClock(total / 60, total % 60)
