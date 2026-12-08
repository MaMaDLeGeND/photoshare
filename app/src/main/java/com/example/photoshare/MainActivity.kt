package com.example.photoshare

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.util.Locale

class MainActivity : Activity() {

    private val pickPhotos = 1001

    // سرور حالا داخل GalleryService اجرا می‌شود؛ اینجا فقط وضعیتش را نشان می‌دهیم
    private var serverOn = false
    private var albumUrl: String? = null
    private var showingWifi = true

    private lateinit var setupHint: TextView
    private lateinit var photoInfo: TextView
    private lateinit var startButton: Button
    private lateinit var qr: ImageView
    private lateinit var caption: TextView
    private lateinit var switchButton: Button
    private lateinit var selInfo: TextView
    private lateinit var thumbRow: LinearLayout
    private lateinit var confirmButton: Button
    private lateinit var resetButton: Button
    private var lastSelectionKey = ""

    private val handler = Handler(Looper.getMainLooper())
    private val poller = object : Runnable {
        override fun run() {
            syncServerState()
            refreshSelection()
            handler.postDelayed(this, 2000)
        }
    }

    // توکن مشتری فعلی
    private fun token(): String = AppSettings.currentToken(this)

    private fun refreshPhotoCount() {
        photoInfo.text = "تعداد عکس‌های آلبوم: ${AlbumStore.listIds(this, token()).size}"
    }

    private fun refreshSetupHint() {
        val missing = AppSettings.wifiName(this).isEmpty()
        setupHint.visibility = if (missing) View.VISIBLE else View.GONE
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2001)
        }
    }

    // آدرس آلبوم را از IP فعلی گوشی می‌سازد
    private fun computeAlbumUrl() {
        val ip = getLocalIp()
        albumUrl = if (ip == null) null else "http://$ip:8080/a/${token()}"
    }

    // وضعیت واقعی سرویس را با صفحه هماهنگ می‌کند
    // (مثلاً اگر عکاس از اعلان «خاموش کردن» را زد، یا هات‌اسپات تازه روشن شد)
    private fun syncServerState() {
        val actual = GalleryService.running
        var changed = false
        if (actual != serverOn) {
            serverOn = actual
            changed = true
        }
        if (serverOn && albumUrl == null) {
            computeAlbumUrl()
            if (albumUrl != null) changed = true
        }
        if (changed) updateServerUi()
    }

    private fun updateServerUi() {
        startButton.text = if (serverOn) "خاموش کردن سرور" else "روشن کردن سرور"
        if (serverOn) {
            showCurrent()
        } else {
            albumUrl = null
            qr.setImageDrawable(null)
            caption.text = ""
            switchButton.visibility = View.GONE
        }
    }

    // نمایش QR وای‌فای یا QR آلبوم
    private fun showCurrent() {
        val url = albumUrl
        if (url == null) {
            qr.setImageDrawable(null)
            switchButton.visibility = View.GONE
            caption.text = if (serverOn) "آدرس پیدا نشد. اول هات‌اسپات را روشن کن." else ""
            return
        }
        val ssid = AppSettings.wifiName(this)
        val hasWifi = ssid.isNotEmpty()
        if (!hasWifi) showingWifi = false
        switchButton.visibility = if (hasWifi) View.VISIBLE else View.GONE

        if (showingWifi) {
            qr.setImageBitmap(makeQr(wifiQrText(ssid, AppSettings.wifiPassword(this))))
            caption.text = "مرحله ۱: مشتری این QR را اسکن کند تا به وای‌فای وصل شود"
            switchButton.text = "مرحله ۲: نمایش QR آلبوم"
        } else {
            qr.setImageBitmap(makeQr(url))
            caption.text = if (hasWifi) {
                "مرحله ۲: اسکن برای دیدن آلبوم\n$url"
            } else {
                "اسکن برای دیدن آلبوم\n$url\n(برای اتصال خودکار به وای‌فای، از ⚙ تنظیمات نام و رمز هات‌اسپات را وارد کن.)"
            }
            switchButton.text = "برگشت به QR وای‌فای"
        }
    }

    private fun decodeThumb(file: File): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        return BitmapFactory.decodeFile(file.path, opts)
    }

    // نمایش انتخاب مشتری روی گوشی عکاس
    private fun refreshSelection() {
        val t = token()
        val ids = AlbumStore.loadSelection(this, t)
        val paid = AlbumStore.isPaid(this, t)
        val key = t + "|" + ids.joinToString(",") + "|" + paid
        if (key == lastSelectionKey) return
        lastSelectionKey = key

        thumbRow.removeAllViews()
        if (ids.isEmpty()) {
            selInfo.text = "هنوز مشتری انتخابی ثبت نکرده است."
            confirmButton.visibility = View.GONE
            resetButton.visibility = View.GONE
            return
        }

        val priceText = String.format(Locale.US, "%,d", AppSettings.priceFor(this, ids.size))
        selInfo.text = if (paid) {
            "✅ پرداخت تأیید شد و عکس‌ها برای مشتری باز شد.\n${ids.size} عکس · $priceText تومان"
        } else {
            "مشتری ${ids.size} عکس انتخاب کرده است.\nمبلغ: $priceText تومان\nبعد از دریافت پول، تأیید کن."
        }
        confirmButton.visibility = if (paid) View.GONE else View.VISIBLE
        resetButton.visibility = View.VISIBLE

        for (id in ids) {
            val file = AlbumStore.previewFile(this, t, id) ?: continue
            val bmp = decodeThumb(file) ?: continue
            val iv = ImageView(this)
            iv.setImageBitmap(bmp)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            val lp = LinearLayout.LayoutParams(220, 293)
            lp.setMargins(6, 0, 6, 0)
            iv.layoutParams = lp
            thumbRow.addView(iv)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(48, 48, 48, 48)
        }

        val settingsButton = Button(this).apply { text = "⚙ تنظیمات" }

        val title = TextView(this).apply {
            text = "سرور گالری"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        setupHint = TextView(this).apply {
            text = "برای شروع، از ⚙ تنظیمات نام و رمز هات‌اسپات و شمارهٔ کارت را وارد کن."
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        photoInfo = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
        }

        val newCustomerButton = Button(this).apply {
            text = "🆕 مشتری جدید (پاک کردن آلبوم قبلی)"
        }
        val pickButton = Button(this).apply { text = "افزودن عکس به آلبوم" }
        startButton = Button(this).apply { text = "روشن کردن سرور" }

        qr = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(700, 700)
        }

        caption = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setTextIsSelectable(true)
        }

        switchButton = Button(this).apply { visibility = View.GONE }

        val selTitle = TextView(this).apply {
            text = "— انتخاب مشتری —"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 16)
        }

        selInfo = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
        }

        thumbRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val thumbScroll = HorizontalScrollView(this).apply { addView(thumbRow) }

        confirmButton = Button(this).apply {
            text = "پرداخت تأیید شد، ارسال کن"
            visibility = View.GONE
        }

        resetButton = Button(this).apply {
            text = "پاک کردن انتخاب و پرداخت"
            visibility = View.GONE
        }

        settingsButton.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        pickButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            startActivityForResult(intent, pickPhotos)
        }

        startButton.setOnClickListener {
            if (!serverOn) {
                askNotificationPermission()
                GalleryService.running = true
                startForegroundService(
                    Intent(this, GalleryService::class.java).setAction(GalleryService.ACTION_START)
                )
                serverOn = true
                showingWifi = true
                computeAlbumUrl()
            } else {
                GalleryService.running = false
                startService(
                    Intent(this, GalleryService::class.java).setAction(GalleryService.ACTION_STOP)
                )
                serverOn = false
            }
            updateServerUi()
        }

        switchButton.setOnClickListener {
            showingWifi = !showingWifi
            showCurrent()
        }

        newCustomerButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("مشتری جدید")
                .setMessage(
                    "همهٔ عکس‌های این مشتری از برنامه پاک می‌شود و مشتری قبلی " +
                            "دیگر به آلبوم دسترسی ندارد. (عکس‌های گالری گوشی دست‌نخورده می‌مانند.)\n\n" +
                            "مطمئن شو مشتری قبلی عکس‌هایش را ذخیره کرده است."
                )
                .setPositiveButton("بله، مشتری جدید") { _, _ ->
                    val old = token()
                    AppSettings.startNewToken(this)
                    Thread { AlbumStore.deleteAlbum(applicationContext, old) }.start()
                    lastSelectionKey = "reset"
                    if (serverOn) {
                        showingWifi = true
                        computeAlbumUrl()
                        updateServerUi()
                    }
                    refreshPhotoCount()
                    refreshSelection()
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        confirmButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("تأیید پرداخت")
                .setMessage("پول دریافت شده است؟ با تأیید، عکس‌های اصلی برای مشتری باز می‌شود.")
                .setPositiveButton("بله، ارسال کن") { _, _ ->
                    AlbumStore.setPaid(this, token(), true)
                    refreshSelection()
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        resetButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("پاک کردن")
                .setMessage("انتخاب مشتری و وضعیت پرداخت پاک شود؟ (عکس‌های آلبوم می‌مانند)")
                .setPositiveButton("بله، پاک کن") { _, _ ->
                    AlbumStore.resetSelection(this, token())
                    refreshSelection()
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        layout.addView(settingsButton)
        layout.addView(title)
        layout.addView(setupHint)
        layout.addView(photoInfo)
        layout.addView(newCustomerButton)
        layout.addView(pickButton)
        layout.addView(startButton)
        layout.addView(qr)
        layout.addView(caption)
        layout.addView(switchButton)
        layout.addView(selTitle)
        layout.addView(selInfo)
        layout.addView(thumbScroll)
        layout.addView(confirmButton)
        layout.addView(resetButton)

        val scroll = ScrollView(this)
        scroll.addView(layout)
        setContentView(scroll)

        // پاک کردن آلبوم‌های قدیمی که دیگر استفاده نمی‌شوند
        Thread {
            AlbumStore.deleteAllExcept(
                applicationContext,
                AppSettings.currentToken(applicationContext)
            )
        }.start()

        refreshPhotoCount()
    }

    override fun onResume() {
        super.onResume()
        refreshSetupHint()
        // وضعیت واقعی سرویس: ممکن است وقتی برنامه بسته بود روشن مانده باشد
        serverOn = GalleryService.running
        if (serverOn) computeAlbumUrl() else albumUrl = null
        updateServerUi()
        lastSelectionKey = ""    // قیمت‌های جدید دوباره نمایش داده شود
        handler.post(poller)
    }

    override fun onPause() {
        handler.removeCallbacks(poller)
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != pickPhotos || resultCode != RESULT_OK || data == null) return

        val uris = mutableListOf<Uri>()
        val clip = data.clipData
        if (clip != null) {
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        } else {
            data.data?.let { uris.add(it) }
        }

        val t = token()
        photoInfo.text = "در حال پردازش ${uris.size} عکس..."
        Thread {
            uris.forEachIndexed { i, uri ->
                try {
                    AlbumStore.importPhoto(applicationContext, uri, t, i)
                } catch (e: Exception) {
                    Log.e("PhotoShare", "import failed", e)
                }
            }
            runOnUiThread { refreshPhotoCount() }
        }.start()
    }
}