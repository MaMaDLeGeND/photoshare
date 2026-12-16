package com.example.photoshare

import android.content.Context
import java.security.SecureRandom

// قیمت‌گذاری: قیمت هر عکس + تخفیف اختیاری
// (به ازای هر [every] عکس انتخاب‌شده، [free] عکس رایگان)
data class Pricing(val perPhoto: Long, val bonusOn: Boolean, val every: Int, val free: Int)

object AppSettings {

    private fun prefs(context: Context) =
        context.getSharedPreferences("photoshare", Context.MODE_PRIVATE)

    // ---------- زبان برنامه ----------

    // "fa" (پیش‌فرض) یا "en"
    fun language(context: Context): String =
        if (prefs(context).getString("language", L10n.PERSIAN) == L10n.ENGLISH) {
            L10n.ENGLISH
        } else {
            L10n.PERSIAN
        }

    fun saveLanguage(context: Context, lang: String) {
        val value = if (lang == L10n.ENGLISH) L10n.ENGLISH else L10n.PERSIAN
        prefs(context).edit().putString("language", value).apply()
    }

    // ---------- توکن مشتری ----------

    private fun randomToken(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    fun currentToken(context: Context): String {
        val p = prefs(context)
        val existing = p.getString("currentToken", null)
        if (!existing.isNullOrEmpty()) return existing
        val t = randomToken()
        p.edit().putString("currentToken", t).apply()
        return t
    }

    @Synchronized
    fun startNewToken(context: Context): String {
        val t = randomToken()
        prefs(context).edit().putString("currentToken", t).apply()
        return t
    }

    // ---------- تنظیمات عکاس ----------

    fun wifiName(context: Context): String =
        prefs(context).getString("wifiName", "") ?: ""

    fun wifiPassword(context: Context): String =
        prefs(context).getString("wifiPassword", "") ?: ""

    fun cardNumber(context: Context): String =
        prefs(context).getString("cardNumber", "") ?: ""

    fun cardOwner(context: Context): String =
        prefs(context).getString("cardOwner", "") ?: ""

    // آیا قیمت به مشتری نشان داده نشود؟
    fun hidePrices(context: Context): Boolean =
        prefs(context).getBoolean("hidePrices", false)

    fun pricing(context: Context): Pricing {
        val p = prefs(context)
        return Pricing(
            perPhoto = p.getLong("pricePerPhoto", 150000L),
            bonusOn = p.getBoolean("bonusOn", false),
            every = p.getInt("bonusEvery", 3),
            free = p.getInt("bonusFree", 1)
        )
    }

    fun save(
        context: Context,
        wifiName: String,
        wifiPassword: String,
        cardDigits: String,
        cardOwner: String,
        hidePrices: Boolean,
        pricing: Pricing
    ) {
        prefs(context).edit()
            .putString("wifiName", wifiName)
            .putString("wifiPassword", wifiPassword)
            .putString("cardNumber", cardDigits.chunked(4).joinToString(" "))
            .putString("cardOwner", cardOwner)
            .putBoolean("hidePrices", hidePrices)
            .putLong("pricePerPhoto", pricing.perPhoto)
            .putBoolean("bonusOn", pricing.bonusOn)
            .putInt("bonusEvery", pricing.every)
            .putInt("bonusFree", pricing.free)
            .apply()
    }

    // ---------- محاسبهٔ قیمت ----------

    // ارقام فارسی و عربی را به انگلیسی تبدیل می‌کند
    fun normalizeDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    // تعداد عکس‌های رایگان برای n عکس انتخاب‌شده
    fun calcFree(p: Pricing, n: Int): Int {
        if (n <= 0 || !p.bonusOn) return 0
        if (p.every < 2 || p.free < 1 || p.free >= p.every) return 0
        return (n / p.every) * p.free
    }

    // مبلغ کل برای n عکس
    fun calcPrice(p: Pricing, n: Int): Long {
        if (n <= 0) return 0L
        val payable = maxOf(0, n - calcFree(p, n))
        return payable.toLong() * p.perPhoto
    }

    fun freeCount(context: Context, count: Int): Int = calcFree(pricing(context), count)

    fun priceFor(context: Context, count: Int): Long = calcPrice(pricing(context), count)

    // ---------- واترمارک ----------

    // متنی که عکاس وارد کرده (ممکن است خالی باشد)
    fun watermarkRaw(context: Context): String =
        prefs(context).getString("watermark", "") ?: ""

    // متنی که واقعاً روی عکس چاپ می‌شود
    fun watermarkText(context: Context): String {
        val t = watermarkRaw(context).trim()
        return if (t.isEmpty()) "PHOTO PREVIEW" else t
    }

    fun saveWatermark(context: Context, text: String) {
        prefs(context).edit().putString("watermark", text.trim()).apply()
    }

    // محل واترمارک: عدد از -20 (بالای عکس) تا +20 (پایین عکس)، 0 = وسط
    fun watermarkPos(context: Context): Int =
        prefs(context).getInt("watermarkPos", 15).coerceIn(-20, 20)

    fun saveWatermarkPos(context: Context, pos: Int) {
        prefs(context).edit().putInt("watermarkPos", pos.coerceIn(-20, 20)).apply()
    }

    // ---------- ظاهر واترمارک ----------

    fun watermarkCount(context: Context): Int =
        prefs(context).getInt("watermarkCount", 3).coerceIn(1, 6)

    fun watermarkSpacing(context: Context): Int =
        prefs(context).getInt("watermarkSpacing", 3).coerceIn(0, 20)

    // شفافیت به درصد: 10 (کم‌رنگ) تا 100 (پررنگ)
    fun watermarkOpacity(context: Context): Int =
        prefs(context).getInt("watermarkOpacity", 60).coerceIn(10, 100)

    fun saveWatermarkStyle(context: Context, count: Int, spacing: Int, opacity: Int) {
        prefs(context).edit()
            .putInt("watermarkCount", count.coerceIn(1, 6))
            .putInt("watermarkSpacing", spacing.coerceIn(0, 20))
            .putInt("watermarkOpacity", opacity.coerceIn(10, 100))
            .apply()
    }

    // همهٔ تنظیمات واترمارک یک‌جا
    fun watermarkStyle(context: Context): WatermarkStyle = WatermarkStyle(
        text = watermarkText(context),
        pos = watermarkPos(context),
        count = watermarkCount(context),
        spacing = watermarkSpacing(context),
        opacity = watermarkOpacity(context)
    )
}