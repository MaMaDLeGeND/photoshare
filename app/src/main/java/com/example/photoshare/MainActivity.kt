package com.example.photoshare

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    // این دو مقدار را با نام و رمز هات‌اسپات گوشی خودت عوض کن
    private val wifiName = "RedmiA5"
    private val wifiPassword = "123456789"

    private val albumToken = "demo"
    private val pickPhotos = 1001

    private var server: GalleryServer? = null
    private var albumUrl: String? = null
    private var showingWifi = true
    private lateinit var photoInfo: TextView

    private fun refreshPhotoCount() {
        photoInfo.text = "تعداد عکس‌های آلبوم: ${AlbumStore.listIds(this, albumToken).size}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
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

        layout.addView(title)
        layout.addView(photoInfo)
        layout.addView(pickButton)
        layout.addView(startButton)
        layout.addView(qr)
        layout.addView(caption)
        layout.addView(switchButton)
        setContentView(layout)

        refreshPhotoCount()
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