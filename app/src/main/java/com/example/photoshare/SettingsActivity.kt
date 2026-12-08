package com.example.photoshare

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private fun label(content: String) = TextView(this).apply {
        this.text = content
        textSize = 18f
        setPadding(0, 40, 0, 8)
    }

    private fun note(content: String) = TextView(this).apply {
        this.text = content
        textSize = 13f
        setPadding(0, 0, 0, 8)
    }

    private fun field(hintText: String, value: String, type: Int) = EditText(this).apply {
        this.hint = hintText
        setText(value)
        inputType = type
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 96)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        val title = TextView(this).apply {
            text = "⚙ تنظیمات"
            textSize = 24f
        }

        // --- هات‌اسپات ---
        val wifiName = field(
            "نام هات‌اسپات",
            AppSettings.wifiName(this),
            InputType.TYPE_CLASS_TEXT
        )
        val wifiPassword = field(
            "رمز هات‌اسپات (حداقل ۸ حرف)",
            AppSettings.wifiPassword(this),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        )
        val openHotspot = Button(this).apply { text = "باز کردن تنظیمات گوشی (برای دیدن نام و رمز)" }
        openHotspot.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "باز نشد. از تنظیمات گوشی، بخش هات‌اسپات را پیدا کن.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        val batteryButton = Button(this).apply { text = "جلوگیری از بسته شدن برنامه (تنظیمات باتری)" }
        batteryButton.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "باز نشد. از تنظیمات گوشی، بخش باتری را پیدا کن.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        // --- پرداخت ---
        val cardNumber = field(
            "شماره کارت",
            AppSettings.cardNumber(this).filter { it.isDigit() },
            InputType.TYPE_CLASS_NUMBER
        )
        val cardOwner = field(
            "نام صاحب کارت",
            AppSettings.cardOwner(this),
            InputType.TYPE_CLASS_TEXT
        )

        // --- قیمت‌ها ---
        val tiers = field(
            "هر خط: تعداد=مبلغ",
            AppSettings.tiersText(this),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        ).apply { minLines = 4 }

        val saveButton = Button(this).apply { text = "ذخیره" }
        val cancelButton = Button(this).apply { text = "بازگشت بدون ذخیره" }

        saveButton.setOnClickListener {
            val pass = wifiPassword.text.toString()
            val tiersText = AppSettings.normalizeDigits(tiers.text.toString())
            val digits = AppSettings.normalizeDigits(cardNumber.text.toString())
                .filter { it.isDigit() }

            if (pass.isNotEmpty() && pass.length < 8) {
                Toast.makeText(this, "رمز هات‌اسپات باید حداقل ۸ حرف باشد.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (digits.isNotEmpty() && digits.length !in 12..19) {
                Toast.makeText(this, "شماره کارت درست نیست (معمولاً ۱۶ رقم).", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (AppSettings.parseTiers(tiersText) == null) {
                Toast.makeText(
                    this,
                    "قیمت‌ها درست نیست. هر خط باید مثل 3=300000 باشد.",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }

            AppSettings.save(
                this,
                wifiName.text.toString().trim(),
                pass,
                digits,
                cardOwner.text.toString().trim(),
                tiersText
            )
            Toast.makeText(this, "ذخیره شد ✓", Toast.LENGTH_SHORT).show()
            finish()
        }

        cancelButton.setOnClickListener { finish() }

        root.addView(title)

        root.addView(label("هات‌اسپات"))
        root.addView(note("نام و رمز را دقیقاً مثل تنظیمات هات‌اسپات گوشی وارد کن (حروف بزرگ و کوچک مهم است). QR وای‌فای از همین‌ها ساخته می‌شود."))
        root.addView(wifiName)
        root.addView(wifiPassword)
        root.addView(openHotspot)
        root.addView(batteryButton)

        root.addView(label("پرداخت"))
        root.addView(note("این‌ها روی صفحهٔ مشتری نمایش داده می‌شود. اگر شماره کارت را خالی بگذاری، به مشتری گفته می‌شود روش پرداخت را از تو بپرسد."))
        root.addView(cardNumber)
        root.addView(cardOwner)

        root.addView(label("قیمت‌ها (تومان)"))
        root.addView(note("هر خط: تعداد عکس = مبلغ کل. مثال: 3=300000 یعنی با انتخاب ۳ عکس (تا قبل از ردیف بعدی) مبلغ کل ۳۰۰٬۰۰۰ تومان. بیشتر از آخرین ردیف هم همان مبلغ آخر حساب می‌شود."))
        root.addView(tiers)

        root.addView(saveButton)
        root.addView(cancelButton)

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
    }
}