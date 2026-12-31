package com.kshitiz.samachar24.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.ui.model.StoryClusterer
import com.kshitiz.samachar24.ui.screen.DetailFeed
import com.kshitiz.samachar24.util.SharedPrefManager
import com.kshitiz.samachar24.util.TextUtils
import com.kshitiz.samachar24.widget.SamacharWidgetProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@HiltWorker
class FeedSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val newsRepository: NewsRepository,
    private val newsDao: NewsDao
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val WORK_NAME = "samachar_periodic_sync"
        private const val CHANNEL_ID = "breaking_news_channel"

        fun schedule(context: Context, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (intervalMinutes == SharedPrefManager.REFRESH_MANUAL) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val safeMinutes = intervalMinutes.toLong().coerceAtLeast(15L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<FeedSyncWorker>(safeMinutes, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }

    override suspend fun doWork(): Result {
        val prefs = SharedPrefManager(applicationContext)
        return try {
            val refreshResult = newsRepository.refreshFeeds(forceRefresh = true)

            // Refresh home screen widget with latest headlines
            SamacharWidgetProvider.updateAllWidgets(applicationContext)

            // Wi-Fi pre-fetching for offline reading
            if (refreshResult.isSuccess && prefs.isWifiPrefetchEnabled()) {
                val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                val isUnmetered = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true ||
                    caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
                if (isUnmetered) {
                    newsRepository.prefetchTopArticles(15)
                }
            }

            // Optional breaking news notification for stories covered by 3+ outlets
            if (refreshResult.isSuccess && prefs.isBreakingNotificationsEnabled()) {
                val recent = newsDao.getItemsSince(
                    System.currentTimeMillis() - TimeUnit.HOURS.toMillis(6)
                )
                val hotCluster = StoryClusterer.cluster(recent)
                    .firstOrNull { it.totalSourceCount >= 3 }
                if (hotCluster != null && hotCluster.lead.id !in prefs.getNotifiedClusterKeys()) {
                    showBreakingNotification(
                        articleId = hotCluster.lead.id,
                        title = TextUtils.parseHtml(hotCluster.lead.title).toString().trim(),
                        sourceCount = hotCluster.totalSourceCount
                    )
                    prefs.markClusterNotified(hotCluster.lead.id)
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun showBreakingNotification(articleId: String, title: String, sourceCount: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Breaking News",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for top stories covered by multiple Nepali outlets"
            }
            nm.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, DetailFeed::class.java).apply {
            putExtra(DetailFeed.EXTRA_NEWS_ID, articleId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            articleId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_news)
            .setContentTitle("Trending · $sourceCount Nepali outlets")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(articleId.hashCode(), notification)
    }
}
