package com.stillmind.app.domain

import com.stillmind.app.data.prefs.LeisurePlanStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class LeisurePlanRepository(
    private val storage: LeisurePlanStorage,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private val _state = MutableStateFlow(storage.load())
    val state: StateFlow<LeisurePlanState> = _state.asStateFlow()

    fun snapshot(): LeisurePlanState = synchronized(lock) { currentState() }

    fun seasonalPlan(season: LeisureSeasonId): SeasonalPlan =
        LeisurePlanLogic.planFor(snapshot(), season)

    fun addGoal(
        season: LeisureSeasonId,
        title: String,
        description: String = "",
        strategies: List<String> = emptyList(),
        targetCount: Int? = null,
        progressMode: GoalProgressMode = GoalProgressMode.MANUAL,
    ): SeasonalGoal? = synchronized(lock) {
        val current = currentState()
        val plan = LeisurePlanLogic.planFor(current, season)
        val id = idFactory()
        val nextPlan = LeisurePlanLogic.addGoal(
            plan = plan,
            id = id,
            title = title,
            description = description,
            strategies = strategies,
            targetCount = targetCount,
            progressMode = progressMode,
        )
        if (nextPlan == plan) return null
        persist(LeisurePlanLogic.upsertPlan(current, nextPlan))
        nextPlan.goals.first { it.id == id }
    }

    fun updateGoal(
        season: LeisureSeasonId,
        id: String,
        title: String,
        description: String,
        strategies: List<String>,
        targetCount: Int?,
        progressMode: GoalProgressMode,
        manualProgress: Int,
    ): Boolean = synchronized(lock) {
        val current = currentState()
        val plan = LeisurePlanLogic.planFor(current, season)
        val nextPlan = LeisurePlanLogic.updateGoal(
            plan = plan,
            id = id,
            title = title,
            description = description,
            strategies = strategies,
            targetCount = targetCount,
            progressMode = progressMode,
            manualProgress = manualProgress,
        )
        if (nextPlan == plan) return false
        persist(LeisurePlanLogic.upsertPlan(current, nextPlan))
        true
    }

    fun deleteGoal(season: LeisureSeasonId, id: String): Boolean = synchronized(lock) {
        val current = currentState()
        val plan = LeisurePlanLogic.planFor(current, season)
        val nextPlan = LeisurePlanLogic.deleteGoal(plan, id)
        if (nextPlan == plan) return false
        persist(
            LeisurePlanLogic.upsertPlan(current, nextPlan).copy(
                weeklyBlocks = LeisurePlanLogic.clearGoalLinks(current.weeklyBlocks, id),
            ),
        )
        true
    }

    fun addStrategy(season: LeisureSeasonId, goalId: String, strategy: String): Boolean = synchronized(lock) {
        mutatePlan(season) { LeisurePlanLogic.addStrategy(it, goalId, strategy) }
    }

    fun updateStrategy(
        season: LeisureSeasonId,
        goalId: String,
        index: Int,
        strategy: String,
    ): Boolean = synchronized(lock) {
        mutatePlan(season) { LeisurePlanLogic.updateStrategy(it, goalId, index, strategy) }
    }

    fun deleteStrategy(season: LeisureSeasonId, goalId: String, index: Int): Boolean = synchronized(lock) {
        mutatePlan(season) { LeisurePlanLogic.deleteStrategy(it, goalId, index) }
    }

    fun setManualProgress(season: LeisureSeasonId, goalId: String, progress: Int): Boolean = synchronized(lock) {
        mutatePlan(season) { LeisurePlanLogic.setManualProgress(it, goalId, progress) }
    }

    fun saveReview(
        season: LeisureSeasonId,
        text: String,
        fromAi: Boolean,
    ): SeasonalPlan = synchronized(lock) {
        val current = currentState()
        val plan = LeisurePlanLogic.planFor(current, season).copy(
            reviewText = text.trim(),
            reviewFromAi = fromAi,
            reviewGeneratedAtEpochMs = clock(),
        )
        persist(LeisurePlanLogic.upsertPlan(current, plan))
        plan
    }

    fun addBlock(
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): WeeklyLeisureBlock? = synchronized(lock) {
        val current = currentState()
        val id = idFactory()
        val next = LeisurePlanLogic.addBlock(
            blocks = current.weeklyBlocks,
            id = id,
            date = date,
            startHour = startHour,
            startMinute = startMinute,
            durationMinutes = durationMinutes,
            activity = activity,
            goalId = goalId,
        )
        if (next == current.weeklyBlocks) return null
        persist(current.copy(weeklyBlocks = next))
        next.first { it.id == id }
    }

    fun addDraftBlocks(drafts: List<DraftLeisureBlock>): Int = synchronized(lock) {
        var current = currentState()
        var added = 0
        drafts.filter { it.selected }.forEach { draft ->
            val next = LeisurePlanLogic.addBlock(
                blocks = current.weeklyBlocks,
                id = idFactory(),
                date = draft.date,
                startHour = draft.startHour,
                startMinute = draft.startMinute,
                durationMinutes = draft.durationMinutes,
                activity = draft.activity,
                goalId = draft.goalId,
            )
            if (next != current.weeklyBlocks) {
                current = current.copy(weeklyBlocks = next)
                added += 1
            }
        }
        if (added > 0) persist(current)
        added
    }

    fun updateBlock(
        id: String,
        date: LocalDate,
        startHour: Int,
        startMinute: Int,
        durationMinutes: Int?,
        activity: String,
        goalId: String?,
    ): Boolean = synchronized(lock) {
        val current = currentState()
        val next = LeisurePlanLogic.updateBlock(
            blocks = current.weeklyBlocks,
            id = id,
            date = date,
            startHour = startHour,
            startMinute = startMinute,
            durationMinutes = durationMinutes,
            activity = activity,
            goalId = goalId,
        )
        if (next == current.weeklyBlocks) return false
        persist(current.copy(weeklyBlocks = next))
        true
    }

    fun deleteBlock(id: String): Boolean = synchronized(lock) {
        val current = currentState()
        val next = LeisurePlanLogic.deleteBlock(current.weeklyBlocks, id)
        if (next == current.weeklyBlocks) return false
        persist(current.copy(weeklyBlocks = next))
        true
    }

    fun setBlockCompleted(id: String, completed: Boolean): Boolean = synchronized(lock) {
        val current = currentState()
        if (current.weeklyBlocks.none { it.id == id }) return false
        persist(current.copy(weeklyBlocks = LeisurePlanLogic.setBlockCompleted(current.weeklyBlocks, id, completed)))
        true
    }

    fun setReminder(
        enabled: Boolean,
        dayOfWeek: DayOfWeek,
        hour: Int,
        minute: Int,
    ) = synchronized(lock) {
        val current = currentState()
        persist(
            current.copy(
                reminder = WeeklyPlanReminderSettings(
                    enabled = enabled,
                    dayOfWeek = dayOfWeek,
                    hour = LeisurePlanLogic.normalizeHour(hour),
                    minute = LeisurePlanLogic.normalizeMinute(minute),
                ),
            ),
        )
    }

    fun suggestedBlockToday(now: LocalDateTime = LocalDateTime.now()): WeeklyLeisureBlock? {
        return LeisurePlanLogic.suggestedBlockToday(snapshot().weeklyBlocks, now)
    }

    fun hasSeasonalPlan(): Boolean = snapshot().seasonalPlans.any { it.goals.isNotEmpty() }

    private fun mutatePlan(season: LeisureSeasonId, transform: (SeasonalPlan) -> SeasonalPlan): Boolean {
        val current = currentState()
        val plan = LeisurePlanLogic.planFor(current, season)
        val nextPlan = transform(plan)
        if (nextPlan == plan) return false
        persist(LeisurePlanLogic.upsertPlan(current, nextPlan))
        return true
    }

    private fun currentState(): LeisurePlanState {
        val loaded = storage.load()
        if (loaded != _state.value) persist(loaded)
        return loaded
    }

    private fun persist(state: LeisurePlanState) {
        storage.save(state)
        _state.value = state
    }
}
