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
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import java.util.Locale

class GalleryService : Service() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(L10n.wrap(base))
    }

    companion object {
        const val ACTION_START = "com.example.photoshare.START"
        const val ACTION_STOP = "com.example.photoshare.STOP"
        private const val CHANNEL_ID = "gallery_server"
        // شناسهٔ کانال را تغییر دادیم تا اندروید کانال قبلی (بدون صدا) را کنار بگذارد
        // و کانال تازه با صدای اختصاصی ساخته شود.
        private const val PAYMENT_CHANNEL_ID = "customer_payment_v2"
        private const val LEGACY_PAYMENT_CHANNEL_ID = "customer_payment"
        private const val NOTIFICATION_ID = 1
        private const val PAYMENT_NOTIFICATION_ID = 2
        private const val TAG = "PhotoShare"

        // آیا سرور روشن است؟ (صفحهٔ اصلی از این برای نمایش وضعیت استفاده می‌کند)
        @Volatile
        var running = false

        // برای اینکه دو اعلان پشت‌سرهم صدای تکراری پخش نکنند
        @Volatile
        private var lastChimeAt = 0L

        private fun ensurePaymentChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            // کانال نسخهٔ قبل (که صدای اختصاصی نداشت) حذف می‌شود
            nm.deleteNotificationChannel(LEGACY_PAYMENT_CHANNEL_ID)

            // همیشه دوباره ساخته می‌شود تا نام و توضیح با زبان فعلی هماهنگ بماند
            // (اندروید برای کانال موجود فقط نام/توضیح را به‌روز می‌کند.)
            // فرم «type/name» پایدارتر از شناسهٔ عددی است و بعد از آپدیت خراب نمی‌شود
            val soundUri = Uri.parse(
                "android.resource://${context.packageName}/raw/payment_chime"
            )
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val ch = NotificationChannel(
                PAYMENT_CHANNEL_ID,
                L10n.t(context, R.string.notif_channel_payment),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = L10n.t(context, R.string.notif_channel_payment_desc)
                setSound(soundUri, attrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 120, 80, 120)
                enableLights(true)
                lightColor = Ui.cAccentLight
                setShowBadge(true)
            }
            nm.createNotificationChannel(ch)
        }

        // اگر به هر دلیلی صدای کانال پخش نشود (سایلنت، DND، کم بودن صدای اعلان،
        // خاموش بودن اعلان‌ها یا سایلنت بودن کانال) خودمان جیرینگ را پخش می‌کنیم.
        private fun shouldPlayChime(context: Context, nm: NotificationManager): Boolean {
            if (!nm.areNotificationsEnabled()) return true
            val channel = nm.getNotificationChannel(PAYMENT_CHANNEL_ID) ?: return true
            if (channel.importance < NotificationManager.IMPORTANCE_DEFAULT) return true
            if (channel.sound == null) return true

            val am = context.getSystemService(AudioManager::class.java)
            if (am != null) {
                if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return true
                if (am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0) return true
            }
            if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                return true
            }
            return false
        }

        private fun playChime(context: Context) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastChimeAt < 1200L) return
            lastChimeAt = now

            try {
                val afd = context.resources.openRawResourceFd(R.raw.payment_chime) ?: return
                val player = MediaPlayer()
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        // مسیر پشتیبان از استریم آلارم استفاده می‌کند تا در حالت سایلنت هم شنیده شود
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                afd.use {
                    player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                player.setOnCompletionListener { it.release() }
                player.setOnErrorListener { p, _, _ ->
                    p.release()
                    true
                }
                player.prepare()
                player.start()
            } catch (e: Exception) {
                Log.e(TAG, "Unable to play payment chime", e)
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
                val bonus = if (freeN > 0) L10n.t(context, R.string.notif_free_suffix, freeN) else ""
                L10n.t(context, R.string.notif_body_price, photoCount, bonus, total)
            } else {
                L10n.t(context, R.string.notif_body_no_price, photoCount)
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
                .setContentTitle(L10n.t(context, R.string.notif_payment_title))
                .setContentText(body)
                .setSmallIcon(R.drawable.ic_card)
                .setColor(Ui.cPrimary)
                .setContentIntent(open)
                .setAutoCancel(true)
                // هر بار که مشتری انتخاب/پرداخت را ثبت می‌کند دوباره صدا بدهد
                .setOnlyAlertOnce(false)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build()

            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.notify(PAYMENT_NOTIFICATION_ID, notification)
            // اگر کانال/گوشی صدا را خفه کرده باشد، جیرینگ را خودمان پخش می‌کنیم
            if (shouldPlayChime(context, nm)) playChime(context)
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
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.gallery_server),
                NotificationManager.IMPORTANCE_LOW
            )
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
            getString(R.string.notif_stop),
            stop
        ).build()

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_server_running))
            .setContentText(getString(R.string.notif_server_running_desc))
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
