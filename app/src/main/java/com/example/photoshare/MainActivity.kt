package com.example.photoshare

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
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
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.util.Locale

class MainActivity : Activity() {

    // زبانی که رابط کاربری با آن ساخته شده؛ اگر در تنظیمات عوض شود، صفحه بازسازی می‌شود
    private var uiLang = L10n.PERSIAN

    override fun attachBaseContext(newBase: Context) {
        uiLang = AppSettings.language(newBase)
        super.attachBaseContext(L10n.wrap(newBase))
    }

    private val pickPhotos = 1001

    // سرور داخل GalleryService اجرا می‌شود؛ اینجا فقط وضعیتش را نشان می‌دهیم
    private var serverOn = false
    private var albumUrl: String? = null
    private var showingWifi = true

    private lateinit var warnCard: LinearLayout
    private lateinit var statusPill: TextView
    private lateinit var startButton: Ui.ActionButton
    private lateinit var qrGlowBox: LinearLayout
    private lateinit var qr: ImageView
    private lateinit var caption: TextView
    private lateinit var switchButton: Ui.ActionButton
    private lateinit var photoCountVal: TextView
    private lateinit var photoInfo: TextView
    private lateinit var selCountVal: TextView
    private lateinit var selCountSub: TextView
    private lateinit var selInfo: TextView
    private lateinit var thumbRow: LinearLayout
    private lateinit var confirmButton: Ui.ActionButton
    private lateinit var resetButton: Ui.ActionButton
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
        photoCountVal.text = n.toString()
        photoInfo.text = getString(R.string.photo_in_album)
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
            qrGlowBox.visibility = View.GONE
        } else {
            qr.setImageBitmap(bmp)
            qrGlowBox.visibility = View.VISIBLE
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
            Ui.setPill(this, statusPill, getString(R.string.status_on), Ui.cGreenSoft, Ui.cGreen, Color.parseColor("#245E3C"))
            startButton.update(getString(R.string.server_off), Ui.Kind.DANGER, R.drawable.ic_power)
            showCurrent()
        } else {
            Ui.setPill(this, statusPill, getString(R.string.status_off), Ui.cCardAlt, Ui.cSub, Ui.cStroke)
            startButton.update(getString(R.string.server_on), Ui.Kind.PRIMARY, R.drawable.ic_power)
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
            setCaption(if (serverOn) getString(R.string.url_not_found) else "")
            return
        }
        val ssid = AppSettings.wifiName(this)
        val hasWifi = ssid.isNotEmpty()
        if (!hasWifi) showingWifi = false
        switchButton.visibility = if (hasWifi) View.VISIBLE else View.GONE

        if (showingWifi) {
            setQr(makeQr(wifiQrText(ssid, AppSettings.wifiPassword(this))))
            setCaption(getString(R.string.step1_wifi_qr))
            switchButton.update(getString(R.string.step2_show_album_qr), Ui.Kind.OUTLINE, R.drawable.ic_qr)
        } else {
            setQr(makeQr(url))
            setCaption(
                if (hasWifi) {
                    getString(R.string.step2_scan_album, url)
                } else {
                    getString(R.string.scan_album_no_wifi, url)
                }
            )
            switchButton.update(getString(R.string.back_to_wifi_qr), Ui.Kind.OUTLINE, R.drawable.ic_wifi)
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
        selCountVal.text = ids.size.toString()
        if (ids.isEmpty()) {
            selCountSub.text = getString(R.string.customer_selection)
            selCountVal.setTextColor(Ui.cText)
            selInfo.text = getString(R.string.no_selection_yet)
            confirmButton.visibility = View.GONE
            resetButton.visibility = View.GONE
            return
        }

        val n = ids.size
        selCountVal.setTextColor(if (paid) Ui.cGreen else Ui.cAccentLight)
        selCountSub.text = if (paid) getString(R.string.confirmed_sent) else getString(R.string.awaiting_confirm)

        val pr = AppSettings.pricing(this)
        val freeN = AppSettings.freeCount(this, n)
        val total = String.format(Locale.US, "%,d", AppSettings.priceFor(this, n))
        val priceLine = if (pr.perPhoto <= 0L) {
            getString(R.string.price_not_set)
        } else {
            getString(R.string.price_line, total) +
                if (freeN > 0) getString(R.string.price_line_free_suffix, freeN) else ""
        }
        val hiddenNote =
            if (AppSettings.hidePrices(this)) getString(R.string.prices_hidden_note) else ""
        selInfo.text = if (paid) {
            getString(R.string.paid_summary, n, priceLine)
        } else {
            getString(R.string.selection_summary, n, priceLine, hiddenNote)
        }
        confirmButton.visibility = if (paid) View.GONE else View.VISIBLE
        resetButton.visibility = View.VISIBLE

        for (id in ids) {
            val file = AlbumStore.previewFile(this, t, id) ?: continue
            val bmp = decodeThumb(file) ?: continue
            val iv = ImageView(this)
            iv.setImageBitmap(bmp)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.background = Ui.shape(this, Ui.cCardAlt, 12, Ui.cStroke)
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
        root.layoutDirection =
            if (L10n.isEnglish(this)) View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
        Ui.applyInsets(root, Ui.dp(this, 16))

        // ----- هدر ساده و خلوت -----
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val hlp = LinearLayout.LayoutParams(match, wrap)
        hlp.bottomMargin = Ui.dp(this, 16)
        header.layoutParams = hlp

        header.addView(
            Ui.label(this, "PhotoShare", 22f, Ui.cText, true),
            LinearLayout.LayoutParams(0, wrap, 1f)
        )

        val gear = Ui.iconCircleButton(this, R.drawable.ic_settings)
        header.addView(gear)
        root.addView(header)

        // ----- کارت راهنمای شروع (فقط اگر تنظیمات پر نشده) -----
        warnCard = Ui.cardBox(this, Ui.cWarnBg, Ui.cWarnStroke)
        warnCard.elevation = 0f
        warnCard.addView(
            Ui.cardHeader(
                this,
                getString(R.string.setup_incomplete_title),
                R.drawable.ic_warning,
                getString(R.string.setup_incomplete_desc),
                Color.parseColor("#423015"),
                Ui.cWarnText
            )
        )
        val warnButton = Ui.button(this, getString(R.string.go_to_settings), Ui.Kind.OUTLINE, R.drawable.ic_settings)
        warnCard.addView(warnButton)
        root.addView(warnCard)

        // ----- کارت سرور و QR -----
        val serverCard = Ui.cardBox(this)
        val serverRow = LinearLayout(this)
        serverRow.orientation = LinearLayout.HORIZONTAL
        serverRow.gravity = Gravity.CENTER_VERTICAL

        val wifiBadge = Ui.iconBadge(this, R.drawable.ic_wifi)
        val wlp = wifiBadge.layoutParams as LinearLayout.LayoutParams
        wlp.marginEnd = Ui.dp(this, 12)
        wifiBadge.layoutParams = wlp
        serverRow.addView(wifiBadge)

        serverRow.addView(
            Ui.label(this, getString(R.string.gallery_server), 17f, Ui.cText, true),
            LinearLayout.LayoutParams(0, wrap, 1f)
        )
        statusPill = TextView(this)
        serverRow.addView(statusPill)
        serverCard.addView(serverRow)

        qrGlowBox = LinearLayout(this)
        qrGlowBox.orientation = LinearLayout.VERTICAL
        qrGlowBox.gravity = Gravity.CENTER
        qrGlowBox.setBackgroundResource(R.drawable.bg_qr_glow)
        val gPad = Ui.dp(this, 20)
        qrGlowBox.setPadding(gPad, gPad, gPad, gPad)
        val glp = LinearLayout.LayoutParams(match, wrap)
        glp.topMargin = Ui.dp(this, 14)
        qrGlowBox.layoutParams = glp
        qrGlowBox.visibility = View.GONE

        val qrWhiteFrame = LinearLayout(this)
        qrWhiteFrame.background = Ui.shape(this, Color.WHITE, 18)
        val qPad = Ui.dp(this, 10)
        qrWhiteFrame.setPadding(qPad, qPad, qPad, qPad)
        qrWhiteFrame.elevation = Ui.dp(this, 6).toFloat()

        qr = ImageView(this)
        qr.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 220), Ui.dp(this, 220))
        qrWhiteFrame.addView(qr)
        qrGlowBox.addView(qrWhiteFrame)
        serverCard.addView(qrGlowBox)

        caption = Ui.label(this, "", 13.5f, Ui.cSub)
        caption.gravity = Gravity.CENTER
        caption.setTextIsSelectable(true)
        caption.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2))
        caption.visibility = View.GONE
        serverCard.addView(caption)

        startButton = Ui.button(this, getString(R.string.server_on), Ui.Kind.PRIMARY, R.drawable.ic_power)
        serverCard.addView(startButton)

        switchButton = Ui.button(this, "", Ui.Kind.OUTLINE, R.drawable.ic_qr)
        switchButton.visibility = View.GONE
        serverCard.addView(switchButton)
        root.addView(serverCard)

        // ----- دو کارت آمار کنار هم (شبیه طرح) -----
        val statsRow = LinearLayout(this)
        statsRow.orientation = LinearLayout.HORIZONTAL
        val srlp = LinearLayout.LayoutParams(match, wrap)
        srlp.bottomMargin = Ui.dp(this, 14)
        statsRow.layoutParams = srlp

        fun statTile(iconRes: Int): Triple<LinearLayout, TextView, TextView> {
            val box = LinearLayout(this)
            box.orientation = LinearLayout.HORIZONTAL
            box.gravity = Gravity.CENTER_VERTICAL
            box.background = Ui.shape(this, Ui.cCard, 18, Ui.cStroke)
            box.elevation = Ui.dp(this, 3).toFloat()
            val p = Ui.dp(this, 14)
            box.setPadding(p, p, p, p)

            val icon = Ui.iconBadge(this, iconRes, Ui.cPrimarySoft, Ui.cAccentLight, 40, 12, 9)
            (icon.layoutParams as LinearLayout.LayoutParams).marginEnd = Ui.dp(this, 10)
            box.addView(icon)

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            val valTxt = Ui.label(this, "0", 20f, Ui.cText, true)
            val subTxt = Ui.label(this, "", 12f, Ui.cSub)
            col.addView(valTxt)
            col.addView(subTxt)
            box.addView(col, LinearLayout.LayoutParams(0, wrap, 1f))
            return Triple(box, valTxt, subTxt)
        }

        val (photoTile, pVal, pSub) = statTile(R.drawable.ic_photos)
        photoCountVal = pVal
        photoInfo = pSub
        val pLp = LinearLayout.LayoutParams(0, wrap, 1f)
        pLp.marginEnd = Ui.dp(this, 6)
        statsRow.addView(photoTile, pLp)

        val (selTile, sVal, sSub) = statTile(R.drawable.ic_client)
        selCountVal = sVal
        selCountSub = sSub
        val sLp = LinearLayout.LayoutParams(0, wrap, 1f)
        sLp.marginStart = Ui.dp(this, 6)
        statsRow.addView(selTile, sLp)

        root.addView(statsRow)

        // ----- کارت آلبوم -----
        val albumCard = Ui.cardBox(this)
        albumCard.addView(
            Ui.cardHeader(
                this,
                getString(R.string.current_customer_album),
                R.drawable.ic_photos,
                getString(R.string.current_album_desc)
            )
        )
        val pickButton = Ui.button(this, getString(R.string.add_photos_from_gallery), Ui.Kind.PRIMARY, R.drawable.ic_add_photo)
        albumCard.addView(pickButton)
        val newCustomerButton = Ui.button(
            this,
            getString(R.string.new_customer),
            Ui.Kind.DANGER,
            R.drawable.ic_trash
        )
        albumCard.addView(newCustomerButton)
        root.addView(albumCard)

        // ----- کارت انتخاب مشتری -----
        val selCard = Ui.cardBox(this)
        selCard.addView(Ui.cardHeader(this, getString(R.string.customer_selection), R.drawable.ic_client))
        selInfo = Ui.label(this, "", 14.5f, Ui.cSub)
        selInfo.setPadding(0, Ui.dp(this, 2), 0, 0)
        selCard.addView(selInfo)

        thumbRow = LinearLayout(this)
        thumbRow.orientation = LinearLayout.HORIZONTAL
        val thumbScroll = HorizontalScrollView(this)
        thumbScroll.isHorizontalScrollBarEnabled = false
        thumbScroll.addView(thumbRow)
        val tlp = LinearLayout.LayoutParams(match, wrap)
        tlp.topMargin = Ui.dp(this, 10)
        thumbScroll.layoutParams = tlp
        selCard.addView(thumbScroll)

        confirmButton = Ui.button(this, getString(R.string.confirm_payment_send), Ui.Kind.GREEN, R.drawable.ic_check)
        confirmButton.visibility = View.GONE
        selCard.addView(confirmButton)

        resetButton = Ui.button(this, getString(R.string.clear_selection_payment), Ui.Kind.OUTLINE, R.drawable.ic_refresh)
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
                .setTitle(getString(R.string.new_customer))
                .setMessage(getString(R.string.new_customer_msg))
                .setPositiveButton(getString(R.string.yes_new_customer)) { _, _ ->
                    val old = token()
                    AppSettings.startNewToken(this)
                    GalleryService.clearPaymentNotification(this)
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
                .setNegativeButton(getString(R.string.cancel), null)
                .show()
        }

        confirmButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.confirm_payment_title))
                .setMessage(getString(R.string.confirm_payment_msg))
                .setPositiveButton(getString(R.string.yes_send)) { _, _ ->
                    AlbumStore.setPaid(this, token(), true)
                    GalleryService.clearPaymentNotification(this)
                    refreshSelection()
                }
                .setNegativeButton(getString(R.string.cancel), null)
                .show()
        }

        resetButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.clear_title))
                .setMessage(getString(R.string.clear_msg))
                .setPositiveButton(getString(R.string.yes_clear)) { _, _ ->
                    AlbumStore.resetSelection(this, token())
                    GalleryService.clearPaymentNotification(this)
                    refreshSelection()
                }
                .setNegativeButton(getString(R.string.cancel), null)
                .show()
        }

        val scroll = ScrollView(this)
        scroll.setBackgroundResource(R.drawable.bg_app_backdrop)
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
        // زبان ممکن است در تنظیمات عوض شده باشد
        if (uiLang != AppSettings.language(this)) {
            recreate()
            return
        }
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
        photoInfo.text = getString(R.string.processing_photos, uris.size)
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
