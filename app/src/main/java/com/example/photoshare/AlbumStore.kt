package com.example.photoshare

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import org.json.JSONArray
import java.io.File

object AlbumStore {

    private const val PREVIEW_MAX_SIDE = 1280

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

        makePreview(
            original,
            File(dir(context, token, "previews"), "$id.jpg"),
            AppSettings.watermarkText(context),
            AppSettings.watermarkPos(context)
        )
    }

    // ساخت دوبارهٔ همهٔ پیش‌نمایش‌های یک آلبوم (وقتی متن یا محل واترمارک عوض شده)
    fun regeneratePreviews(context: Context, token: String) {
        val text = AppSettings.watermarkText(context)
        val pos = AppSettings.watermarkPos(context)
        val originals = dir(context, token, "originals").listFiles() ?: return
        val previews = dir(context, token, "previews")
        for (f in originals) {
            try {
                makePreview(f, File(previews, f.name), text, pos)
            } catch (e: Exception) {
                // یک عکس خراب نباید بقیه را متوقف کند
            }
        }
    }

    private fun makePreview(original: File, target: File, text: String, pos: Int) {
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

        Watermark.draw(result, text, pos)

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