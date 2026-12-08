package com.example.photoshare

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

fun makeQr(text: String, size: Int = 700): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
    }
    return bmp
}

fun wifiQrText(ssid: String, password: String): String {
    fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;")
        .replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
    return if (password.isEmpty()) {
        "WIFI:T:nopass;S:${esc(ssid)};;"
    } else {
        "WIFI:T:WPA;S:${esc(ssid)};P:${esc(password)};;"
    }
}