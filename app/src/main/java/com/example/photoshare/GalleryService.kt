package com.example.photoshare

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import java.util.Locale

class GalleryService : Service() {

    companion object {
        const val ACTION_START = "com.example.photoshare.START"
        const val ACTION_STOP = "com.example.photoshare.STOP"
        private const val CHANNEL_ID = "gallery_server"
        private const val PAYMENT_CHANNEL_ID = "customer_payment"
        private const val NOTIFICATION_ID = 1
        private const val PAYMENT_NOTIFICATION_ID = 2

        // آیا سرور روشن است؟ (صفحهٔ اصلی از این برای نمایش وضعیت استفاده می‌کند)
        @Volatile
        var running = false

        private fun ensurePaymentChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(PAYMENT_CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    PAYMENT_CHANNEL_ID,
                    "اطلاع‌رسانی پرداخت مشتری",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "اعلان هنگام ثبت انتخاب و ورود مشتری به مرحلهٔ پرداخت"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 90, 70, 90)
                }
                nm.createNotificationChannel(ch)
            }
        }

        fun notifyCustomerPaying(context: Context, photoCount: Int) {
            if (photoCount <= 0) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            ensurePaymentChannel(context)
            val pr = AppSettings.pricing(context)
            val body = if (pr.perPhoto > 0L) {
                val total = String.format(Locale.US, "%,d", AppSettings.priceFor(context, photoCount))
                val freeN = AppSettings.freeCount(context, photoCount)
                val bonus = if (freeN > 0) " ($freeN رایگان)" else ""
                "$photoCount عکس$bonus · مبلغ: $total تومان"
            } else {
                "$photoCount عکس انتخاب شده و منتظر تأیید شماست"
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val open = PendingIntent.getActivity(
                context,
                2,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = Notification.Builder(context, PAYMENT_CHANNEL_ID)
                .setContentTitle("مشتری در حال انجام پرداخت است")
                .setContentText(body)
                .setSmallIcon(R.drawable.ic_card)
                .setColor(Ui.cPrimary)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .build()

            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.notify(PAYMENT_NOTIFICATION_ID, notification)
        }

        fun clearPaymentNotification(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.cancel(PAYMENT_NOTIFICATION_ID)
        }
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
        ensurePaymentChannel(this)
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
        clearPaymentNotification(this)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val open = PendingIntent.getActivity(
            this, 0, openIntent,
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
            .setSmallIcon(R.drawable.ic_camera_logo)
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
