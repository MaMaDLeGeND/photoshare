package com.example.photoshare

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import java.util.Locale

// انتخاب زبان برنامه در یک جا: انگلیسی (پیش‌فرض) یا فارسی
object L10n {

    const val PERSIAN = "fa"
    const val ENGLISH = "en"

    fun isEnglish(context: Context): Boolean = AppSettings.language(context) == ENGLISH

    // یک Context با زبان انتخاب‌شده می‌سازد؛ getString از همین استفاده می‌کند
    fun wrap(context: Context): Context {
        val locale = Locale.forLanguageTag(AppSettings.language(context))
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return context.createConfigurationContext(config)
    }

    fun localized(context: Context): Context = wrap(context)

    fun t(context: Context, @StringRes id: Int): String = wrap(context).getString(id)

    fun t(context: Context, @StringRes id: Int, vararg args: Any): String =
        wrap(context).getString(id, *args)
}
