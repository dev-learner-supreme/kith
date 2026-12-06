package com.arun.kith

import android.app.Application
import com.arun.kith.data.repository.FirebaseKithRepository
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.repository.KithRepository
import com.arun.kith.diagnostics.Diagnostics
import com.google.firebase.FirebaseApp

class KithApplication : Application() {
    lateinit var repository: KithRepository
        private set

    override fun onCreate() {
        super.onCreate()
        Diagnostics.install(this)
        val firebaseReady = FirebaseApp.getApps(this).isNotEmpty()
        repository = if (firebaseReady) {
            FirebaseKithRepository(this)
        } else {
            InMemoryKithRepository(isFirebaseConfigured = false, seedSampleData = true)
        }
    }
}
