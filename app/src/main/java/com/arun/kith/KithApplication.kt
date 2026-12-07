package com.arun.kith

import android.app.Application
import com.arun.kith.data.repository.FirebaseKithRepository
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.repository.KithRepository
import com.arun.kith.diagnostics.Diagnostics
import com.arun.kith.notifications.KithAppVisibility
import com.arun.kith.notifications.KithNotifications
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class KithApplication : Application() {
    lateinit var repository: KithRepository
        private set

    override fun onCreate() {
        super.onCreate()
        Diagnostics.install(this)
        KithAppVisibility.install(this)
        KithNotifications.ensureChannel(this)
        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        if (firebaseReady) {
            // App Check must be installed before the first Firebase service call.
            // Debug builds use the debug provider so the token can be registered in
            // the console; release builds use Play Integrity.
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                if (BuildConfig.DEBUG) {
                    DebugAppCheckProviderFactory.getInstance()
                } else {
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                }
            )
        }
        repository = if (firebaseReady) {
            FirebaseKithRepository(this)
        } else {
            InMemoryKithRepository(isFirebaseConfigured = false, seedSampleData = true)
        }
    }
}
