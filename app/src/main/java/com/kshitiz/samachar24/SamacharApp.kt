package com.kshitiz.samachar24

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.kshitiz.samachar24.util.SharedPrefManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SamacharApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = SharedPrefManager(this)
        AppCompatDelegate.setDefaultNightMode(prefs.getThemeMode())
    }
}
