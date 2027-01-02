package com.kshitiz.samachar24.util

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.kshitiz.samachar24.worker.FeedSyncWorker

/** Whether the phone lets the app show breaking news alerts, apart from the app's own switch. */
fun Context.canShowAlerts(): Boolean {
    val manager = NotificationManagerCompat.from(this)
    // The channel only exists once an alert was shown; people can block it on its own
    val isBlocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        manager.getNotificationChannel(FeedSyncWorker.CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE
    return manager.areNotificationsEnabled() && !isBlocked
}

/** Android stops showing its permission question after two refusals; this screen always works. */
fun Context.openNotificationSettings() {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    }
    startActivity(intent)
}
