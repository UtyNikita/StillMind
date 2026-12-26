package com.stillmind.app.ui.screen

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stillmind.app.R
import com.stillmind.app.ui.components.QuietCard

@Composable
fun WeeklyReportCard(
    state: ScreenTimeUiState,
    formatGeneratedAt: (Long) -> String,
    onGenerate: () -> Unit,
) {
    QuietCard {
        Text(stringResource(R.string.weekly_report_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onGenerate,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.weeklyReportLoading,
        ) {
            Text(
                if (state.weeklyReportLoading) {
                    stringResource(R.string.weekly_report_loading)
                } else {
                    stringResource(R.string.weekly_report_button)
                },
            )
        }
        if (state.weeklyReportText.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (state.weeklyReportFromAi) stringResource(R.string.ai_badge) else stringResource(R.string.demo_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (state.weeklyReportGeneratedAt > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(
                        R.string.weekly_report_generated_at,
                        formatGeneratedAt(state.weeklyReportGeneratedAt),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(state.weeklyReportText)
        } else if (!state.weeklyReportLoading) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.weekly_report_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
