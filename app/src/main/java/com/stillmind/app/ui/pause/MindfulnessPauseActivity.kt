package com.stillmind.app.ui.pause

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.stillmind.app.R
import com.stillmind.app.StillMindApp
import com.stillmind.app.domain.LeisurePlanLogic
import com.stillmind.app.domain.MindfulnessPauseLogic
import com.stillmind.app.domain.OfflineAlternative
import com.stillmind.app.domain.QuietHoursLogic
import com.stillmind.app.domain.QuietHoursStatus
import com.stillmind.app.domain.RelapseTrigger
import com.stillmind.app.ui.challenge.alternativeTitle
import com.stillmind.app.ui.theme.StillMindTheme
import com.stillmind.app.util.AppLocale
import com.stillmind.app.util.InstalledApps
import com.stillmind.app.widget.StillMindWidgetUpdater
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class MindfulnessPauseActivity : AppCompatActivity() {
    private var targetPackage by mutableStateOf("")
    private var targetLabel by mutableStateOf("")
    private var attemptNumber by mutableIntStateOf(1)
    private var pauseDurationSeconds by mutableIntStateOf(MindfulnessPauseLogic.DEFAULT_PAUSE_SECONDS)
    private var suggestion by mutableStateOf<OfflineAlternative?>(null)
    private var switchedToSuggestion by mutableStateOf(false)
    private var quietHoursBadge by mutableStateOf<String?>(null)
    private var plannedBlockSuggestion by mutableStateOf<String?>(null)
    private var sessionResolved = false
    private var loggedTriggerId: String? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    closeToHome()
                }
            },
        )
        if (!bindFromIntent(intent)) {
            finish()
            return
        }
        refreshQuietHoursBadge()
        refreshPlannedBlockSuggestion()
        setContent {
            StillMindTheme(darkTheme = true) {
                val localized = AppLocale.wrap(this)
                MindfulnessPauseScreen(
                    appLabel = targetLabel,
                    attemptNumber = attemptNumber,
                    pauseDurationSeconds = pauseDurationSeconds,
                    quietHoursBadge = quietHoursBadge,
                    plannedBlockSuggestion = plannedBlockSuggestion,
                    suggestedTitle = suggestion?.let { alternativeTitle(localized, it) },
                    switchedToSuggestion = switchedToSuggestion,
                    onClose = ::closeToHome,
                    onOpenForMinutes = ::openForMinutes,
                    onShuffleSuggestion = ::shuffleSuggestion,
                    onDoThisInstead = ::doThisInstead,
                    onLogTrigger = ::logTrigger,
                    onTalkToCoach = ::talkToCoach,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sessionResolved = false
        switchedToSuggestion = false
        loggedTriggerId = null
        if (!bindFromIntent(intent)) {
            finish()
        } else {
            refreshQuietHoursBadge()
            refreshPlannedBlockSuggestion()
        }
    }

    private fun refreshPlannedBlockSuggestion() {
        val app = application as? StillMindApp ?: return
        val block = app.container.leisurePlanRepository.suggestedBlockToday()
        plannedBlockSuggestion = if (block != null) {
            AppLocale.wrap(this).getString(
                R.string.pause_plan_suggestion,
                LeisurePlanLogic.formatBlockTime(block),
                block.activity,
            )
        } else {
            null
        }
    }

    private fun refreshQuietHoursBadge() {
        val app = application as? StillMindApp ?: return
        lifecycleScope.launch {
            val settings = app.container.settingsStore.currentQuietHours()
            val status = QuietHoursLogic.status(settings, LocalDateTime.now())
            quietHoursBadge = if (status is QuietHoursStatus.Active) {
                AppLocale.wrap(this@MindfulnessPauseActivity).getString(
                    R.string.quiet_hours_pause_badge,
                    status.endsAt.format(DateTimeFormatter.ofPattern("HH:mm")),
                )
            } else {
                null
            }
        }
    }

    private fun bindFromIntent(intent: Intent): Boolean {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        if (packageName.isBlank()) return false
        targetPackage = packageName
        targetLabel = intent.getStringExtra(EXTRA_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: InstalledApps.labelFor(this, packageName)
        attemptNumber = intent.getIntExtra(EXTRA_ATTEMPT, 1).coerceAtLeast(1)
        pauseDurationSeconds = MindfulnessPauseLogic.normalizeDuration(
            intent.getIntExtra(EXTRA_DURATION_SECONDS, MindfulnessPauseLogic.DEFAULT_PAUSE_SECONDS),
        )
        suggestion = alternativesStore().pick()
        switchedToSuggestion = false
        loggedTriggerId = null
        StillMindWidgetUpdater.requestUpdate(this)
        return true
    }

    private fun logTrigger(trigger: RelapseTrigger) {
        val repository = (application as StillMindApp).container.triggerLogRepository
        loggedTriggerId?.let { repository.delete(it) }
        loggedTriggerId = repository.log(trigger = trigger, appPackage = targetPackage).id
    }

    private fun shuffleSuggestion() {
        suggestion = alternativesStore().pick()
        switchedToSuggestion = false
        StillMindWidgetUpdater.requestUpdate(this)
    }

    private fun doThisInstead() {
        val current = suggestion ?: return
        alternativesStore().markDone(current.id)
        switchedToSuggestion = true
        StillMindWidgetUpdater.requestUpdate(this)
        closeToHome()
    }

    private fun talkToCoach() {
        if (sessionResolved) return
        sessionResolved = true
        pauseManager().recordPrevented()
        startActivity(com.stillmind.app.MainActivity.coachIntent(this))
        finish()
    }

    private fun closeToHome() {
        if (sessionResolved) return
        sessionResolved = true
        pauseManager().recordPrevented()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    private fun openForMinutes(minutes: Int) {
        if (sessionResolved) return
        sessionResolved = true
        pauseManager().grantTimedAllowance(targetPackage, minutes)
        finish()
    }

    private fun pauseManager() =
        (application as StillMindApp).container.pauseSessionManager

    private fun alternativesStore() =
        (application as StillMindApp).container.offlineAlternativesStore

    companion object {
        const val EXTRA_PACKAGE = "target_package"
        const val EXTRA_LABEL = "target_label"
        const val EXTRA_ATTEMPT = "attempt_number"
        const val EXTRA_DURATION_SECONDS = "pause_duration_seconds"
    }
}
