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
import com.stillmind.app.ui.StillMindRoot
import com.stillmind.app.ui.theme.StillMindTheme
import com.stillmind.app.util.AppLocale
import com.stillmind.app.worker.NotificationChannels

class MainActivity : AppCompatActivity() {
    private var openNotificationsTick by mutableIntStateOf(0)
    private var openPlanTick by mutableIntStateOf(0)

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
    }

    companion object {
        const val EXTRA_OPEN_NOTIFICATIONS = "open_notifications"
        const val EXTRA_OPEN_PLAN = "open_plan"
    }
}
