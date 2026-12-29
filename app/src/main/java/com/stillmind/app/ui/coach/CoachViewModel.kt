package com.stillmind.app.ui.coach

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stillmind.app.AppContainer
import com.stillmind.app.R
import com.stillmind.app.data.remote.AiCallResult
import com.stillmind.app.data.remote.ChatTurn
import com.stillmind.app.domain.AiErrorCodes
import com.stillmind.app.domain.AiSource
import com.stillmind.app.domain.CoachChallengeSetup
import com.stillmind.app.domain.CoachContextCollector
import com.stillmind.app.domain.CoachContextSummary
import com.stillmind.app.domain.CoachCopyFactory
import com.stillmind.app.domain.CoachCrisisDetector
import com.stillmind.app.domain.CoachFallback
import com.stillmind.app.domain.CoachHistoryLogic
import com.stillmind.app.domain.CoachMode
import com.stillmind.app.domain.CoachPlanSetup
import com.stillmind.app.domain.CoachPrompt
import com.stillmind.app.domain.CoachRole
import com.stillmind.app.domain.CoachSuggestion
import com.stillmind.app.domain.CoachSuggestionParser
import com.stillmind.app.domain.CoachSuggestionPayload
import com.stillmind.app.domain.CoachSuggestionStatus
import com.stillmind.app.domain.CoachSuggestionType
import com.stillmind.app.ui.challenge.alternativeTitle
import com.stillmind.app.ui.screen.triggerLabel
import com.stillmind.app.util.AppLocale
import com.stillmind.app.widget.StillMindWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

data class CoachUiState(
    val messages: List<com.stillmind.app.domain.CoachMessage> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val hasApiKey: Boolean = false,
    val aiSource: AiSource = AiSource.OFFLINE,
    val mode: CoachMode = CoachMode.NORMAL,
    val error: String? = null,
    val lastFailedText: String? = null,
    val infoVisible: Boolean = false,
    val appliedMessage: String? = null,
)

class CoachViewModel(
    private val container: AppContainer,
    private val context: Context,
) : ViewModel() {
    private val extra = MutableStateFlow(
        CoachUiState(
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
        ),
    )

    val uiState: StateFlow<CoachUiState> = combine(
        container.coachChatRepository.state,
        extra,
    ) { chat, local ->
        local.copy(
            messages = chat.messages,
            mode = chat.mode,
            hasApiKey = container.apiKeyStore.hasApiKey(),
            aiSource = container.aiSource(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), extra.value)

    fun setMode(mode: CoachMode) {
        container.coachChatRepository.setMode(mode)
        if (container.coachChatRepository.snapshot().messages.isEmpty()) {
            seedModeIntro(mode)
        }
    }

    fun onDraftChange(value: String) {
        extra.value = extra.value.copy(draft = value, error = null)
    }

    fun toggleInfo() {
        extra.value = extra.value.copy(infoVisible = !extra.value.infoVisible)
    }

    fun send() {
        val text = extra.value.draft.trim()
        if (text.isEmpty() || extra.value.sending) return
        extra.value = extra.value.copy(draft = "", sending = true, error = null, lastFailedText = text)
        viewModelScope.launch { deliver(text) }
    }

    fun retry() {
        val text = extra.value.lastFailedText ?: return
        if (extra.value.sending) return
        extra.value = extra.value.copy(sending = true, error = null)
        viewModelScope.launch { deliver(text, reuseLastUser = true) }
    }

    fun clearChat() {
        container.coachChatRepository.clear()
        extra.value = extra.value.copy(error = null, lastFailedText = null, appliedMessage = null)
        seedModeIntro(container.coachChatRepository.snapshot().mode)
    }

    fun applySuggestion(messageId: String, suggestion: CoachSuggestion) {
        viewModelScope.launch {
            val applied = apply(suggestion)
            if (applied) {
                container.coachChatRepository.markSuggestion(messageId, suggestion.id, CoachSuggestionStatus.APPLIED)
                extra.value = extra.value.copy(appliedMessage = localized(R.string.coach_suggestion_applied))
                StillMindWidgetUpdater.requestUpdate(context)
            } else {
                extra.value = extra.value.copy(error = localized(R.string.coach_suggestion_failed))
            }
        }
    }

    fun dismissSuggestion(messageId: String, suggestionId: String) {
        container.coachChatRepository.markSuggestion(messageId, suggestionId, CoachSuggestionStatus.DISMISSED)
    }

    fun consumeApplied() {
        extra.value = extra.value.copy(appliedMessage = null)
    }

    private suspend fun deliver(text: String, reuseLastUser: Boolean = false) {
        val crisis = CoachCrisisDetector.containsCrisisSignal(text)
        if (!reuseLastUser) {
            container.coachChatRepository.addUserMessage(text, crisis)
        }
        val chat = container.coachChatRepository.snapshot()
        val copy = CoachCopyFactory.fallbackCopy(context)
        val language = languageTag()
        val contextSummary = CoachContextSummary.build(
            CoachContextCollector.snapshot(
                container = container,
                languageTag = language,
                triggerLabel = { trigger -> triggerLabel(context, trigger) },
            ),
        )
        if (container.shouldUseAiFallback()) {
            val fallback = CoachFallback.reply(
                userText = text,
                turnIndex = chat.messages.count { it.role == CoachRole.USER },
                mode = chat.mode,
                copy = copy,
                crisis = crisis,
                alternativeTitles = alternativeTitles(),
                today = LocalDate.now(),
                existingGoalCount = container.leisurePlanRepository.seasonalPlan(
                    com.stillmind.app.domain.LeisureSeasonLogic.idFor(LocalDate.now()),
                ).goals.size,
                idFactory = container.coachChatRepository::newId,
            )
            container.coachChatRepository.addAssistantMessage(
                text = fallback.visibleText,
                fromAi = false,
                suggestions = fallback.suggestions,
                crisis = crisis,
            )
            extra.value = extra.value.copy(sending = false, lastFailedText = null)
            return
        }

        val (olderFromWindow, recent) = CoachHistoryLogic.window(chat.messages)
        val olderSummary = CoachHistoryLogic.mergeSummary(chat.olderSummary, olderFromWindow)
        val system = CoachPrompt.systemPrompt(
            base = localized(R.string.ai_system_coach),
            modeInstruction = modeInstruction(chat.mode),
            contextSummary = contextSummary,
            olderSummary = olderSummary,
            crisis = crisis,
            crisisInstruction = localized(R.string.ai_system_coach_crisis),
            suggestionInstruction = localized(R.string.ai_system_coach_suggestions),
        )
        val turns = buildList {
            add(ChatTurn("system", system))
            recent.forEach { message ->
                val role = if (message.role == CoachRole.USER) "user" else "assistant"
                add(ChatTurn(role, message.text))
            }
        }
        when (val result = container.openAiClient.completeChat(turns, temperature = 0.5, feature = "coach")) {
            is AiCallResult.Success -> {
                val parsed = CoachSuggestionParser.parse(result.text, container.coachChatRepository::newId)
                container.coachChatRepository.addAssistantMessage(
                    text = parsed.visibleText,
                    fromAi = true,
                    suggestions = parsed.suggestions,
                    crisis = crisis,
                )
                extra.value = extra.value.copy(sending = false, lastFailedText = null)
            }
            AiCallResult.MissingKey -> {
                addLocalFallback(text, chat, copy, crisis)
                extra.value = extra.value.copy(sending = false, lastFailedText = null)
            }
            is AiCallResult.Failure -> {
                val limit = AiErrorCodes.isDailyLimit(result.code)
                val unreachable = AiErrorCodes.isUnreachable(result.code, result.reason)
                if (limit || unreachable) {
                    addLocalFallback(text, chat, copy, crisis)
                    extra.value = extra.value.copy(
                        sending = false,
                        lastFailedText = null,
                        error = localized(
                            if (limit) R.string.ai_daily_limit_reached else R.string.ai_server_unreachable,
                        ),
                    )
                } else {
                    extra.value = extra.value.copy(
                        sending = false,
                        error = localized(R.string.coach_error_network),
                        lastFailedText = text,
                    )
                }
            }
        }
    }

    private fun addLocalFallback(
        text: String,
        chat: com.stillmind.app.domain.CoachChatState,
        copy: com.stillmind.app.domain.CoachFallbackCopy,
        crisis: Boolean,
    ) {
        val fallback = CoachFallback.reply(
            userText = text,
            turnIndex = chat.messages.count { it.role == CoachRole.USER },
            mode = chat.mode,
            copy = copy,
            crisis = crisis,
            alternativeTitles = alternativeTitles(),
            today = LocalDate.now(),
            existingGoalCount = 0,
            idFactory = container.coachChatRepository::newId,
        )
        container.coachChatRepository.addAssistantMessage(
            text = fallback.visibleText,
            fromAi = false,
            suggestions = fallback.suggestions,
            crisis = crisis,
        )
    }

    private suspend fun apply(suggestion: CoachSuggestion): Boolean {
        val today = LocalDate.now()
        return when (suggestion.type) {
            CoachSuggestionType.ADD_WEEKLY_BLOCK,
            CoachSuggestionType.ADD_SEASONAL_GOAL,
            CoachSuggestionType.ADD_STRATEGY,
            -> CoachPlanSetup.apply(suggestion, container.leisurePlanRepository, today).applied
            CoachSuggestionType.SET_CHALLENGE_RULE -> {
                val payload = suggestion.payload as? CoachSuggestionPayload.ChallengeRule ?: return false
                val next = CoachChallengeSetup.applyRule(container.repository.challengeNow(), payload.rule, today)
                container.repository.saveChallenge(next)
                true
            }
            CoachSuggestionType.SET_CHALLENGE -> {
                val payload = suggestion.payload as? CoachSuggestionPayload.ChallengeSetup ?: return false
                val next = CoachChallengeSetup.applySetup(
                    payload = payload,
                    existing = container.repository.challengeNow(),
                    today = today,
                    defaultRules = CoachCopyFactory.fallbackCopy(context).defaultRules,
                    defaultActivities = CoachCopyFactory.fallbackCopy(context).defaultActivities,
                )
                container.repository.saveChallenge(next)
                true
            }
        }
    }

    private fun seedModeIntro(mode: CoachMode) {
        val text = when (mode) {
            CoachMode.CHALLENGE_SETUP -> localized(R.string.coach_intro_challenge_setup)
            CoachMode.PLAN_SETUP -> localized(R.string.coach_intro_plan_setup)
            CoachMode.NORMAL -> return
        }
        container.coachChatRepository.addAssistantMessage(text = text, fromAi = false)
    }

    private fun modeInstruction(mode: CoachMode): String = when (mode) {
        CoachMode.NORMAL -> localized(R.string.ai_system_coach_mode_normal)
        CoachMode.CHALLENGE_SETUP -> localized(R.string.ai_system_coach_mode_challenge)
        CoachMode.PLAN_SETUP -> localized(R.string.ai_system_coach_mode_plan)
    }

    private fun alternativeTitles(): List<String> {
        return container.offlineAlternativesStore.visibleAlternatives().map { alternativeTitle(context, it) }
    }

    private fun languageTag(): String {
        val language = AppLocale.current(context)
        return language.languageTag ?: Locale.getDefault().language
    }

    private fun localized(id: Int): String = AppLocale.wrap(context).getString(id)
}
