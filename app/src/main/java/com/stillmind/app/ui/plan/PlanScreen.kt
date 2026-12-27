package com.stillmind.app.ui.plan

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.R
import com.stillmind.app.domain.DraftLeisureBlock
import com.stillmind.app.domain.GoalProgressMode
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.SeasonalGoal
import com.stillmind.app.domain.WeeklyLeisureBlock
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.ScreenHeader
import com.stillmind.app.ui.components.TimeRow
import com.stillmind.app.ui.notifications.TimePickerDialog
import java.time.DayOfWeek
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(viewModel: PlanViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var goalEditor by remember { mutableStateOf<GoalEditor?>(null) }
    var blockEditor by remember { mutableStateOf<BlockEditor?>(null) }
    var pendingDeleteGoal by remember { mutableStateOf<SeasonalGoal?>(null) }
    var pendingDeleteBlock by remember { mutableStateOf<WeeklyLeisureBlock?>(null) }
    var strategyEditor by remember { mutableStateOf<StrategyEditor?>(null) }
    var reminderTimeVisible by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        if (state.message != null) viewModel.consumeMessage()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.plan_title),
            subtitle = stringResource(R.string.plan_subtitle),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.section == PlanSection.SEASON,
                onClick = { viewModel.setSection(PlanSection.SEASON) },
                label = { Text(stringResource(R.string.plan_section_season)) },
            )
            FilterChip(
                selected = state.section == PlanSection.WEEK,
                onClick = { viewModel.setSection(PlanSection.WEEK) },
                label = { Text(stringResource(R.string.plan_section_week)) },
            )
        }

        if (state.section == PlanSection.SEASON) {
            SeasonalPlanSection(
                state = state,
                viewModel = viewModel,
                onAddGoal = { goalEditor = GoalEditor.Add },
                onEditGoal = { goalEditor = GoalEditor.Edit(it) },
                onDeleteGoal = { pendingDeleteGoal = it },
                onAddStrategy = { strategyEditor = StrategyEditor.Add(it) },
                onEditStrategy = { goal, index, text -> strategyEditor = StrategyEditor.Edit(goal, index, text) },
            )
        } else {
            WeeklyPlanSection(
                state = state,
                viewModel = viewModel,
                onAddBlock = { date -> blockEditor = BlockEditor.Add(date) },
                onEditBlock = { blockEditor = BlockEditor.Edit(it) },
                onDeleteBlock = { pendingDeleteBlock = it },
                onPickReminderTime = { reminderTimeVisible = true },
            )
        }
    }

    goalEditor?.let { editor ->
        GoalEditorDialog(
            editor = editor,
            onDismiss = { goalEditor = null },
            onSave = { title, description, target, mode, progress ->
                val saved = when (editor) {
                    GoalEditor.Add -> viewModel.addGoal(title, description, target, mode)
                    is GoalEditor.Edit -> viewModel.updateGoal(
                        id = editor.goal.id,
                        title = title,
                        description = description,
                        strategies = editor.goal.strategies,
                        targetCount = target,
                        progressMode = mode,
                        manualProgress = progress,
                    )
                }
                if (saved) goalEditor = null
            },
        )
    }

    strategyEditor?.let { editor ->
        StrategyEditorDialog(
            editor = editor,
            onDismiss = { strategyEditor = null },
            onSave = { text ->
                when (editor) {
                    is StrategyEditor.Add -> viewModel.addStrategy(editor.goal.id, text)
                    is StrategyEditor.Edit -> viewModel.updateStrategy(editor.goal.id, editor.index, text)
                }
                strategyEditor = null
            },
        )
    }

    blockEditor?.let { editor ->
        BlockEditorDialog(
            editor = editor,
            weekDates = LeisurePlanLogic.weekDates(state.weekStart),
            goals = viewModel.currentSeasonGoals(),
            alternatives = state.alternatives,
            formatDay = viewModel::formatDay,
            onDismiss = { blockEditor = null },
            onSave = { date, hour, minute, duration, activity, goalId ->
                val saved = when (editor) {
                    is BlockEditor.Add -> viewModel.addBlock(date, hour, minute, duration, activity, goalId)
                    is BlockEditor.Edit -> viewModel.updateBlock(
                        editor.block.id,
                        date,
                        hour,
                        minute,
                        duration,
                        activity,
                        goalId,
                    )
                }
                if (saved) blockEditor = null
            },
        )
    }

    pendingDeleteGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGoal = null },
            title = { Text(stringResource(R.string.plan_goal_delete_title)) },
            text = { Text(stringResource(R.string.plan_goal_delete_body, goal.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGoal(goal.id)
                        pendingDeleteGoal = null
                    },
                ) { Text(stringResource(R.string.plan_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGoal = null }) {
                    Text(stringResource(R.string.challenge_cancel))
                }
            },
        )
    }

    pendingDeleteBlock?.let { block ->
        AlertDialog(
            onDismissRequest = { pendingDeleteBlock = null },
            title = { Text(stringResource(R.string.plan_block_delete_title)) },
            text = { Text(stringResource(R.string.plan_block_delete_body, block.activity)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBlock(block.id)
                        pendingDeleteBlock = null
                    },
                ) { Text(stringResource(R.string.plan_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBlock = null }) {
                    Text(stringResource(R.string.challenge_cancel))
                }
            },
        )
    }

    if (reminderTimeVisible) {
        TimePickerDialog(
            initialMinutes = state.reminder.hour * 60 + state.reminder.minute,
            onDismiss = { reminderTimeVisible = false },
            onConfirm = { minutes ->
                viewModel.setReminderTime(minutes / 60, minutes % 60)
                reminderTimeVisible = false
            },
        )
    }

    if (state.draftPreview.isNotEmpty() || state.draftLoading) {
        DraftPreviewDialog(
            loading = state.draftLoading,
            fromAi = state.draftFromAi,
            drafts = state.draftPreview,
            formatDay = viewModel::formatDay,
            onToggle = viewModel::toggleDraft,
            onAcceptAll = viewModel::acceptAllDrafts,
            onAcceptSelected = viewModel::acceptSelectedDrafts,
            onDismiss = viewModel::dismissDrafts,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeasonalPlanSection(
    state: PlanUiState,
    viewModel: PlanViewModel,
    onAddGoal: () -> Unit,
    onEditGoal: (SeasonalGoal) -> Unit,
    onDeleteGoal: (SeasonalGoal) -> Unit,
    onAddStrategy: (SeasonalGoal) -> Unit,
    onEditStrategy: (SeasonalGoal, Int, String) -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.plan_season_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.plan_season_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !state.viewingNextSeason,
                onClick = viewModel::showCurrentSeason,
                label = { Text(stringResource(R.string.plan_season_current)) },
            )
            FilterChip(
                selected = state.viewingNextSeason,
                onClick = viewModel::showNextSeason,
                label = { Text(stringResource(R.string.plan_season_next)) },
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            viewModel.seasonTitle(state.selectedSeason.id),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            stringResource(
                R.string.plan_season_dates,
                viewModel.formatDate(state.selectedSeason.start),
                viewModel.formatDate(state.selectedSeason.endInclusive),
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.viewingNextSeason) {
            Text(
                stringResource(R.string.plan_season_days_left, state.currentSeason.daysLeft(state.today)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                stringResource(R.string.plan_season_prepare_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.plan_goal_limit_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.seasonalPlan.goals.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.plan_goals_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.seasonalPlan.goals.forEach { goal ->
                Spacer(Modifier.height(12.dp))
                GoalCard(
                    goal = goal,
                    progressCurrent = state.goalProgress[goal.id]?.current ?: 0,
                    progressTarget = state.goalProgress[goal.id]?.target,
                    fraction = state.goalProgress[goal.id]?.fraction,
                    onEdit = { onEditGoal(goal) },
                    onDelete = { onDeleteGoal(goal) },
                    onAddStrategy = { onAddStrategy(goal) },
                    onEditStrategy = { index, text -> onEditStrategy(goal, index, text) },
                    onDeleteStrategy = { index -> viewModel.deleteStrategy(goal.id, index) },
                    onBumpProgress = { delta -> viewModel.bumpManualProgress(goal, delta) },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onAddGoal,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.seasonalPlan.goals.size < LeisurePlanLogic.MAX_GOALS,
        ) {
            Text(stringResource(R.string.plan_goal_add))
        }
        if (state.message != null) {
            Spacer(Modifier.height(8.dp))
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
    }

    QuietCard {
        Text(stringResource(R.string.plan_review_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.plan_review_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = viewModel::reviewSeason,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.reviewLoading,
        ) {
            Text(
                if (state.reviewLoading) {
                    stringResource(R.string.plan_review_loading)
                } else {
                    stringResource(R.string.plan_review_button)
                },
            )
        }
        if (state.seasonalPlan.reviewText.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (state.seasonalPlan.reviewFromAi) stringResource(R.string.ai_badge) else stringResource(R.string.demo_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Text(state.seasonalPlan.reviewText)
        }
    }
}

@Composable
private fun GoalCard(
    goal: SeasonalGoal,
    progressCurrent: Int,
    progressTarget: Int?,
    fraction: Float?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddStrategy: () -> Unit,
    onEditStrategy: (Int, String) -> Unit,
    onDeleteStrategy: (Int) -> Unit,
    onBumpProgress: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(goal.title, style = MaterialTheme.typography.titleSmall)
        if (goal.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(goal.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        if (progressTarget != null) {
            Text(
                stringResource(R.string.plan_goal_progress_target, progressCurrent, progressTarget),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                stringResource(R.string.plan_goal_progress_count, progressCurrent),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (fraction != null) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (goal.progressMode == GoalProgressMode.MANUAL) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { onBumpProgress(-1) }) { Text("−") }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.plan_goal_manual_progress, goal.manualProgress))
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { onBumpProgress(1) }) { Text("+") }
            }
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.plan_goal_progress_from_blocks),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.plan_strategies_title), style = MaterialTheme.typography.labelLarge)
        if (goal.strategies.isEmpty()) {
            Text(
                stringResource(R.string.plan_strategies_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            goal.strategies.forEachIndexed { index, strategy ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(strategy, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onEditStrategy(index, strategy) }) {
                        Text(stringResource(R.string.plan_edit))
                    }
                    TextButton(onClick = { onDeleteStrategy(index) }) {
                        Text(stringResource(R.string.plan_delete))
                    }
                }
            }
        }
        TextButton(onClick = onAddStrategy) { Text(stringResource(R.string.plan_strategy_add)) }
        Row {
            TextButton(onClick = onEdit) { Text(stringResource(R.string.plan_edit)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.plan_delete)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyPlanSection(
    state: PlanUiState,
    viewModel: PlanViewModel,
    onAddBlock: (LocalDate) -> Unit,
    onEditBlock: (WeeklyLeisureBlock) -> Unit,
    onDeleteBlock: (WeeklyLeisureBlock) -> Unit,
    onPickReminderTime: () -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.plan_week_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.plan_week_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = state.weekOffset == 0,
                onClick = viewModel::showCurrentWeek,
                label = { Text(stringResource(R.string.plan_week_current)) },
            )
            FilterChip(
                selected = state.weekOffset == 1,
                onClick = viewModel::showNextWeek,
                label = { Text(stringResource(R.string.plan_week_next)) },
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(
                R.string.plan_week_range,
                viewModel.formatDate(state.weekStart),
                viewModel.formatDate(state.weekStart.plusDays(6)),
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        LeisurePlanLogic.weekDates(state.weekStart).forEach { date ->
            val dayBlocks = LeisurePlanLogic.blocksOn(state.weekBlocks, date)
            Text(
                viewModel.formatDay(date),
                style = MaterialTheme.typography.titleSmall,
            )
            if (dayBlocks.isEmpty()) {
                Text(
                    stringResource(R.string.plan_week_day_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                dayBlocks.forEach { block ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = block.completed,
                            onCheckedChange = { viewModel.setBlockCompleted(block.id, it) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(
                                    R.string.plan_block_line,
                                    LeisurePlanLogic.formatBlockTime(block),
                                    block.activity,
                                ),
                            )
                            val durationLabel = block.durationMinutes?.let {
                                stringResource(R.string.plan_block_duration, it)
                            }
                            val goalTitle = viewModel.currentSeasonGoals().firstOrNull { it.id == block.goalId }?.title
                                ?: state.seasonalPlan.goals.firstOrNull { it.id == block.goalId }?.title
                            val meta = listOfNotNull(durationLabel, goalTitle?.takeIf { it.isNotBlank() })
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = { onEditBlock(block) }) { Text(stringResource(R.string.plan_edit)) }
                        TextButton(onClick = { onDeleteBlock(block) }) { Text(stringResource(R.string.plan_delete)) }
                    }
                }
            }
            TextButton(onClick = { onAddBlock(date) }) {
                Text(stringResource(R.string.plan_block_add))
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = viewModel::draftWeek,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.draftLoading,
        ) {
            Text(
                if (state.draftLoading) {
                    stringResource(R.string.plan_draft_loading)
                } else {
                    stringResource(R.string.plan_draft_button)
                },
            )
        }
    }

    QuietCard {
        Text(stringResource(R.string.plan_week_summary_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.plan_week_summary_counts, state.weekSummary.completed, state.weekSummary.planned),
        )
        val goals = viewModel.currentSeasonGoals()
        if (goals.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.plan_week_summary_no_goals),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            goals.forEach { goal ->
                val count = state.weekSummary.perGoalCompleted[goal.id] ?: 0
                Text(stringResource(R.string.plan_week_summary_goal, goal.title, count))
            }
        }
    }

    QuietCard {
        Text(stringResource(R.string.plan_reminder_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.plan_reminder_subtitle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.plan_reminder_enabled), modifier = Modifier.weight(1f))
            Switch(checked = state.reminder.enabled, onCheckedChange = viewModel::setReminderEnabled)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DayOfWeek.entries.forEach { day ->
                FilterChip(
                    selected = state.reminder.dayOfWeek == day,
                    onClick = { viewModel.setReminderDay(day) },
                    label = { Text(dayLabel(day)) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        TimeRow(
            label = stringResource(R.string.plan_reminder_time),
            value = stringResource(R.string.settings_time_value, state.reminder.hour, state.reminder.minute),
            onClick = onPickReminderTime,
        )
    }
}

@Composable
private fun GoalEditorDialog(
    editor: GoalEditor,
    onDismiss: () -> Unit,
    onSave: (String, String, Int?, GoalProgressMode, Int) -> Unit,
) {
    val initial = (editor as? GoalEditor.Edit)?.goal
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var targetText by remember { mutableStateOf(initial?.targetCount?.toString().orEmpty()) }
    var mode by remember { mutableStateOf(initial?.progressMode ?: GoalProgressMode.MANUAL) }
    var progressText by remember { mutableStateOf((initial?.manualProgress ?: 0).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor is GoalEditor.Add) R.string.plan_goal_add_title else R.string.plan_goal_edit_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.plan_goal_title_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.plan_goal_description_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.plan_goal_target_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Text(stringResource(R.string.plan_goal_progress_mode), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == GoalProgressMode.MANUAL,
                        onClick = { mode = GoalProgressMode.MANUAL },
                        label = { Text(stringResource(R.string.plan_goal_progress_manual)) },
                    )
                    FilterChip(
                        selected = mode == GoalProgressMode.FROM_WEEKLY_BLOCKS,
                        onClick = { mode = GoalProgressMode.FROM_WEEKLY_BLOCKS },
                        label = { Text(stringResource(R.string.plan_goal_progress_blocks)) },
                    )
                }
                if (mode == GoalProgressMode.MANUAL && editor is GoalEditor.Edit) {
                    OutlinedTextField(
                        value = progressText,
                        onValueChange = { progressText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(stringResource(R.string.plan_goal_manual_label)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        title,
                        description,
                        targetText.toIntOrNull(),
                        mode,
                        progressText.toIntOrNull() ?: 0,
                    )
                },
                enabled = title.isNotBlank(),
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )
}

@Composable
private fun StrategyEditorDialog(
    editor: StrategyEditor,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember {
        mutableStateOf((editor as? StrategyEditor.Edit)?.text.orEmpty())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor is StrategyEditor.Add) R.string.plan_strategy_add_title else R.string.plan_strategy_edit_title,
                ),
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.plan_strategy_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.challenge_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BlockEditorDialog(
    editor: BlockEditor,
    weekDates: List<LocalDate>,
    goals: List<SeasonalGoal>,
    alternatives: List<Pair<String, String>>,
    formatDay: (LocalDate) -> String,
    onDismiss: () -> Unit,
    onSave: (LocalDate, Int, Int, Int?, String, String?) -> Unit,
) {
    val initial = (editor as? BlockEditor.Edit)?.block
    var date by remember { mutableStateOf(initial?.date ?: (editor as BlockEditor.Add).date) }
    var minutes by remember {
        mutableStateOf(((initial?.startHour ?: 19) * 60) + (initial?.startMinute ?: 0))
    }
    var durationText by remember { mutableStateOf(initial?.durationMinutes?.toString().orEmpty()) }
    var activity by remember { mutableStateOf(initial?.activity.orEmpty()) }
    var goalId by remember { mutableStateOf(initial?.goalId) }
    var timeVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (editor is BlockEditor.Add) R.string.plan_block_add_title else R.string.plan_block_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.plan_block_day), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weekDates.forEach { day ->
                        FilterChip(
                            selected = date == day,
                            onClick = { date = day },
                            label = { Text(formatDay(day)) },
                        )
                    }
                }
                TimeRow(
                    label = stringResource(R.string.plan_block_start),
                    value = LeisurePlanLogic.formatTime(minutes / 60, minutes % 60),
                    onClick = { timeVisible = true },
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text(stringResource(R.string.plan_block_duration_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text(stringResource(R.string.plan_block_activity_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (alternatives.isNotEmpty()) {
                    Text(stringResource(R.string.plan_block_from_bank), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        alternatives.take(8).forEach { (_, title) ->
                            FilterChip(
                                selected = activity == title,
                                onClick = { activity = title },
                                label = { Text(title) },
                            )
                        }
                    }
                }
                if (goals.isNotEmpty()) {
                    Text(stringResource(R.string.plan_block_goal_label), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = goalId == null,
                            onClick = { goalId = null },
                            label = { Text(stringResource(R.string.plan_block_goal_none)) },
                        )
                        goals.forEach { goal ->
                            FilterChip(
                                selected = goalId == goal.id,
                                onClick = { goalId = goal.id },
                                label = { Text(goal.title) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        date,
                        minutes / 60,
                        minutes % 60,
                        durationText.toIntOrNull(),
                        activity,
                        goalId,
                    )
                },
                enabled = activity.isNotBlank(),
            ) { Text(stringResource(R.string.challenge_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
        },
    )

    if (timeVisible) {
        TimePickerDialog(
            initialMinutes = minutes,
            onDismiss = { timeVisible = false },
            onConfirm = {
                minutes = it
                timeVisible = false
            },
        )
    }
}

@Composable
private fun DraftPreviewDialog(
    loading: Boolean,
    fromAi: Boolean,
    drafts: List<DraftLeisureBlock>,
    formatDay: (LocalDate) -> String,
    onToggle: (Int) -> Unit,
    onAcceptAll: () -> Unit,
    onAcceptSelected: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_draft_preview_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (loading) {
                    Text(stringResource(R.string.plan_draft_loading))
                } else {
                    Text(
                        if (fromAi) stringResource(R.string.ai_badge) else stringResource(R.string.demo_badge),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    drafts.forEachIndexed { index, draft ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = draft.selected, onCheckedChange = { onToggle(index) })
                            Text(
                                stringResource(
                                    R.string.plan_draft_line,
                                    formatDay(draft.date),
                                    LeisurePlanLogic.formatTime(draft.startHour, draft.startMinute),
                                    draft.activity,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAcceptAll, enabled = !loading && drafts.isNotEmpty()) {
                Text(stringResource(R.string.plan_draft_accept_all))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onAcceptSelected, enabled = !loading && drafts.any { it.selected }) {
                    Text(stringResource(R.string.plan_draft_accept_selected))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.challenge_cancel)) }
            }
        },
    )
}

@Composable
private fun dayLabel(day: DayOfWeek): String = stringResource(
    when (day) {
        DayOfWeek.MONDAY -> R.string.quiet_hours_day_mon
        DayOfWeek.TUESDAY -> R.string.quiet_hours_day_tue
        DayOfWeek.WEDNESDAY -> R.string.quiet_hours_day_wed
        DayOfWeek.THURSDAY -> R.string.quiet_hours_day_thu
        DayOfWeek.FRIDAY -> R.string.quiet_hours_day_fri
        DayOfWeek.SATURDAY -> R.string.quiet_hours_day_sat
        DayOfWeek.SUNDAY -> R.string.quiet_hours_day_sun
    },
)

private sealed class GoalEditor {
    data object Add : GoalEditor()
    data class Edit(val goal: SeasonalGoal) : GoalEditor()
}

private sealed class StrategyEditor {
    data class Add(val goal: SeasonalGoal) : StrategyEditor()
    data class Edit(val goal: SeasonalGoal, val index: Int, val text: String) : StrategyEditor()
}

private sealed class BlockEditor {
    data class Add(val date: LocalDate) : BlockEditor()
    data class Edit(val block: WeeklyLeisureBlock) : BlockEditor()
}
