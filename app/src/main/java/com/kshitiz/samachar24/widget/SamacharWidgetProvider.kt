package com.kshitiz.samachar24.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.kshitiz.samachar24.R
import com.kshitiz.samachar24.data.local.dao.NewsDao
import com.kshitiz.samachar24.ui.MainActivity
import com.kshitiz.samachar24.util.NepaliDateConverter
import com.kshitiz.samachar24.util.TextUtils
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
        fun newsDao(): NewsDao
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
                val newsDao = entryPoint.newsDao()
                val latest = newsDao.getTopLatest(3)
                val bsDate = NepaliDateConverter.getTodayBsString()
                val header = if (bsDate.isNotBlank()) "Samachar24 · $bsDate" else "Samachar24"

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
                        } else {
                            views.setTextViewText(viewId, "")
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

