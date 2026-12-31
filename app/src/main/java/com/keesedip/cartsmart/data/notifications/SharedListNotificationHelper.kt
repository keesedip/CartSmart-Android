package com.keesedip.cartsmart.data.notifications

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
import com.keesedip.cartsmart.MainActivity
import com.keesedip.cartsmart.R
import com.keesedip.cartsmart.domain.sync.SharedListChangeDetector
import com.keesedip.cartsmart.domain.sync.SharedListChangeEvent

class SharedListNotificationHelper(context: Context) {

    private val appContext = context.applicationContext

    fun ensureChannel() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = CHANNEL_DESCRIPTION
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun notifyChange(
        listId: String,
        listName: String,
        listIcon: String,
        event: SharedListChangeEvent,
    ) {
        if (!hasNotificationPermission()) return
        ensureChannel()

        val formatted = SharedListChangeDetector.formatNotification(
            listName = listName,
            listIcon = listIcon,
            event = event,
        )

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_LIST_ID, listId)
        }
        val notificationId = (listId.hashCode() * 31) + formatted.kindOrdinal
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_cart)
            .setContentTitle(formatted.title)
            .setContentText(formatted.body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        formatted.expandedBody?.let { longText ->
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(longText))
        }

        runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
        }
    }

    companion object {
        const val CHANNEL_ID = "cartsmart_shared_updates"
        private const val CHANNEL_NAME = "Geteilte Einkaufslisten"
        private const val CHANNEL_DESCRIPTION =
            "Benachrichtigungen über neue Artikel, abgeschlossene Einkäufe, Kategorien und Reihenfolge in geteilten Listen."
        const val EXTRA_OPEN_LIST_ID = "com.keesedip.cartsmart.extra.OPEN_LIST_ID"
    }
}
