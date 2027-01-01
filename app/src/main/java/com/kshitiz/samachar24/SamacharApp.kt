package com.kshitiz.samachar24

import android.app.Application
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.bumptech.glide.Glide
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader
import com.bumptech.glide.load.model.GlideUrl
import com.google.android.material.color.DynamicColors
import com.kshitiz.samachar24.util.PictureDownloads
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.worker.FeedSyncWorker
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import java.io.InputStream
import javax.inject.Inject

@HiltAndroidApp
class SamacharApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var okHttpClient: OkHttpClient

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
        limitPictureDownloads()
        FeedSyncWorker.schedule(this, prefs.getRefreshIntervalMinutes())
    }

    private fun limitPictureDownloads() {
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val downloads = PictureDownloads(
            maxBytes = { if (connectivity.isActiveNetworkMetered) MAX_MOBILE_PICTURE_BYTES else Long.MAX_VALUE },
            readSize = { start ->
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(start, 0, start.size, size)
                if (size.outWidth > 0) size.outWidth to size.outHeight else null
            }
        )
        // Glide keeps its own copies, so the shared cache is left to feeds and articles
        val client = okHttpClient.newBuilder().cache(null).addInterceptor(downloads).build()
        Glide.get(this).registry.replace(
            GlideUrl::class.java, InputStream::class.java, OkHttpUrlLoader.Factory(client)
        )
    }

    private companion object {
        const val MAX_MOBILE_PICTURE_BYTES = 500L * 1024L
    }
}

