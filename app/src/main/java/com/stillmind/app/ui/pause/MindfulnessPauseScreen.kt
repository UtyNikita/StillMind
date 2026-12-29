package com.stillmind.app.ui.pause

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.stillmind.app.R
import com.stillmind.app.domain.MindfulnessPauseLogic
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.ui.screen.triggerLabel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindfulnessPauseScreen(
    appLabel: String,
    attemptNumber: Int,
    pauseDurationSeconds: Int,
    quietHoursBadge: String? = null,
    plannedBlockSuggestion: String? = null,
    suggestedTitle: String?,
    switchedToSuggestion: Boolean,
    onClose: () -> Unit,
    onOpenForMinutes: (Int) -> Unit,
    onShuffleSuggestion: () -> Unit,
    onDoThisInstead: () -> Unit,
    onLogTrigger: (RelapseTrigger) -> Unit = {},
    onTalkToCoach: () -> Unit = {},
) {
    BackHandler(onBack = onClose)
    var remaining by remember(pauseDurationSeconds, appLabel, attemptNumber) {
        mutableIntStateOf(pauseDurationSeconds)
    }
    LaunchedEffect(pauseDurationSeconds, appLabel, attemptNumber) {
        remaining = pauseDurationSeconds
        while (remaining > 0) {
            delay(1_000)
            remaining -= 1
        }
    }

    val breathe = rememberInfiniteTransition(label = "breathe")
    val scale by breathe.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathe-scale",
    )
    val canContinue = remaining <= 0
    var selectedTrigger by remember(appLabel, attemptNumber) { mutableStateOf<RelapseTrigger?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.pause_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!quietHoursBadge.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = quietHoursBadge,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .scale(scale)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            shape = CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(108.dp)
                        .scale(0.92f + (scale - 0.72f) * 0.2f)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = stringResource(R.string.pause_breathe),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.pause_prompt, appLabel),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.pause_attempt, attemptNumber),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (remaining > 0) {
                    stringResource(R.string.pause_countdown, remaining)
                } else {
                    stringResource(R.string.pause_ready)
                },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (!plannedBlockSuggestion.isNullOrBlank()) {
            Text(
                text = plannedBlockSuggestion,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (!suggestedTitle.isNullOrBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.pause_offline_instead),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = suggestedTitle,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    IconButton(onClick = onShuffleSuggestion) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.pause_offline_shuffle),
                        )
                    }
                }
                if (switchedToSuggestion) {
                    Text(
                        text = stringResource(R.string.pause_offline_switched),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    TextButton(onClick = onDoThisInstead) {
                        Text(stringResource(R.string.pause_offline_do_this))
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.pause_trigger_prompt),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RelapseTrigger.entries.forEach { trigger ->
                    FilterChip(
                        selected = selectedTrigger == trigger,
                        onClick = {
                            selectedTrigger = trigger
                            onLogTrigger(trigger)
                        },
                        label = { Text(triggerLabel(trigger)) },
                    )
                }
            }
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.pause_close))
            }
            OutlinedButton(
                onClick = onTalkToCoach,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.pause_talk_to_coach))
            }
            OutlinedButton(
                onClick = { onOpenForMinutes(MindfulnessPauseLogic.ALLOW_SHORT_MINUTES) },
                modifier = Modifier.fillMaxWidth(),
                enabled = canContinue,
            ) {
                Text(stringResource(R.string.pause_open_5))
            }
            OutlinedButton(
                onClick = { onOpenForMinutes(MindfulnessPauseLogic.ALLOW_LONG_MINUTES) },
                modifier = Modifier.fillMaxWidth(),
                enabled = canContinue,
            ) {
                Text(stringResource(R.string.pause_open_15))
            }
        }
    }
}
