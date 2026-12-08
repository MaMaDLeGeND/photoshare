package com.example.photoshare

import android.content.Context
import java.security.SecureRandom

object AppSettings {

    const val DEFAULT_TIERS = "1=150000\n3=300000\n6=450000"

    private fun prefs(context: Context) =
        context.getSharedPreferences("photoshare", Context.MODE_PRIVATE)

    // ---------- توکن مشتری ----------

    // یک توکن تصادفی ۲۴ حرفی که حدس زدنش عملاً غیرممکن است
    private fun randomToken(): String {
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    // توکن آلبوم مشتری فعلی. اگر هنوز نباشد، یکی می‌سازد.
    @Synchronized
    fun currentToken(context: Context): String {
        val p = prefs(context)
        val existing = p.getString("currentToken", null)
        if (!existing.isNullOrEmpty()) return existing
        val t = randomToken()
        p.edit().putString("currentToken", t).apply()
        return t
    }

    // شروع مشتری جدید: توکن قبلی از کار می‌افتد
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

    fun tiersText(context: Context): String =
        prefs(context).getString("tiers", DEFAULT_TIERS) ?: DEFAULT_TIERS

    fun save(
        context: Context,
        wifiName: String,
        wifiPassword: String,
        cardDigits: String,
        cardOwner: String,
        tiersText: String
    ) {
        prefs(context).edit()
            .putString("wifiName", wifiName)
            .putString("wifiPassword", wifiPassword)
            .putString("cardNumber", cardDigits.chunked(4).joinToString(" "))
            .putString("cardOwner", cardOwner)
            .putString("tiers", tiersText)
            .apply()
    }

    // ---------- قیمت‌ها ----------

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

    // هر خط: تعداد=مبلغ . اگر متن اشتباه باشد null برمی‌گرداند
    fun parseTiers(text: String): Map<Int, Long>? {
        val map = sortedMapOf<Int, Long>()
        for (line in normalizeDigits(text).lines()) {
            val l = line.trim()
            if (l.isEmpty()) continue
            val parts = l.split(Regex("[=:]"))
            if (parts.size != 2) return null
            val count = parts[0].trim().toIntOrNull() ?: return null
            val price = parts[1].trim()
                .replace(",", "").replace("٬", "").replace("،", "")
                .toLongOrNull() ?: return null
            if (count <= 0 || price < 0) return null
            map[count] = price
        }
        return if (map.isEmpty()) null else map
    }

    fun priceTiers(context: Context): Map<Int, Long> =
        parseTiers(tiersText(context)) ?: parseTiers(DEFAULT_TIERS)!!

    // مبلغ کل برای این تعداد عکس
    fun priceFor(context: Context, count: Int): Long {
        if (count <= 0) return 0L
        val tiers = priceTiers(context)
        var p = tiers.values.first()
        for ((n, price) in tiers) {
            if (count >= n) p = price
        }
        return p
    }
}