package com.example.photoshare

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONArray
import java.io.File

object AlbumStore {

    private const val WATERMARK = "PHOTO PREVIEW"
    private const val PREVIEW_MAX_SIDE = 1280

    // قیمت‌ها: تعداد عکس -> مبلغ کل (تومان). بعداً صفحهٔ تنظیمات می‌گذاریم.
    val priceTiers: Map<Int, Long> = linkedMapOf(1 to 150000L, 3 to 300000L, 6 to 450000L)

    fun priceFor(count: Int): Long {
        if (count <= 0) return 0L
        var p = priceTiers.values.first()
        for ((c, price) in priceTiers) {
            if (count >= c) p = price
        }
        return p
    }

    // فقط حرف، عدد، خط تیره و زیرخط (برای امنیت مسیر فایل‌ها)
    private fun safe(s: String): String =
        s.filter { it.isLetterOrDigit() || it == '_' || it == '-' }

    private fun albumDir(context: Context, token: String): File {
        val t = safe(token).ifEmpty { "demo" }
        return File(context.filesDir, "albums/$t").also { it.mkdirs() }
    }

    private fun dir(context: Context, token: String, sub: String): File =
        File(albumDir(context, token), sub).also { it.mkdirs() }

    // ---------- ورود عکس ----------

    fun importPhoto(context: Context, uri: Uri, token: String, index: Int) {
        val num = "%03d".format(index)
        val id = "${System.currentTimeMillis()}_$num"

        val original = File(dir(context, token, "originals"), "$id.jpg")
        val input = context.contentResolver.openInputStream(uri) ?: return
        input.use { src -> original.outputStream().use { out -> src.copyTo(out) } }

        makePreview(original, File(dir(context, token, "previews"), "$id.jpg"))
    }

    private fun makePreview(original: File, target: File) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(original.path, opts) ?: return

        val orientation = try {
            ExifInterface(original.path)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val rotation = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }

        val matrix = Matrix().apply { postRotate(rotation) }
        val scale = PREVIEW_MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height)
        if (scale < 1f) matrix.postScale(scale, scale)

        val base = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        val result = base.copy(Bitmap.Config.ARGB_8888, true)

        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 120
            textSize = result.width / 9f
            textAlign = Paint.Align.CENTER
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        val w = result.width / 2f
        val h = result.height.toFloat()
        canvas.save()
        canvas.rotate(-30f, w, h / 2f)
        canvas.drawText(WATERMARK, w, h * 0.25f, paint)
        canvas.drawText(WATERMARK, w, h * 0.50f, paint)
        canvas.drawText(WATERMARK, w, h * 0.75f, paint)
        canvas.restore()

        target.outputStream().use { result.compress(Bitmap.CompressFormat.JPEG, 80, it) }
    }

    // ---------- خواندن عکس‌ها ----------

    fun listIds(context: Context, token: String): List<String> =
        dir(context, token, "previews").listFiles()
            ?.map { it.nameWithoutExtension }
            ?.sorted()
            ?: emptyList()

    fun previewFile(context: Context, token: String, id: String): File? {
        val f = File(dir(context, token, "previews"), "${safe(id)}.jpg")
        return if (f.exists()) f else null
    }

    fun originalFile(context: Context, token: String, id: String): File? {
        val f = File(dir(context, token, "originals"), "${safe(id)}.jpg")
        return if (f.exists()) f else null
    }

    // ---------- انتخاب مشتری و وضعیت پرداخت ----------

    fun saveSelection(context: Context, token: String, ids: List<String>) {
        val wanted = ids.toSet()
        // فقط عکس‌های واقعی آلبوم، به ترتیب آلبوم
        val clean = listIds(context, token).filter { it in wanted }
        File(albumDir(context, token), "selection.json").writeText(JSONArray(clean).toString())
    }

    fun loadSelection(context: Context, token: String): List<String> {
        val f = File(albumDir(context, token), "selection.json")
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            List(arr.length()) { arr.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun isPaid(context: Context, token: String): Boolean =
        File(albumDir(context, token), "paid.flag").exists()

    fun setPaid(context: Context, token: String, paid: Boolean) {
        val f = File(albumDir(context, token), "paid.flag")
        if (paid) f.writeText("1") else f.delete()
    }

    // پاک کردن انتخاب و پرداخت (برای تست یا مشتری بعدی)
    fun resetSelection(context: Context, token: String) {
        File(albumDir(context, token), "selection.json").delete()
        File(albumDir(context, token), "paid.flag").delete()
    }

    // پاک کردن کامل یک آلبوم (اصلی‌ها، پیش‌نمایش‌ها، انتخاب و پرداخت)
    fun deleteAlbum(context: Context, token: String) {
        val t = safe(token)
        if (t.isEmpty()) return
        File(context.filesDir, "albums/$t").deleteRecursively()
    }

    // پاک کردن همهٔ آلبوم‌های قدیمی به‌جز آلبوم فعلی
    fun deleteAllExcept(context: Context, keepToken: String) {
        val keep = safe(keepToken)
        File(context.filesDir, "albums").listFiles()?.forEach {
            if (it.name != keep) it.deleteRecursively()
        }
    }
}