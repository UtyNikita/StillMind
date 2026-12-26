package com.stillmind.app.ui.challenge

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stillmind.app.R
import com.stillmind.app.domain.ReintroductionDecision
import com.stillmind.app.domain.ReintroductionProtocolLogic
import com.stillmind.app.domain.ReintroductionReadiness
import com.stillmind.app.domain.ServiceReintroductionRule
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.util.AppLocale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReintroductionProtocolSection(
    state: ChallengeUiState,
    viewModel: ChallengeViewModel,
) {
    val context = LocalContext.current
    var editor by remember { mutableStateOf<RuleEditor?>(null) }
    var pendingDelete by remember { mutableStateOf<ServiceReintroductionRule?>(null) }
    val remainingSuggestions = ReintroductionProtocolLogic.remainingSuggestions(state.reintroductionRules) { suggested ->
        suggestedServiceLabel(context, suggested)
    }

    QuietCard {
        Text(stringResource(R.string.reintro_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.reintro_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        ReadinessBadge(
            readiness = state.reintroductionReadiness,
            currentDay = state.snapshot.currentDay,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                R.string.reintro_counts,
                state.reintroductionCounts.reintroduced,
                state.reintroductionCounts.dropped,
                state.reintroductionCounts.undecided,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.reintroductionRules.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.reintro_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(12.dp))
            state.reintroductionRules.forEach { rule ->
                RuleRow(
                    rule = rule,
                    onEdit = { editor = RuleEditor.Edit(rule) },
                    onDelete = { pendingDelete = rule },
                )
            }
        }

        if (remainingSuggestions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.reintro_quick_add),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                remainingSuggestions.forEach { suggested ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val added = viewModel.quickAddReintroductionService(suggested.canonicalName)
                            if (added != null) editor = RuleEditor.Edit(added)
                        },
                        label = { Text(suggestedServiceLabel(suggested)) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { editor = RuleEditor.Add },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.reintro_add))
        }

        if (state.reintroductionRules.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    copyRulesToClipboard(context, viewModel.rulesSummary())
                    viewModel.markRulesCopied()
                    val localized = AppLocale.wrap(context)
                    Toast.makeText(
                        localized,
                        localized.getString(R.string.reintro_copied),
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.reintro_copy))
            }
            if (state.copyConfirmed) {
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.reintro_copied),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = viewModel::requestRuleCheck,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.ruleCheckLoading,
            ) {
                Text(stringResource(R.string.reintro_ai_check))
            }
        }
    }

    editor?.let { current ->
        RuleEditorDialog(
            editor = current,
            onDismiss = { editor = null },
            onSave = { name, value, bestWay, usage, decision ->
                val saved = when (current) {
                    RuleEditor.Add -> viewModel.addReintroductionRule(name, value, bestWay, usage, decision) != null
                    is RuleEditor.Edit -> viewModel.updateReintroductionRule(
                        current.rule.id,
                        name,
                        value,
                        bestWay,
                        usage,
                        decision,
                    )
                }
                if (saved) editor = null
            },
        )
    }

    pendingDelete?.let { rule ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.reintro_delete_title)) },
            text = { Text(stringResource(R.string.reintro_delete_body, displayServiceName(rule.serviceName))) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteReintroductionRule(rule.id)
                        pendingDelete = null
                    },
                ) { Text(stringResource(R.string.reintro_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.challenge_cancel))
                }
            },
        )
    }

    if (state.ruleCheckVisible) {
        AlertDialog(
            onDismissRequest = viewModel::closeRuleCheck,
            title = { Text(stringResource(R.string.reintro_ai_check_title)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (!state.ruleCheckLoading && state.ruleCheckText.isNotBlank()) {
                        Text(
                            if (state.ruleCheckFromAi) {
                                stringResource(R.string.ai_badge)
                            } else {
                                stringResource(R.string.demo_badge)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(
                        if (state.ruleCheckLoading) {
                            stringResource(R.string.reintro_ai_check_loading)
                        } else {
                            state.ruleCheckText
                        },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::closeRuleCheck) {
                    Text(stringResource(R.string.challenge_pause_close))
                }
            },
        )
    }
}

@Composable
private fun ReadinessBadge(
    readiness: ReintroductionReadiness,
    currentDay: Int,
) {
    val ready = readiness == ReintroductionReadiness.READY
    val background = if (ready) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (ready) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            stringResource(reintroductionReadinessLabelRes(readiness)),
            color = content,
            style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.reintro_day_progress, currentDay.coerceAtLeast(0)),
            color = content,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun RuleRow(
    rule: ServiceReintroductionRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(displayServiceName(rule.serviceName), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            DecisionChip(rule.decision)
        }
        val preview = rule.usageRule.ifBlank {
            if (rule.decision == ReintroductionDecision.DROP) {
                stringResource(R.string.reintro_preview_dropped)
            } else {
                stringResource(R.string.reintro_preview_empty)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            preview,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onEdit) { Text(stringResource(R.string.reintro_edit)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.reintro_delete)) }
        }
    }
}

@Composable
private fun DecisionChip(decision: ReintroductionDecision) {
    val (background, content) = decisionColors(decision)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            reintroductionDecisionLabel(decision),
            color = content,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun decisionColors(decision: ReintroductionDecision): Pair<Color, Color> = when (decision) {
    ReintroductionDecision.REINTRODUCE ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    ReintroductionDecision.DROP ->
        MaterialTheme.colorScheme.error.copy(alpha = 0.16f) to MaterialTheme.colorScheme.error
    ReintroductionDecision.UNDECIDED ->
        MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}

private sealed class RuleEditor {
    data object Add : RuleEditor()
    data class Edit(val rule: ServiceReintroductionRule) : RuleEditor()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorDialog(
    editor: RuleEditor,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean, String, ReintroductionDecision) -> Unit,
) {
    val initial = (editor as? RuleEditor.Edit)?.rule
    val initialName = initial?.let { displayServiceName(it.serviceName) }.orEmpty()
    var name by remember(editor) { mutableStateOf(initialName) }
    var valueServed by remember(editor) { mutableStateOf(initial?.valueServed.orEmpty()) }
    var isBestWay by remember(editor) { mutableStateOf(initial?.isBestWay ?: true) }
    var usageRule by remember(editor) { mutableStateOf(initial?.usageRule.orEmpty()) }
    var decision by remember(editor) { mutableStateOf(initial?.decision ?: ReintroductionDecision.UNDECIDED) }
    val canSave = name.trim().isNotEmpty() &&
        (decision != ReintroductionDecision.REINTRODUCE || usageRule.trim().isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor is RuleEditor.Edit) R.string.reintro_edit_title else R.string.reintro_add_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reintro_name_label)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = valueServed,
                    onValueChange = { valueServed = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reintro_q1_label)) },
                    placeholder = { Text(stringResource(R.string.reintro_q1_hint)) },
                    minLines = 2,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.reintro_q2_label),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(checked = isBestWay, onCheckedChange = { isBestWay = it })
                }
                Text(
                    stringResource(if (isBestWay) R.string.reintro_q2_yes else R.string.reintro_q2_no),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (!isBestWay) {
                    Text(
                        stringResource(R.string.reintro_q2_hint),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedTextField(
                    value = usageRule,
                    onValueChange = { usageRule = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.reintro_q3_label)) },
                    placeholder = { Text(stringResource(R.string.reintro_q3_hint)) },
                    minLines = 2,
                )
                Text(stringResource(R.string.reintro_decision_label), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReintroductionDecision.entries.forEach { option ->
                        FilterChip(
                            selected = decision == option,
                            onClick = { decision = option },
                            label = { Text(reintroductionDecisionLabel(option)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, valueServed, isBestWay, usageRule, decision) },
                enabled = canSave,
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )
}

private fun copyRulesToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("stillmind-rules", text))
}
