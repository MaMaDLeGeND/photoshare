package com.example.photoshare

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.PowerManager

class GalleryService : Service() {

    companion object {
        const val ACTION_START = "com.example.photoshare.START"
        const val ACTION_STOP = "com.example.photoshare.STOP"
        private const val CHANNEL_ID = "gallery_server"
        private const val NOTIFICATION_ID = 1

        // آیا سرور روشن است؟ (صفحهٔ اصلی از این برای نمایش وضعیت استفاده می‌کند)
        @Volatile
        var running = false
    }

    private var server: GalleryServer? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "سرور گالری", NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // اندروید می‌خواهد سریع بعد از شروع سرویس، اعلان نشان داده شود
        startForeground(NOTIFICATION_ID, buildNotification())

        if (intent?.action == ACTION_STOP) {
            stopServer()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startServer()
        // اگر اندروید سرویس را کشت، دوباره روشنش کن
        return START_STICKY
    }

    private fun startServer() {
        if (server == null) {
            server = GalleryServer(applicationContext).also { it.start() }
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PhotoShare:server").apply {
                acquire(12 * 60 * 60 * 1000L)   // حداکثر ۱۲ ساعت
            }
        }
        running = true
    }

    private fun stopServer() {
        server?.stop()
        server = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        running = false
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, GalleryService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "خاموش کردن",
            stop
        ).build()

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("سرور گالری روشن است")
            .setContentText("عکس‌ها برای مشتری در دسترس است")
            .setSmallIcon(android.R.drawable.ic_menu_gallery)
            .setContentIntent(open)
            .addAction(stopAction)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }
}