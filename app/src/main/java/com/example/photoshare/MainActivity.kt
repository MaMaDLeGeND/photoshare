package com.example.photoshare

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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

    // این دو مقدار را با نام و رمز هات‌اسپات گوشی خودت عوض کن
    private val wifiName = "Saeido"
    private val wifiPassword = "pascal12"

    private val albumToken = "demo"
    private val pickPhotos = 1001

    private var server: GalleryServer? = null
    private var albumUrl: String? = null
    private var showingWifi = true

    private lateinit var photoInfo: TextView
    private lateinit var selInfo: TextView
    private lateinit var thumbRow: LinearLayout
    private lateinit var confirmButton: Button
    private lateinit var resetButton: Button
    private var lastSelectionKey = ""

    private val handler = Handler(Looper.getMainLooper())
    private val poller = object : Runnable {
        override fun run() {
            refreshSelection()
            handler.postDelayed(this, 2000)
        }
    }

    private fun refreshPhotoCount() {
        photoInfo.text = "تعداد عکس‌های آلبوم: ${AlbumStore.listIds(this, albumToken).size}"
    }

    private fun decodeThumb(file: File): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        return BitmapFactory.decodeFile(file.path, opts)
    }

    // نمایش انتخاب مشتری روی گوشی عکاس
    private fun refreshSelection() {
        val ids = AlbumStore.loadSelection(this, albumToken)
        val paid = AlbumStore.isPaid(this, albumToken)
        val key = ids.joinToString(",") + "|" + paid
        if (key == lastSelectionKey) return
        lastSelectionKey = key

        thumbRow.removeAllViews()
        if (ids.isEmpty()) {
            selInfo.text = "هنوز مشتری انتخابی ثبت نکرده است."
            confirmButton.visibility = View.GONE
            resetButton.visibility = View.GONE
            return
        }

        val priceText = String.format(Locale.US, "%,d", AlbumStore.priceFor(ids.size))
        selInfo.text = if (paid) {
            "✅ پرداخت تأیید شد و عکس‌ها برای مشتری باز شد.\n${ids.size} عکس · $priceText تومان"
        } else {
            "مشتری ${ids.size} عکس انتخاب کرده است.\nمبلغ: $priceText تومان\nبعد از دریافت پول، تأیید کن."
        }
        confirmButton.visibility = if (paid) View.GONE else View.VISIBLE
        resetButton.visibility = View.VISIBLE

        for (id in ids) {
            val file = AlbumStore.previewFile(this, albumToken, id) ?: continue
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

        val title = TextView(this).apply {
            text = "سرور گالری"
            textSize = 24f
            gravity = Gravity.CENTER
        }

        photoInfo = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
        }

        val pickButton = Button(this).apply { text = "افزودن عکس به آلبوم" }
        val startButton = Button(this).apply { text = "روشن کردن سرور" }

        val qr = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(700, 700)
        }

        val caption = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setTextIsSelectable(true)
        }

        val switchButton = Button(this).apply { visibility = View.GONE }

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

        fun showCurrent() {
            val url = albumUrl ?: return
            if (showingWifi) {
                qr.setImageBitmap(makeQr(wifiQrText(wifiName, wifiPassword)))
                caption.text = "مرحله ۱: مشتری این QR را اسکن کند تا به وای‌فای وصل شود"
                switchButton.text = "مرحله ۲: نمایش QR آلبوم"
            } else {
                qr.setImageBitmap(makeQr(url))
                caption.text = "مرحله ۲: اسکن برای دیدن آلبوم\n$url"
                switchButton.text = "برگشت به QR وای‌فای"
            }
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
            if (server == null) {
                server = GalleryServer(applicationContext).also { it.start() }
                val ip = getLocalIp()
                if (ip == null) {
                    caption.text = "آدرس پیدا نشد. اول هات‌اسپات را روشن کن."
                } else {
                    albumUrl = "http://$ip:8080/a/$albumToken"
                    showingWifi = true
                    showCurrent()
                    switchButton.visibility = View.VISIBLE
                }
                startButton.text = "خاموش کردن سرور"
            } else {
                server?.stop()
                server = null
                albumUrl = null
                qr.setImageDrawable(null)
                caption.text = ""
                switchButton.visibility = View.GONE
                startButton.text = "روشن کردن سرور"
            }
        }

        switchButton.setOnClickListener {
            showingWifi = !showingWifi
            showCurrent()
        }

        confirmButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("تأیید پرداخت")
                .setMessage("پول دریافت شده است؟ با تأیید، عکس‌های اصلی برای مشتری باز می‌شود.")
                .setPositiveButton("بله، ارسال کن") { _, _ ->
                    AlbumStore.setPaid(this, albumToken, true)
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
                    AlbumStore.resetSelection(this, albumToken)
                    refreshSelection()
                }
                .setNegativeButton("انصراف", null)
                .show()
        }

        layout.addView(title)
        layout.addView(photoInfo)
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

        refreshPhotoCount()
    }

    override fun onResume() {
        super.onResume()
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

        photoInfo.text = "در حال پردازش ${uris.size} عکس..."
        Thread {
            uris.forEachIndexed { i, uri ->
                try {
                    AlbumStore.importPhoto(applicationContext, uri, albumToken, i)
                } catch (e: Exception) {
                    Log.e("PhotoShare", "import failed", e)
                }
            }
            runOnUiThread { refreshPhotoCount() }
        }.start()
    }

    override fun onDestroy() {
        server?.stop()
        super.onDestroy()
    }
}