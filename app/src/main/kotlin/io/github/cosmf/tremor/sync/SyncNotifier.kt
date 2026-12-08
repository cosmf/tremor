package io.github.cosmf.tremor.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * The "synced" notification posted by [SyncWorker] when a sync brought news (new earthquakes, or felt
 * reports that got through). On Android 13+ it needs the POST_NOTIFICATIONS
 * runtime permission, which the list screen asks for (see NotificationPermissionBanner). Without it,
 * this returns quietly: the sync still happened, only the notification is skipped.
 */
object SyncNotifier {
    private const val CHANNEL_ID = "sync"
    private const val NOTIFICATION_ID = 1

    fun notifySynced(context: Context, newQuakes: Int, reportsSent: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val manager = NotificationManagerCompat.from(context)
        // Low importance: no sound, no heads-up. Creating an existing channel again is a no-op.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Sync", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "When Tremor has refreshed earthquakes or sent your reports" },
        )
        val text = listOfNotNull(
            if (newQuakes > 0) "$newQuakes new earthquake(s)" else null,
            if (reportsSent > 0) "$reportsSent felt report(s) sent" else null,
        ).joinToString(" · ")
        // Tapping it opens the app the way the launcher icon does (resumes the existing task).
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Tremor synced")
            .setContentText(text)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification) // one id: a new sync replaces the old message
        } catch (e: SecurityException) {
            // The permission was revoked between the check and the call: skip, as above.
        }
    }
}
