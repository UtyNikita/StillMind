package com.stillmind.app.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stillmind.app.R
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.domain.TriggerLogEntry
import com.stillmind.app.ui.components.QuietCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TriggerLogCard(
    state: ScreenTimeUiState,
    onLog: (RelapseTrigger) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.trigger_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.trigger_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RelapseTrigger.entries.forEach { trigger ->
                FilterChip(
                    selected = false,
                    onClick = { onLog(trigger) },
                    label = { Text(triggerLabel(trigger)) },
                )
            }
        }

        val confirmation = state.lastLoggedTrigger
        if (confirmation != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.trigger_logged, triggerLabel(confirmation)),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onUndo) {
                    Text(stringResource(R.string.trigger_undo))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (state.triggerTodayCount == 0 && state.triggerWeekTotal == 0) {
            Text(
                stringResource(R.string.trigger_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.trigger_today_count, state.triggerTodayCount))
            state.triggerTopWeek?.let { top ->
                Text(
                    stringResource(R.string.trigger_week_top, triggerLabel(top)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.triggerPeakTime?.let { peak ->
                Text(
                    stringResource(R.string.trigger_peak_time, stringResource(timeOfDayLabelRes(peak))),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            TriggerBreakdown(
                counts = if (state.triggerTodayCount > 0) state.triggerTodayCounts else state.triggerWeekCounts,
            )
            if (state.triggerRecent.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.trigger_recent_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.triggerRecent.forEach { entry ->
                    RecentTriggerRow(entry)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.trigger_clear))
                }
            }
        }
    }
}

@Composable
private fun TriggerBreakdown(counts: Map<RelapseTrigger, Int>) {
    val max = (counts.values.maxOrNull() ?: 0).coerceAtLeast(1)
    RelapseTrigger.entries.forEach { trigger ->
        val count = counts[trigger] ?: 0
        if (count <= 0) return@forEach
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                triggerLabel(trigger),
                modifier = Modifier.width(120.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(count.toFloat() / max.toFloat())
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            Text(
                stringResource(R.string.trigger_count_value, count),
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun RecentTriggerRow(entry: TriggerLogEntry) {
    val time = Instant.ofEpochMilli(entry.timestampMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(triggerLabel(entry.trigger))
        Text(
            stringResource(R.string.trigger_recent_time, time),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
