package com.kshitiz.samachar24

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.google.android.material.color.DynamicColors
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.worker.FeedSyncWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SamacharApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        val prefs = SharedPrefManager(this)
        AppCompatDelegate.setDefaultNightMode(prefs.getThemeMode())
        if (prefs.isDynamicColorEnabled()) {
            DynamicColors.applyToActivitiesIfAvailable(this)
        }
        FeedSyncWorker.schedule(this, prefs.getRefreshIntervalMinutes())
    }
}

