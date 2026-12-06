package com.example.photoshare

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    // این دو مقدار را با نام و رمز هات‌اسپات گوشی خودت عوض کن
    // (نام انگلیسی و رمز حداقل ۸ حرف باشد)
    private val wifiName = "RedmiA5"
    private val wifiPassword = "123456789"

    private var server: GalleryServer? = null
    private var albumUrl: String? = null
    private var showingWifi = true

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

        startButton.setOnClickListener {
            if (server == null) {
                server = GalleryServer(applicationContext).also { it.start() }
                val ip = getLocalIp()
                if (ip == null) {
                    caption.text = "آدرس پیدا نشد. اول هات‌اسپات را روشن کن."
                } else {
                    albumUrl = "http://$ip:8080/a/demo"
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
        layout.addView(startButton)
        layout.addView(qr)
        layout.addView(caption)
        layout.addView(switchButton)
        setContentView(layout)
    }

    override fun onDestroy() {
        server?.stop()
        super.onDestroy()
    }
}