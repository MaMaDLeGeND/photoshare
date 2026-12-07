package com.example.photoshare

import android.content.Context
import java.security.SecureRandom

object AppSettings {

    private fun prefs(context: Context) =
        context.getSharedPreferences("photoshare", Context.MODE_PRIVATE)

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
}