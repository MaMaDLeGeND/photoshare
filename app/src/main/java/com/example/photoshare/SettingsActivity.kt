package com.example.photoshare

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {

    private fun note(content: String): TextView {
        val t = Ui.label(this, content, 13f, Ui.cSub)
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4))
        return t
    }

    private fun openSettings(action: String, failMessage: String) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            Toast.makeText(this, failMessage, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.setupWindow(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Ui.applyInsets(root, Ui.dp(this, 16))

        val title = Ui.label(this, "⚙ تنظیمات", 24f, Ui.cText, true)
        title.setPadding(0, 0, 0, Ui.dp(this, 12))
        root.addView(title)

        // ----- هات‌اسپات -----
        val hotspotCard = Ui.cardBox(this)
        hotspotCard.addView(Ui.label(this, "هات‌اسپات", 18f, Ui.cText, true))
        hotspotCard.addView(
            note("نام و رمز را دقیقاً مثل تنظیمات هات‌اسپات گوشی وارد کن (حروف بزرگ و کوچک مهم است). QR وای‌فای از همین‌ها ساخته می‌شود.")
        )
        val wifiName: EditText = Ui.field(
            this, "نام هات‌اسپات", AppSettings.wifiName(this), InputType.TYPE_CLASS_TEXT
        )
        val wifiPassword: EditText = Ui.field(
            this, "رمز هات‌اسپات (حداقل ۸ حرف)", AppSettings.wifiPassword(this),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        )
        hotspotCard.addView(wifiName)
        hotspotCard.addView(wifiPassword)
        val openHotspot = Ui.button(this, "باز کردن تنظیمات گوشی (برای دیدن نام و رمز)", Ui.Kind.OUTLINE)
        openHotspot.setOnClickListener {
            openSettings(
                Settings.ACTION_WIRELESS_SETTINGS,
                "باز نشد. از تنظیمات گوشی، بخش هات‌اسپات را پیدا کن."
            )
        }
        hotspotCard.addView(openHotspot)
        root.addView(hotspotCard)

        // ----- پرداخت -----
        val payCard = Ui.cardBox(this)
        payCard.addView(Ui.label(this, "پرداخت", 18f, Ui.cText, true))
        payCard.addView(
            note("این‌ها روی صفحهٔ مشتری نمایش داده می‌شود. اگر شماره کارت را خالی بگذاری، به مشتری گفته می‌شود روش پرداخت را از تو بپرسد.")
        )
        val cardNumber: EditText = Ui.field(
            this, "شماره کارت",
            AppSettings.cardNumber(this).filter { it.isDigit() },
            InputType.TYPE_CLASS_NUMBER
        )
        val cardOwner: EditText = Ui.field(
            this, "نام صاحب کارت", AppSettings.cardOwner(this), InputType.TYPE_CLASS_TEXT
        )
        payCard.addView(cardNumber)
        payCard.addView(cardOwner)
        root.addView(payCard)

        // ----- قیمت‌ها -----
        val priceCard = Ui.cardBox(this)
        priceCard.addView(Ui.label(this, "قیمت‌ها (تومان)", 18f, Ui.cText, true))
        priceCard.addView(
            note("هر خط: تعداد عکس = مبلغ کل. مثال: 3=300000 یعنی با انتخاب ۳ عکس (تا قبل از ردیف بعدی) مبلغ کل ۳۰۰٬۰۰۰ تومان. بیشتر از آخرین ردیف هم همان مبلغ آخر حساب می‌شود.")
        )
        val tiers: EditText = Ui.field(
            this, "هر خط: تعداد=مبلغ", AppSettings.tiersText(this),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        )
        tiers.minLines = 4
        tiers.gravity = Gravity.TOP or Gravity.START
        priceCard.addView(tiers)
        root.addView(priceCard)

        // ----- پایداری -----
        val stableCard = Ui.cardBox(this)
        stableCard.addView(Ui.label(this, "پایداری سرور", 18f, Ui.cText, true))
        stableCard.addView(
            note("بعضی گوشی‌ها برای صرفه‌جویی باتری برنامه را می‌بندند. برنامه را از محدودیت باتری خارج کن (گزینهٔ «بدون محدودیت» یا «Unrestricted»).")
        )
        val batteryButton = Ui.button(this, "باز کردن تنظیمات باتری", Ui.Kind.OUTLINE)
        batteryButton.setOnClickListener {
            openSettings(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                "باز نشد. از تنظیمات گوشی، بخش باتری را پیدا کن."
            )
        }
        stableCard.addView(batteryButton)
        root.addView(stableCard)

        // ----- دکمه‌ها -----
        val saveButton = Ui.button(this, "ذخیره", Ui.Kind.GREEN)
        val cancelButton = Ui.button(this, "بازگشت بدون ذخیره", Ui.Kind.OUTLINE)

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

        root.addView(saveButton)
        root.addView(cancelButton)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.cBg)
        scroll.addView(root)
        setContentView(scroll)
    }
}