package com.arun.kith.notifications

import android.app.Application
import android.os.Bundle

/**
 * Tracks whether any Kith activity is visible. The snapshot listener skips local
 * notifications while the user is already looking at the app.
 */
object KithAppVisibility {
    @Volatile
    var isForeground: Boolean = false
        private set

    private var startedActivities = 0

    fun install(application: Application) {
        application.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityStarted(activity: android.app.Activity) {
                    startedActivities += 1
                    isForeground = true
                }

                override fun onActivityStopped(activity: android.app.Activity) {
                    startedActivities = (startedActivities - 1).coerceAtLeast(0)
                    isForeground = startedActivities > 0
                }

                override fun onActivityCreated(activity: android.app.Activity, state: Bundle?) = Unit
                override fun onActivityResumed(activity: android.app.Activity) = Unit
                override fun onActivityPaused(activity: android.app.Activity) = Unit
                override fun onActivitySaveInstanceState(activity: android.app.Activity, state: Bundle) = Unit
                override fun onActivityDestroyed(activity: android.app.Activity) = Unit
            }
        )
    }

    internal fun resetForTests() {
        startedActivities = 0
        isForeground = false
    }
}
