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
import java.io.File

object AlbumStore {

    private const val WATERMARK = "PHOTO PREVIEW"
    private const val PREVIEW_MAX_SIDE = 1280

    // فقط حرف، عدد، خط تیره و زیرخط (برای امنیت مسیر فایل‌ها)
    private fun safe(s: String): String =
        s.filter { it.isLetterOrDigit() || it == '_' || it == '-' }

    private fun dir(context: Context, token: String, sub: String): File {
        val t = safe(token).ifEmpty { "demo" }
        return File(context.filesDir, "albums/$t/$sub").also { it.mkdirs() }
    }

    // کپی عکس انتخاب‌شده توی حافظهٔ برنامه + ساخت پیش‌نمایش واترمارک‌دار
    fun importPhoto(context: Context, uri: Uri, token: String, index: Int) {
        val num = "%03d".format(index)
        val id = "${System.currentTimeMillis()}_$num"

        val original = File(dir(context, token, "originals"), "$id.jpg")
        val input = context.contentResolver.openInputStream(uri) ?: return
        input.use { src -> original.outputStream().use { out -> src.copyTo(out) } }

        makePreview(original, File(dir(context, token, "previews"), "$id.jpg"))
    }

    private fun makePreview(original: File, target: File) {
        // اول فقط اندازهٔ عکس را می‌خوانیم تا حافظه پر نشود
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(original.path, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 2000 || bounds.outHeight / sample > 2000) sample *= 2

        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(original.path, opts) ?: return

        // چرخش درست عکس (دوربین گوشی/دوربین‌ها جهت را داخل فایل می‌نویسند)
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

        // واترمارک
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

    // شناسهٔ عکس‌های یک آلبوم (به ترتیب ورود)
    fun listIds(context: Context, token: String): List<String> =
        dir(context, token, "previews").listFiles()
            ?.map { it.nameWithoutExtension }
            ?.sorted()
            ?: emptyList()

    fun previewFile(context: Context, token: String, id: String): File? {
        val f = File(dir(context, token, "previews"), "${safe(id)}.jpg")
        return if (f.exists()) f else null
    }
}