package com.kshitiz.samachar24.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.app.TaskStackBuilder
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.repository.NewsRepository
import com.kshitiz.samachar24.ui.MainActivity
import com.kshitiz.samachar24.ui.screen.DetailFeed
import com.kshitiz.samachar24.util.NepaliDateConverter
import com.kshitiz.samachar24.util.TextUtils
import com.kshitiz.samachar24.util.localized
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SamacharWidgetProvider : AppWidgetProvider() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun newsRepository(): NewsRepository
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, SamacharWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) {
                val intent = Intent(context, SamacharWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }

    /** Opens the article with the home screen behind it, so Back returns to the app. */
    private fun articleIntent(context: Context, articleId: String): PendingIntent? =
        TaskStackBuilder.create(context)
            .addNextIntent(Intent(context, MainActivity::class.java))
            .addNextIntent(
                Intent(context, DetailFeed::class.java).putExtra(DetailFeed.EXTRA_NEWS_ID, articleId)
            )
            .getPendingIntent(
                articleId.hashCode(),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    WidgetEntryPoint::class.java
                )
                val repository = entryPoint.newsRepository()
                // Same pool of recent articles as the main feed
                val latest = repository.getSourceFilter()
                    .headlines(repository.getTopLatest(250), limit = 3)
                val bsDate = NepaliDateConverter.getTodayBsString()
                val appName = context.localized(R.string.app_name)
                val header = if (bsDate.isNotBlank()) "$appName · $bsDate" else appName

                val openAppIntent = Intent(context, MainActivity::class.java)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                for (widgetId in appWidgetIds) {
                    val views = RemoteViews(context.packageName, R.layout.widget_samachar)
                    views.setTextViewText(R.id.widget_header, header)
                    views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                    val slotIds = listOf(R.id.widget_item_1, R.id.widget_item_2, R.id.widget_item_3)
                    slotIds.forEachIndexed { idx, viewId ->
                        val item = latest.getOrNull(idx)
                        if (item != null) {
                            val cleanTitle = TextUtils.parseHtml(item.title).toString().trim()
                            views.setTextViewText(viewId, "• $cleanTitle")
                            views.setOnClickPendingIntent(viewId, articleIntent(context, item.id))
                        } else {
                            views.setTextViewText(
                                viewId,
                                if (idx == 0) context.localized(R.string.widget_empty) else ""
                            )
                            views.setOnClickPendingIntent(viewId, pendingIntent)
                        }
                    }

                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (_: Exception) {
                // Ignore widget render exceptions
            } finally {
                pendingResult.finish()
            }
        }
    }
}

