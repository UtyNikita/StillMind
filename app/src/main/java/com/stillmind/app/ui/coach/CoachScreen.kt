package com.stillmind.app.ui.coach

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillmind.app.R
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.CoachMessage
import com.stillmind.app.domain.CoachMode
import com.stillmind.app.domain.CoachRole
import com.stillmind.app.domain.CoachSuggestion
import com.stillmind.app.domain.CoachSuggestionStatus
import com.stillmind.app.ui.components.QuietCard

@Composable
fun CoachScreen(
    viewModel: CoachViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.sending) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.coach_back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.coach_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    text = modeSubtitle(state.mode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = viewModel::toggleInfo) {
                Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.coach_info))
            }
        }
        Text(
            text = stringResource(R.string.coach_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.infoVisible) {
            Spacer(Modifier.height(8.dp))
            QuietCard {
                Text(stringResource(R.string.coach_info_body))
            }
        }
        if (state.aiSource == AiSource.OFFLINE) {
            Spacer(Modifier.height(8.dp))
            QuietCard {
                Text(stringResource(R.string.coach_missing_key_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.coach_missing_key_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.coach_open_settings))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(state.messages, key = { it.id }) { message ->
                MessageBubble(
                    message = message,
                    onApply = { suggestion -> viewModel.applySuggestion(message.id, suggestion) },
                    onDismiss = { suggestion -> viewModel.dismissSuggestion(message.id, suggestion.id) },
                )
            }
            if (state.sending) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.coach_typing),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        state.error?.let { error ->
            Spacer(Modifier.height(8.dp))
            QuietCard {
                Text(error, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = viewModel::retry, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.coach_retry))
                }
            }
        }
        state.appliedMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.primary)
            LaunchedEffect(it) { viewModel.consumeApplied() }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = viewModel::onDraftChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.coach_input_hint)) },
                maxLines = 4,
            )
            IconButton(onClick = viewModel::send, enabled = state.draft.isNotBlank() && !state.sending) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.coach_send))
            }
        }
        TextButton(onClick = viewModel::clearChat, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.coach_clear))
        }
    }
}

@Composable
private fun modeSubtitle(mode: CoachMode): String = when (mode) {
    CoachMode.NORMAL -> stringResource(R.string.coach_subtitle)
    CoachMode.CHALLENGE_SETUP -> stringResource(R.string.coach_subtitle_challenge)
    CoachMode.PLAN_SETUP -> stringResource(R.string.coach_subtitle_plan)
}

@Composable
private fun MessageBubble(
    message: CoachMessage,
    onApply: (CoachSuggestion) -> Unit,
    onDismiss: (CoachSuggestion) -> Unit,
) {
    val mine = message.role == CoachRole.USER
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = message.text,
            modifier = Modifier
                .background(
                    color = if (mine) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
        )
        if (message.crisis) {
            Spacer(Modifier.height(8.dp))
            CrisisCard()
        }
        message.suggestions.filter { it.status == CoachSuggestionStatus.PENDING }.forEach { suggestion ->
            Spacer(Modifier.height(8.dp))
            QuietCard {
                Text(suggestion.label, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onApply(suggestion) }) {
                        Text(stringResource(R.string.coach_suggestion_apply))
                    }
                    TextButton(onClick = { onDismiss(suggestion) }) {
                        Text(stringResource(R.string.coach_suggestion_dismiss))
                    }
                }
            }
        }
    }
}

@Composable
private fun CrisisCard() {
    QuietCard {
        Text(stringResource(R.string.coach_crisis_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.coach_crisis_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.coach_crisis_telefonseelsorge))
        Text(stringResource(R.string.coach_crisis_emergency))
    }
}
