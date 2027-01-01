package com.tensei.upscale

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlin.math.max
import kotlin.math.min

class ProgressService : Service() {
    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        runCatching {
            ServiceCompat.startForeground(this, RUNNING, latest ?: progress(this, null, 0, null), type)
        }
        if (intent?.action == STOP) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else if (wake == null) {
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TenSei:enhance")
                .apply { acquire(20 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
    }

    companion object {
        private const val CHANNEL = "enhance"
        private const val RUNNING = 1
        private const val FINISHED = 2
        private const val STOP = "stop"
        private var latest: Notification? = null

        private fun manager(context: Context): NotificationManager {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL, "Enhancing photos", NotificationManager.IMPORTANCE_LOW)
                )
            }
            return manager
        }

        private fun base(context: Context, picture: Bitmap?): NotificationCompat.Builder {
            val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val builder = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_tensei_star)
                .setOnlyAlertOnce(true)
                .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            if (picture != null) {
                val scale = min(1f, 640f / max(picture.width, picture.height))
                val small = Bitmap.createScaledBitmap(
                    picture, max(1, (picture.width * scale).toInt()), max(1, (picture.height * scale).toInt()), true
                )
                builder.setLargeIcon(small)
                    .setStyle(NotificationCompat.BigPictureStyle().bigPicture(small).bigLargeIcon(null as Bitmap?))
            }
            return builder
        }

        private fun progress(context: Context, picture: Bitmap?, percent: Int, secondsLeft: Int?): Notification {
            manager(context)
            val left = when {
                secondsLeft == null -> "estimating time"
                secondsLeft >= 60 -> "${secondsLeft / 60}m ${secondsLeft % 60}s left"
                else -> "${max(1, secondsLeft)}s left"
            }
            return base(context, picture)
                .setContentTitle("Enhancing your photo")
                .setContentText("$percent%  \u00b7  $left")
                .setProgress(100, percent, false)
                .setOngoing(true)
                .build()
        }

        fun start(context: Context, picture: Bitmap?) {
            latest = progress(context, picture, 0, null)
            manager(context).cancel(FINISHED)
            runCatching {
                val intent = Intent(context, ProgressService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                else context.startService(intent)
            }
        }

        fun update(context: Context, picture: Bitmap?, percent: Int, secondsLeft: Int?) {
            val notification = progress(context, picture, percent, secondsLeft)
            latest = notification
            runCatching { manager(context).notify(RUNNING, notification) }
        }

        fun stop(context: Context) {
            runCatching { context.startService(Intent(context, ProgressService::class.java).setAction(STOP)) }
        }

        fun finished(context: Context, picture: Bitmap?, detail: String) {
            val notification = base(context, picture)
                .setContentTitle("Your photo is ready")
                .setContentText(detail)
                .setAutoCancel(true)
                .build()
            runCatching { manager(context).notify(FINISHED, notification) }
        }
    }
}
