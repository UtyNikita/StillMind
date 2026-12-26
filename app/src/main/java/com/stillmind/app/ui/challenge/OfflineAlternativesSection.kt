package com.stillmind.app.ui.challenge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.stillmind.app.domain.AlternativeCategory
import com.stillmind.app.domain.DurationBucket
import com.stillmind.app.domain.OfflineAlternative
import com.stillmind.app.ui.components.QuietCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineAlternativesSection(
    state: ChallengeUiState,
    viewModel: ChallengeViewModel,
) {
    var listExpanded by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<AlternativeEditor?>(null) }
    var pendingDelete by remember { mutableStateOf<OfflineAlternative?>(null) }

    QuietCard {
        Text(stringResource(R.string.offline_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.offline_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.offline_today_count, state.todayOfflineSwitches),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.offline_total_count, state.totalOfflineSwitches),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DurationFilterChip(
                selected = state.durationFilter == null,
                label = stringResource(R.string.offline_filter_all),
                onClick = { viewModel.setDurationFilter(null) },
            )
            DurationBucket.entries.forEach { bucket ->
                DurationFilterChip(
                    selected = state.durationFilter == bucket,
                    label = stringResource(durationLabelRes(bucket)),
                    onClick = { viewModel.setDurationFilter(bucket) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = viewModel::pickAlternative, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.offline_pick_for_me))
        }

        val suggestion = state.suggestion
        if (suggestion != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.offline_suggestion_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(alternativeTitle(suggestion), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "${stringResource(durationLabelRes(suggestion.durationBucket))} · ${stringResource(categoryLabelRes(suggestion.category))}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.doneFeedback) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.offline_done_feedback),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = viewModel::markSuggestionDone,
                    modifier = Modifier.weight(1f),
                    enabled = !state.doneFeedback,
                ) {
                    Text(stringResource(R.string.offline_done))
                }
                OutlinedButton(
                    onClick = viewModel::pickAlternative,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.offline_another))
                }
            }
        } else if (state.alternatives.none { !it.hidden }) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.offline_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { listExpanded = !listExpanded }) {
            Text(
                stringResource(
                    if (listExpanded) R.string.offline_hide_list else R.string.offline_show_list,
                ),
            )
        }

        if (listExpanded) {
            val visible = state.alternatives.filterNot { it.hidden }
            val hidden = state.alternatives.filter { it.hidden }
            if (visible.isEmpty()) {
                Text(
                    stringResource(R.string.offline_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                visible.forEach { item ->
                    AlternativeRow(
                        item = item,
                        onEdit = { editor = AlternativeEditor.Edit(item) },
                        onDelete = { pendingDelete = item },
                        onHide = { viewModel.hideAlternative(item.id) },
                    )
                }
            }
            if (hidden.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.offline_hidden_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                hidden.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(alternativeTitle(item), modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.restoreAlternative(item.id) }) {
                            Text(stringResource(R.string.offline_restore))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = { editor = AlternativeEditor.Add },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.offline_add))
        }
    }

    editor?.let { current ->
        AlternativeEditorDialog(
            editor = current,
            onDismiss = { editor = null },
            onSave = { title, duration, category ->
                when (current) {
                    AlternativeEditor.Add -> viewModel.addCustomAlternative(title, duration, category)
                    is AlternativeEditor.Edit -> viewModel.updateCustomAlternative(
                        current.item.id,
                        title,
                        duration,
                        category,
                    )
                }
                editor = null
            },
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.offline_delete_title)) },
            text = { Text(stringResource(R.string.offline_delete_body, alternativeTitle(item))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCustomAlternative(item.id)
                        pendingDelete = null
                    },
                ) { Text(stringResource(R.string.offline_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.challenge_cancel))
                }
            },
        )
    }
}

@Composable
private fun DurationFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun AlternativeRow(
    item: OfflineAlternative,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onHide: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(alternativeTitle(item), style = MaterialTheme.typography.bodyLarge)
        Text(
            "${stringResource(durationLabelRes(item.durationBucket))} · ${stringResource(categoryLabelRes(item.category))}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (item.isCustom) {
                TextButton(onClick = onEdit) { Text(stringResource(R.string.offline_edit)) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.offline_delete)) }
            } else {
                TextButton(onClick = onHide) { Text(stringResource(R.string.offline_hide)) }
            }
        }
    }
}

private sealed class AlternativeEditor {
    data object Add : AlternativeEditor()
    data class Edit(val item: OfflineAlternative) : AlternativeEditor()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlternativeEditorDialog(
    editor: AlternativeEditor,
    onDismiss: () -> Unit,
    onSave: (String, DurationBucket, AlternativeCategory) -> Unit,
) {
    val initial = (editor as? AlternativeEditor.Edit)?.item
    var title by remember(editor) { mutableStateOf(initial?.customTitle.orEmpty()) }
    var duration by remember(editor) { mutableStateOf(initial?.durationBucket ?: DurationBucket.QUICK_5_MIN) }
    var category by remember(editor) { mutableStateOf(initial?.category ?: AlternativeCategory.MIND) }
    val canSave = title.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor is AlternativeEditor.Edit) R.string.offline_edit_title else R.string.offline_add_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.offline_title_label)) },
                    singleLine = true,
                )
                Text(stringResource(R.string.offline_duration_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DurationBucket.entries.forEach { bucket ->
                        FilterChip(
                            selected = duration == bucket,
                            onClick = { duration = bucket },
                            label = { Text(stringResource(durationLabelRes(bucket))) },
                        )
                    }
                }
                Text(stringResource(R.string.offline_category_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlternativeCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(stringResource(categoryLabelRes(item))) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, duration, category) },
                enabled = canSave,
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )
}
