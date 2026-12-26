package com.stillmind.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import com.stillmind.app.StillMindApp
import com.stillmind.app.domain.PauseInterceptDecision
import com.stillmind.app.ui.pause.MindfulnessPauseActivity
import com.stillmind.app.util.InstalledApps

class MindfulnessAccessibilityService : AccessibilityService() {
    private var lastForegroundPackage: String? = null
    private var launcherPackages: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        launcherPackages = resolveLauncherPackages()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString().orEmpty()
        if (packageName.isBlank()) return
        if (packageName == lastForegroundPackage) return
        lastForegroundPackage = packageName

        val app = application as? StillMindApp ?: return
        val manager = app.container.pauseSessionManager
        if (launcherPackages.isEmpty()) {
            launcherPackages = resolveLauncherPackages()
        }
        val decision = manager.evaluateLaunch(
            packageName = packageName,
            ownPackage = this.packageName,
            launcherPackages = launcherPackages,
        )
        val intercept = decision as? PauseInterceptDecision.Intercept ?: return
        val label = InstalledApps.labelFor(this, intercept.packageName)
        val intent = Intent(this, MindfulnessPauseActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
            )
            putExtra(MindfulnessPauseActivity.EXTRA_PACKAGE, intercept.packageName)
            putExtra(MindfulnessPauseActivity.EXTRA_LABEL, label)
            putExtra(MindfulnessPauseActivity.EXTRA_ATTEMPT, intercept.attemptNumber)
            putExtra(MindfulnessPauseActivity.EXTRA_DURATION_SECONDS, intercept.pauseDurationSeconds)
        }
        startActivity(intent)
    }

    override fun onInterrupt() = Unit

    private fun resolveLauncherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }
}
