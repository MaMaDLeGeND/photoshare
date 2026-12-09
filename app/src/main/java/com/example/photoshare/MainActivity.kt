package com.example.photoshare

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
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

    // سرور داخل GalleryService اجرا می‌شود؛ اینجا فقط وضعیتش را نشان می‌دهیم
    private var serverOn = false
    private var albumUrl: String? = null
    private var showingWifi = true

    private lateinit var warnCard: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var startButton: Button
    private lateinit var qr: ImageView
    private lateinit var caption: TextView
    private lateinit var switchButton: Button
    private lateinit var photoInfo: TextView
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
        val n = AlbumStore.listIds(this, token()).size
        photoInfo.text = "تعداد عکس‌ها: $n"
    }

    private fun refreshSetupHint() {
        val missing = AppSettings.wifiName(this).isEmpty()
        warnCard.visibility = if (missing) View.VISIBLE else View.GONE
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

    private fun setQr(bmp: Bitmap?) {
        if (bmp == null) {
            qr.setImageDrawable(null)
            qr.visibility = View.GONE
        } else {
            qr.setImageBitmap(bmp)
            qr.visibility = View.VISIBLE
        }
    }

    private fun setCaption(content: String) {
        caption.text = content
        caption.visibility = if (content.isEmpty()) View.GONE else View.VISIBLE
    }

    // وضعیت واقعی سرویس را با صفحه هماهنگ می‌کند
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
        if (serverOn) {
            Ui.setPill(this, statusPill, "● روشن", Color.parseColor("#DDF3E4"), Ui.cGreen)
            startButton.text = "خاموش کردن سرور"
            Ui.style(this, startButton, Ui.Kind.DANGER)
            showCurrent()
        } else {
            Ui.setPill(this, statusPill, "○ خاموش", Color.parseColor("#E8EAF0"), Ui.cSub)
            startButton.text = "روشن کردن سرور"
            Ui.style(this, startButton, Ui.Kind.GREEN)
            albumUrl = null
            setQr(null)
            setCaption("")
            switchButton.visibility = View.GONE
        }
    }

    // نمایش QR وای‌فای یا QR آلبوم
    private fun showCurrent() {
        val url = albumUrl
        if (url == null) {
            setQr(null)
            switchButton.visibility = View.GONE
            setCaption(if (serverOn) "آدرس پیدا نشد. اول هات‌اسپات را روشن کن." else "")
            return
        }
        val ssid = AppSettings.wifiName(this)
        val hasWifi = ssid.isNotEmpty()
        if (!hasWifi) showingWifi = false
        switchButton.visibility = if (hasWifi) View.VISIBLE else View.GONE

        if (showingWifi) {
            setQr(makeQr(wifiQrText(ssid, AppSettings.wifiPassword(this))))
            setCaption("مرحله ۱: مشتری این QR را اسکن کند تا به وای‌فای وصل شود")
            switchButton.text = "مرحله ۲: نمایش QR آلبوم"
        } else {
            setQr(makeQr(url))
            setCaption(
                if (hasWifi) {
                    "مرحله ۲: اسکن برای دیدن آلبوم\n$url"
                } else {
                    "اسکن برای دیدن آلبوم\n$url\n(برای اتصال خودکار به وای‌فای، از ⚙ تنظیمات نام و رمز هات‌اسپات را وارد کن.)"
                }
            )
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

        val n = ids.size
        val pr = AppSettings.pricing(this)
        val freeN = AppSettings.freeCount(this, n)
        val total = String.format(Locale.US, "%,d", AppSettings.priceFor(this, n))
        val priceLine = if (pr.perPhoto <= 0L) {
            "مبلغ: تعیین نشده (قیمت را در ⚙ تنظیمات وارد کن)"
        } else {
            "مبلغ: $total تومان" + if (freeN > 0) " (شامل $freeN عکس رایگان 🎁)" else ""
        }
        val hiddenNote =
            if (AppSettings.hidePrices(this)) "\n(قیمت به مشتری نمایش داده نمی‌شود)" else ""
        selInfo.text = if (paid) {
            "✅ پرداخت تأیید شد و عکس‌ها برای مشتری باز شد.\n$n عکس\n$priceLine"
        } else {
            "مشتری $n عکس انتخاب کرده است.\n$priceLine$hiddenNote\nبعد از دریافت پول، تأیید کن."
        }
        confirmButton.visibility = if (paid) View.GONE else View.VISIBLE
        resetButton.visibility = View.VISIBLE

        for (id in ids) {
            val file = AlbumStore.previewFile(this, t, id) ?: continue
            val bmp = decodeThumb(file) ?: continue
            val iv = ImageView(this)
            iv.setImageBitmap(bmp)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.background = Ui.shape(this, Ui.cBg, 10)
            iv.clipToOutline = true
            val lp = LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 112))
            lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0)
            iv.layoutParams = lp
            thumbRow.addView(iv)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.setupWindow(this)

        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Ui.applyInsets(root, Ui.dp(this, 16))

        // ----- هدر -----
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val hlp = LinearLayout.LayoutParams(match, wrap)
        hlp.bottomMargin = Ui.dp(this, 12)
        header.layoutParams = hlp

        val titleBox = LinearLayout(this)
        titleBox.orientation = LinearLayout.VERTICAL
        titleBox.addView(Ui.label(this, "PhotoShare", 26f, Ui.cText, true))
        titleBox.addView(Ui.label(this, "نمایش و فروش عکس به مشتری", 13f, Ui.cSub))
        header.addView(titleBox, LinearLayout.LayoutParams(0, wrap, 1f))

        val gear = Ui.iconButton(this, "⚙")
        header.addView(gear)
        root.addView(header)

        // ----- کارت راهنمای شروع (فقط اگر تنظیمات پر نشده) -----
        warnCard = Ui.cardBox(this, Ui.cWarnBg)
        warnCard.elevation = 0f
        warnCard.addView(
            Ui.label(
                this,
                "قبل از شروع، نام و رمز هات‌اسپات و شمارهٔ کارت را در تنظیمات وارد کن.",
                14f,
                Ui.cWarnText
            )
        )
        val warnButton = Ui.button(this, "رفتن به تنظیمات", Ui.Kind.OUTLINE)
        warnCard.addView(warnButton)
        root.addView(warnCard)

        // ----- کارت سرور -----
        val serverCard = Ui.cardBox(this)
        val serverRow = LinearLayout(this)
        serverRow.orientation = LinearLayout.HORIZONTAL
        serverRow.gravity = Gravity.CENTER_VERTICAL
        serverRow.addView(
            Ui.label(this, "سرور گالری", 18f, Ui.cText, true),
            LinearLayout.LayoutParams(0, wrap, 1f)
        )
        statusPill = TextView(this)
        serverRow.addView(statusPill)
        serverCard.addView(serverRow)

        startButton = Ui.button(this, "روشن کردن سرور", Ui.Kind.GREEN)
        serverCard.addView(startButton)

        qr = ImageView(this)
        val qlp = LinearLayout.LayoutParams(Ui.dp(this, 260), Ui.dp(this, 260))
        qlp.gravity = Gravity.CENTER_HORIZONTAL
        qlp.topMargin = Ui.dp(this, 16)
        qr.layoutParams = qlp
        qr.visibility = View.GONE
        serverCard.addView(qr)

        caption = Ui.label(this, "", 14f, Ui.cSub)
        caption.gravity = Gravity.CENTER
        caption.setTextIsSelectable(true)
        caption.setPadding(0, Ui.dp(this, 8), 0, 0)
        caption.visibility = View.GONE
        serverCard.addView(caption)

        switchButton = Ui.button(this, "", Ui.Kind.OUTLINE)
        switchButton.visibility = View.GONE
        serverCard.addView(switchButton)
        root.addView(serverCard)

        // ----- کارت آلبوم -----
        val albumCard = Ui.cardBox(this)
        albumCard.addView(Ui.label(this, "آلبوم مشتری فعلی", 18f, Ui.cText, true))
        photoInfo = Ui.label(this, "", 14f, Ui.cSub)
        albumCard.addView(photoInfo)
        val pickButton = Ui.button(this, "➕ افزودن عکس از گالری", Ui.Kind.PRIMARY)
        albumCard.addView(pickButton)
        val newCustomerButton = Ui.button(this, "🆕 مشتری جدید (پاک کردن آلبوم قبلی)", Ui.Kind.DANGER)
        albumCard.addView(newCustomerButton)
        root.addView(albumCard)

        // ----- کارت انتخاب مشتری -----
        val selCard = Ui.cardBox(this)
        selCard.addView(Ui.label(this, "انتخاب مشتری", 18f, Ui.cText, true))
        selInfo = Ui.label(this, "", 15f, Ui.cText)
        selInfo.setPadding(0, Ui.dp(this, 4), 0, 0)
        selCard.addView(selInfo)

        thumbRow = LinearLayout(this)
        thumbRow.orientation = LinearLayout.HORIZONTAL
        val thumbScroll = HorizontalScrollView(this)
        thumbScroll.isHorizontalScrollBarEnabled = false
        thumbScroll.addView(thumbRow)
        val tlp = LinearLayout.LayoutParams(match, wrap)
        tlp.topMargin = Ui.dp(this, 8)
        thumbScroll.layoutParams = tlp
        selCard.addView(thumbScroll)

        confirmButton = Ui.button(this, "✅ پرداخت تأیید شد، ارسال کن", Ui.Kind.GREEN)
        confirmButton.visibility = View.GONE
        selCard.addView(confirmButton)

        resetButton = Ui.button(this, "پاک کردن انتخاب و پرداخت", Ui.Kind.OUTLINE)
        resetButton.visibility = View.GONE
        selCard.addView(resetButton)
        root.addView(selCard)

        // ----- رویدادها -----
        gear.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        warnButton.setOnClickListener {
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

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.cBg)
        scroll.addView(root)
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