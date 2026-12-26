package com.stillmind.app.ui.screen

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.R
import com.stillmind.app.ui.components.PermissionBanner
import com.stillmind.app.ui.components.QuietCard
import com.stillmind.app.ui.components.ScreenHeader
import com.stillmind.app.ui.pause.MindfulnessPauseSettingsSection
import com.stillmind.app.ui.pause.MindfulnessPauseViewModel
import java.time.format.DateTimeFormatter

@Composable
fun ScreenTimeScreen(
    viewModel: ScreenTimeViewModel,
    pauseViewModel: MindfulnessPauseViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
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
            title = stringResource(R.string.screen_title),
            subtitle = stringResource(R.string.screen_subtitle),
        )
        PermissionBanner(
            message = if (state.usageGranted) {
                stringResource(R.string.screen_permission_granted)
            } else {
                stringResource(R.string.screen_permission_missing)
            },
            actionLabel = stringResource(R.string.screen_open_access),
            granted = state.usageGranted,
            onAction = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        )

        MindfulnessPauseSettingsSection(pauseViewModel)

        if (!state.usageGranted) {
            TriggerLogCard(
                state = state,
                onLog = viewModel::logTrigger,
                onUndo = viewModel::undoLatestTrigger,
                onClear = viewModel::clearTriggers,
            )
        }

        if (state.usageGranted) {
            QuietCard {
                Text(stringResource(R.string.screen_today), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.screen_today_total, viewModel.formatDuration(state.todayTotalMs)),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(12.dp))
                if (state.todayApps.isEmpty()) {
                    Text(
                        stringResource(R.string.screen_no_data),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    state.todayApps.take(12).forEach { app ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label)
                                if (app.limited) {
                                    Text(
                                        stringResource(R.string.screen_limited_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            Text(viewModel.formatDuration(app.totalMs))
                        }
                    }
                }
            }

            QuietCard {
                Text(stringResource(R.string.screen_week), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                val max = (state.week.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L)
                Row(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    state.week.forEach { day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val fraction = (day.totalMs.toFloat() / max.toFloat()).coerceIn(0.04f, 1f)
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(
                                    R.string.screen_day_label,
                                    day.date.format(DateTimeFormatter.ofPattern("dd.MM")),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            TriggerLogCard(
                state = state,
                onLog = viewModel::logTrigger,
                onUndo = viewModel::undoLatestTrigger,
                onClear = viewModel::clearTriggers,
            )

            QuietCard {
                Text(stringResource(R.string.screen_review_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::requestReview,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.reviewLoading,
                ) {
                    Text(
                        if (state.reviewLoading) {
                            stringResource(R.string.screen_review_loading)
                        } else {
                            stringResource(R.string.screen_review_button)
                        },
                    )
                }
                if (state.reviewText.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (state.reviewFromAi) stringResource(R.string.ai_badge) else stringResource(R.string.demo_badge),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(state.reviewText)
                }
            }
        }
    }
}
