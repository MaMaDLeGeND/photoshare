package com.example.photoshare

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

object Watermark {

    // pos: از -20 (بالای عکس) تا +20 (پایین عکس)، 0 = وسط.
    // سه واترمارک (سه ردیف جابه‌جا) با هم به سمت انتخاب‌شده می‌روند.
    fun draw(bitmap: Bitmap, text: String, pos: Int) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        paint.alpha = 150
        paint.textAlign = Paint.Align.CENTER
        paint.setShadowLayer(5f, 0f, 0f, Color.BLACK)

        // اندازهٔ متن: داخل ۶۲٪ عرض عکس جا شود
        val maxSize = minOf(w, h) / 12f
        val maxWidth = w * 0.62f
        paint.textSize = maxSize
        val textWidth = paint.measureText(text)
        if (textWidth > maxWidth) paint.textSize = maxSize * maxWidth / textWidth
        val size = paint.textSize

        // فاصلهٔ ردیف‌ها و بازهٔ حرکت گروه (تا از لبه‌ها بیرون نزند)
        val gap = size * 1.3f
        val minC = gap + size * 1.1f        // مرکز گروه در حالت -20 (بالا)
        val maxC = h - gap - h * 0.05f      // مرکز گروه در حالت +20 (پایین)
        val t = (pos.coerceIn(-20, 20) + 20) / 40f
        val centerY = minC + (maxC - minC) * t

        val offset = w * 0.16f
        val ys = floatArrayOf(centerY - gap, centerY, centerY + gap)
        for (i in ys.indices) {
            val x = if (i % 2 == 0) w / 2f - offset else w / 2f + offset
            canvas.drawText(text, x, ys[i], paint)
        }
    }

    // یک عکس نمونه (آدمک ساده) برای پیش‌نمایش در تنظیمات
    fun sample(text: String, pos: Int): Bitmap {
        val w = 600
        val h = 800
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = Paint()
        bg.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.parseColor("#9AA5B8"), Color.parseColor("#4A5568"),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val body = Paint(Paint.ANTI_ALIAS_FLAG)
        body.color = Color.parseColor("#2D3748")
        c.drawCircle(w / 2f, h * 0.30f, h * 0.09f, body)                              // سر
        c.drawRoundRect(w * 0.22f, h * 0.43f, w * 0.78f, h * 1.05f, 90f, 90f, body)  // بدن

        draw(bmp, text, pos)
        return bmp
    }
}