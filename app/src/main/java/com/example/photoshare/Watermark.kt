package com.example.photoshare

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

// تنظیمات ظاهر واترمارک
// pos: -20 (بالای عکس) تا +20 (پایین عکس)، 0 = وسط
// count: تعداد واترمارک (1 تا 6)
// spacing: فاصلهٔ بین واترمارک‌ها (0 تا 20)
// opacity: شفافیت به درصد (10 تا 100)
data class WatermarkStyle(
    val text: String,
    val pos: Int,
    val count: Int,
    val spacing: Int,
    val opacity: Int
)

object Watermark {

    fun draw(bitmap: Bitmap, style: WatermarkStyle) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()

        val alpha = (255 * style.opacity.coerceIn(10, 100) / 100f).toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        paint.alpha = alpha
        paint.textAlign = Paint.Align.CENTER
        paint.setShadowLayer(5f, 0f, 0f, Color.argb((alpha * 0.9f).toInt(), 0, 0, 0))

        // اندازهٔ متن: داخل ۶۲٪ عرض عکس جا شود
        val maxSize = minOf(w, h) / 12f
        val maxWidth = w * 0.62f
        paint.textSize = maxSize
        val textWidth = paint.measureText(style.text)
        if (textWidth > maxWidth) paint.textSize = maxSize * maxWidth / textWidth
        val size = paint.textSize

        val rows = style.count.coerceIn(1, 6)

        // محدودهٔ مجاز برای خط پایهٔ متن‌ها (تا از لبهٔ عکس بیرون نزنند)
        val topLimit = size * 1.1f
        val bottomLimit = h * 0.96f
        val avail = bottomLimit - topLimit

        // فاصلهٔ ردیف‌ها؛ اگر گروه بزرگ‌تر از عکس شود، خودکار کوچک می‌شود
        var gap = size * (1.0f + 0.12f * style.spacing.coerceIn(0, 20))
        if (rows > 1 && gap * (rows - 1) > avail) gap = avail / (rows - 1)
        val half = if (rows > 1) gap * (rows - 1) / 2f else 0f

        // مرکز گروه بین بالاترین و پایین‌ترین حالت ممکن حرکت می‌کند
        val lo = topLimit + half
        val hi = bottomLimit - half
        val t = (style.pos.coerceIn(-20, 20) + 20) / 40f
        val centerY = lo + (hi - lo) * t

        val offset = if (rows > 1) w * 0.16f else 0f
        for (i in 0 until rows) {
            val y = centerY - half + gap * i
            val x = if (i % 2 == 0) w / 2f - offset else w / 2f + offset
            canvas.drawText(style.text, x, y, paint)
        }
    }

    // یک عکس نمونه (آدمک ساده) برای پیش‌نمایش در تنظیمات
    fun sample(style: WatermarkStyle): Bitmap {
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

        draw(bmp, style)
        return bmp
    }
}