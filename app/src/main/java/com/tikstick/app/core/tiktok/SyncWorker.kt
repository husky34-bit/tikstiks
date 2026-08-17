package com.tikstick.app.core.tiktok

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tikstick.app.MainActivity
import com.tikstick.app.R
import com.tikstick.app.TikStickApplication
import com.tikstick.app.core.pack.AutoPackBuilder
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager worker that silently syncs TikTok favorites.
 * Runs at most once per app launch (enqueued as KEEP policy so it doesn't duplicate).
 * Shows a notification only if new favorites are found.
 */
class SyncWorker(
    private val context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val WORK_NAME = "tiktok_favorites_sync"
        private const val NOTIFICATION_CHANNEL_ID = "tikstick_sync"
        private const val NOTIFICATION_ID = 1001

        /**
         * Enqueues a periodic sync that runs at most once every 6 hours.
         * Safe to call repeatedly — won't duplicate due to KEEP policy.
         */
        fun enqueue(context: Context) {
            if (!TikTokSessionManager.isSessionActive(context)) return

            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .addTag(WORK_NAME)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        /**
         * Cancels the periodic sync (e.g. when user logs out).
         */
        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }

        /**
         * Runs a one-time silent sync when the app opens.
         * Only fires if session is active.
         */
        fun runOnce(context: Context) {
            if (!TikTokSessionManager.isSessionActive(context)) return
            val request = androidx.work.OneTimeWorkRequestBuilder<SyncWorker>()
                .addTag("${WORK_NAME}_once")
                .build()
            WorkManager.getInstance(context).enqueue(request)
        }
    }

    override suspend fun doWork(): Result {
        if (!TikTokSessionManager.isSessionActive(context)) {
            return Result.success()
        }

        return try {
            val repository = TikStickApplication.instance.stickerPackRepository
            val cookieHeader = TikTokSessionManager.getCookieHeader(context) ?: return Result.success()

            var newCount = 0
            TikTokFavoritesImporter.fetchFavorites(context).collect { progress ->
                if (progress is TikTokFavoritesImporter.ImportProgress.Done) {
                    val newItems = progress.items.filter {
                        !AutoPackBuilder.isAlreadyImported(context, it.id)
                    }
                    newCount = newItems.size
                }
            }

            if (newCount > 0) {
                showNewFavoritesNotification(newCount)
            }

            TikTokSessionManager.touchSession(context)
            Result.success()
        } catch (e: Exception) {
            android.util.Log.w("SyncWorker", "Sync failed silently: ${e.message}")
            Result.retry()
        }
    }

    private fun showNewFavoritesNotification(count: Int) {
        createNotificationChannel()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("navigate_to", "favorites_grid")
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentTitle("TikStick")
            .setContentText(
                if (count == 1) "1 nuevo sticker de TikTok listo para WhatsApp"
                else "$count nuevos stickers de TikTok listos para WhatsApp"
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Sincronización de TikTok",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notificaciones de nuevos stickers de TikTok"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }
}
