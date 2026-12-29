package com.stillmind.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.stillmind.app.domain.CoachMode
import com.stillmind.app.ui.StillMindRoot
import com.stillmind.app.ui.theme.StillMindTheme
import com.stillmind.app.util.AppLocale
import com.stillmind.app.worker.NotificationChannels

class MainActivity : AppCompatActivity() {
    private var openNotificationsTick by mutableIntStateOf(0)
    private var openPlanTick by mutableIntStateOf(0)
    private var openCoachTick by mutableIntStateOf(0)
    private var coachModeName by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationChannels.ensure(AppLocale.wrap(this))
        consumeLaunchExtras(intent)
        val container = (application as StillMindApp).container
        setContent {
            StillMindTheme {
                StillMindRoot(
                    container = container,
                    openNotificationsTick = openNotificationsTick,
                    openPlanTick = openPlanTick,
                    openCoachTick = openCoachTick,
                    coachLaunchMode = coachModeFromTick(),
                    onLanguageChanged = { recreate() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchExtras(intent)
    }

    private fun consumeLaunchExtras(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotificationsTick += 1
            intent.removeExtra(EXTRA_OPEN_NOTIFICATIONS)
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_PLAN, false) == true) {
            openPlanTick += 1
            intent.removeExtra(EXTRA_OPEN_PLAN)
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_COACH, false) == true) {
            val mode = intent.getStringExtra(EXTRA_COACH_MODE).orEmpty()
            coachModeName = when (mode) {
                CoachMode.CHALLENGE_SETUP.name -> 1
                CoachMode.PLAN_SETUP.name -> 2
                else -> 0
            }
            openCoachTick += 1
            intent.removeExtra(EXTRA_OPEN_COACH)
            intent.removeExtra(EXTRA_COACH_MODE)
        }
    }

    private fun coachModeFromTick(): CoachMode = when (coachModeName) {
        1 -> CoachMode.CHALLENGE_SETUP
        2 -> CoachMode.PLAN_SETUP
        else -> CoachMode.NORMAL
    }

    companion object {
        const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
        const val EXTRA_OPEN_PLAN = "open_plan"
        const val EXTRA_OPEN_COACH = "open_coach"
        const val EXTRA_COACH_MODE = "coach_mode"

        fun coachIntent(context: Context, mode: CoachMode = CoachMode.NORMAL): Intent {
            return Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_COACH, true)
                putExtra(EXTRA_COACH_MODE, mode.name)
            }
        }
    }
}
