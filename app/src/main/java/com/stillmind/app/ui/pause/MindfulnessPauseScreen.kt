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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.delay

@Composable
fun MindfulnessPauseScreen(
    appLabel: String,
    attemptNumber: Int,
    pauseDurationSeconds: Int,
    quietHoursBadge: String? = null,
    onClose: () -> Unit,
    onOpenForMinutes: (Int) -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 28.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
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
            Spacer(Modifier.height(28.dp))
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .scale(scale)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            shape = CircleShape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .size(132.dp)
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
            Spacer(Modifier.height(20.dp))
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

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.pause_close))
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
