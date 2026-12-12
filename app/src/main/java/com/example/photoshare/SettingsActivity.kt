package com.example.photoshare

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class SettingsActivity : Activity() {

    private fun note(content: String): TextView {
        val t = Ui.label(this, content, 13f, Ui.cSub)
        t.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6))
        return t
    }

    private fun EditText.onChange(cb: () -> Unit) {
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) { cb() }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun toLongSafe(s: String): Long =
        AppSettings.normalizeDigits(s).filter { it.isDigit() }.toLongOrNull() ?: 0L

    private fun toIntSafe(s: String): Int =
        AppSettings.normalizeDigits(s).filter { it.isDigit() }.toIntOrNull() ?: 0

    private fun openSettings(action: String, failMessage: String) {
        try {
            startActivity(Intent(action))
        } catch (e: Exception) {
            Toast.makeText(this, failMessage, Toast.LENGTH_LONG).show()
        }
    }

    private fun money(v: Long): String = String.format(Locale.US, "%,d", v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.setupWindow(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Ui.applyInsets(root, Ui.dp(this, 16))

        // ----- هدر تنظیمات -----
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        val hlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        hlp.bottomMargin = Ui.dp(this, 16)
        header.layoutParams = hlp

        val backBtn = Ui.iconCircleButton(this, R.drawable.ic_back_rtl)
        (backBtn.layoutParams as LinearLayout.LayoutParams).marginEnd = Ui.dp(this, 12)
        backBtn.setOnClickListener { finish() }
        header.addView(backBtn)

        header.addView(
            Ui.label(this, "تنظیمات", 22f, Ui.cText, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(Ui.iconBadge(this, R.drawable.ic_settings))
        root.addView(header)

        // ----- هات‌اسپات -----
        val hotspotCard = Ui.cardBox(this)
        hotspotCard.addView(Ui.cardHeader(this, "هات‌اسپات", R.drawable.ic_wifi))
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
        val openHotspot = Ui.button(
            this,
            "باز کردن تنظیمات گوشی (نام و رمز)",
            Ui.Kind.OUTLINE,
            R.drawable.ic_settings
        )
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
        payCard.addView(Ui.cardHeader(this, "پرداخت", R.drawable.ic_card))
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

        // ----- واترمارک -----
        val wmCard = Ui.cardBox(this)
        wmCard.addView(Ui.cardHeader(this, "واترمارک روی عکس‌ها", R.drawable.ic_watermark))
        wmCard.addView(
            note("آی‌دی یا نام استودیوی خودت را بنویس (مثلاً @my_studio). اگر خالی بگذاری، PHOTO PREVIEW نوشته می‌شود. بعد از ذخیره، پیش‌نمایش‌های آلبوم فعلی دوباره ساخته می‌شود.")
        )
        val watermark: EditText = Ui.field(
            this, "مثلاً @my_studio", AppSettings.watermarkRaw(this), InputType.TYPE_CLASS_TEXT
        )
        watermark.filters = arrayOf(InputFilter.LengthFilter(30))
        wmCard.addView(watermark)

        val wmSub = Ui.label(this, "محل و ظاهر واترمارک", 15f, Ui.cText, true)
        wmSub.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4))
        wmCard.addView(wmSub)
        wmCard.addView(
            note("با دستگیره‌ها محل، فاصله و شفافیت واترمارک را تنظیم کن؛ عکس نمونهٔ زیر فوراً عوض می‌شود.")
        )

        // تعداد واترمارک
        wmCard.addView(Ui.label(this, "تعداد واترمارک", 13.5f, Ui.cSub))
        val countOptions = (1..6).map { it.toString() }
        val countSpinner = Spinner(this)
        countSpinner.background = Ui.shape(this, Ui.cCardAlt, 14, Ui.cLine)
        countSpinner.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6))
        val slp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        slp.topMargin = Ui.dp(this, 6)
        countSpinner.layoutParams = slp
        val spinnerAdapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_item, countOptions
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(Ui.cText)
                v.textSize = 15f
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setBackgroundColor(Ui.cCardAlt)
                v.setTextColor(Ui.cText)
                val p = Ui.dp(this@SettingsActivity, 14)
                v.setPadding(p, p, p, p)
                return v
            }
        }
        countSpinner.adapter = spinnerAdapter
        countSpinner.setSelection(AppSettings.watermarkCount(this) - 1)
        wmCard.addView(countSpinner)

        // محل، فاصله، شفافیت
        val posLabel = Ui.label(this, "", 14f, Ui.cAccentLight, true)
        val posBar = Ui.styledSeekBar(this, 40, AppSettings.watermarkPos(this) + 20)
        val spaceLabel = Ui.label(this, "", 14f, Ui.cAccentLight, true)
        val spaceBar = Ui.styledSeekBar(this, 20, AppSettings.watermarkSpacing(this))
        val opacityLabel = Ui.label(this, "", 14f, Ui.cAccentLight, true)
        val opacityBar = Ui.styledSeekBar(this, 90, AppSettings.watermarkOpacity(this) - 10)
        posLabel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4))
        spaceLabel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4))
        opacityLabel.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4))

        val posPreview = ImageView(this)
        posPreview.background = Ui.shape(this, Ui.cCardAlt, 16, Ui.cStroke)
        posPreview.clipToOutline = true
        posPreview.scaleType = ImageView.ScaleType.CENTER_CROP
        val pvp = LinearLayout.LayoutParams(Ui.dp(this, 200), Ui.dp(this, 267))
        pvp.gravity = Gravity.CENTER_HORIZONTAL
        pvp.topMargin = Ui.dp(this, 14)
        posPreview.layoutParams = pvp

        wmCard.addView(posLabel)
        wmCard.addView(posBar)
        wmCard.addView(spaceLabel)
        wmCard.addView(spaceBar)
        wmCard.addView(opacityLabel)
        wmCard.addView(opacityBar)
        wmCard.addView(posPreview)

        fun currentStyle(): WatermarkStyle = WatermarkStyle(
            watermark.text.toString().trim().ifEmpty { "PHOTO PREVIEW" },
            posBar.progress - 20,
            countSpinner.selectedItemPosition + 1,
            spaceBar.progress,
            opacityBar.progress + 10
        )

        fun refreshWm() {
            val s = currentStyle()
            val sign = if (s.pos > 0) "+" else ""
            posLabel.text = "محل (بالا ← پایین): $sign${s.pos}"
            spaceLabel.text = "فاصلهٔ واترمارک‌ها: ${s.spacing}"
            opacityLabel.text = "شفافیت: ${s.opacity}٪"
            posPreview.setImageBitmap(Watermark.sample(s))
        }

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                refreshWm()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        }
        posBar.setOnSeekBarChangeListener(seekListener)
        spaceBar.setOnSeekBarChangeListener(seekListener)
        opacityBar.setOnSeekBarChangeListener(seekListener)
        countSpinner.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?, view: View?, position: Int, id: Long
                ) {
                    refreshWm()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        watermark.onChange { refreshWm() }
        refreshWm()
        root.addView(wmCard)

        val pr = AppSettings.pricing(this)

        // ----- نمایش قیمت به مشتری -----
        val showCard = Ui.cardBox(this)
        showCard.addView(Ui.cardHeader(this, "نمایش قیمت به مشتری", R.drawable.ic_tag))
        showCard.addView(
            note("اگر فعال کنی، هیچ قیمت یا تخفیفی روی صفحهٔ مشتری دیده نمی‌شود و سرور اصلاً قیمتی نمی‌فرستد. مبلغ فقط روی گوشی خودت نمایش داده می‌شود.")
        )
        val hidePrices = Ui.styledSwitch(this, "قیمت را به مشتری نشان نده", AppSettings.hidePrices(this))
        showCard.addView(hidePrices)
        root.addView(showCard)

        // ----- قیمت هر عکس -----
        val priceCard = Ui.cardBox(this)
        priceCard.addView(Ui.cardHeader(this, "قیمت هر عکس (تومان)", R.drawable.ic_tag))
        priceCard.addView(
            note("هر عکسی که مشتری انتخاب کند، این مبلغ به جمع اضافه می‌شود. مثلاً با ۳۰۰٬۰۰۰: یک عکس ۳۰۰٬۰۰۰، دو عکس ۶۰۰٬۰۰۰ و همین‌طور ادامه.")
        )
        val perPhoto: EditText = Ui.field(
            this, "مثلاً 300000",
            if (pr.perPhoto > 0) pr.perPhoto.toString() else "",
            InputType.TYPE_CLASS_NUMBER
        )
        priceCard.addView(perPhoto)
        root.addView(priceCard)

        // ----- تخفیف / عکس رایگان -----
        val bonusCard = Ui.cardBox(this)
        bonusCard.addView(Ui.cardHeader(this, "تخفیف (عکس رایگان)", R.drawable.ic_tag))
        bonusCard.addView(
            note("به ازای هر N عکسی که مشتری انتخاب کند، M عکس رایگان می‌شود. مثلاً N=3 و M=1: از هر ۳ عکس، قیمت یکی حساب نمی‌شود.")
        )
        val bonusOn = Ui.styledSwitch(this, "تخفیف فعال باشد", pr.bonusOn)
        val every: EditText = Ui.field(
            this, "به ازای هر چند عکس؟ (مثلاً 3)", pr.every.toString(), InputType.TYPE_CLASS_NUMBER
        )
        val free: EditText = Ui.field(
            this, "چند عکس رایگان؟ (مثلاً 1)", pr.free.toString(), InputType.TYPE_CLASS_NUMBER
        )
        every.isEnabled = pr.bonusOn
        free.isEnabled = pr.bonusOn

        val preview = Ui.label(this, "", 13.5f, Ui.cText)
        preview.background = Ui.shape(this, Ui.cCardAlt, 14, Ui.cStroke)
        val pp = Ui.dp(this, 14)
        preview.setPadding(pp, pp, pp, pp)
        val plp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        plp.topMargin = Ui.dp(this, 12)
        preview.layoutParams = plp

        bonusCard.addView(bonusOn)
        bonusCard.addView(every)
        bonusCard.addView(free)
        bonusCard.addView(preview)
        root.addView(bonusCard)

        fun currentPricing(): Pricing = Pricing(
            toLongSafe(perPhoto.text.toString()),
            bonusOn.isChecked,
            toIntSafe(every.text.toString()),
            toIntSafe(free.text.toString())
        )

        fun bonusValid(p: Pricing): Boolean = p.every >= 2 && p.free >= 1 && p.free < p.every

        fun refreshPreview() {
            val p = currentPricing()
            if (p.bonusOn && !bonusValid(p)) {
                preview.text = "⚠ تعداد عکس رایگان باید کمتر از تعداد گروه باشد (و گروه حداقل ۲)."
                return
            }
            val samples = if (p.bonusOn) listOf(1, p.every, p.every * 2) else listOf(1, 2, 3)
            val lines = samples.joinToString("\n") { n ->
                val f = AppSettings.calcFree(p, n)
                val extra = if (f > 0) " (شامل $f عکس رایگان)" else ""
                "$n عکس$extra  ←  ${money(AppSettings.calcPrice(p, n))} تومان"
            }
            preview.text = "مثال:\n$lines"
        }

        perPhoto.onChange { refreshPreview() }
        every.onChange { refreshPreview() }
        free.onChange { refreshPreview() }
        bonusOn.setOnCheckedChangeListener { _, checked ->
            every.isEnabled = checked
            free.isEnabled = checked
            refreshPreview()
        }
        refreshPreview()

        // ----- پایداری -----
        val stableCard = Ui.cardBox(this)
        stableCard.addView(Ui.cardHeader(this, "پایداری سرور", R.drawable.ic_shield))
        stableCard.addView(
            note("بعضی گوشی‌ها برای صرفه‌جویی باتری برنامه را می‌بندند. برنامه را از محدودیت باتری خارج کن (گزینهٔ «بدون محدودیت» یا «Unrestricted»).")
        )
        val batteryButton = Ui.button(
            this,
            "باز کردن تنظیمات باتری",
            Ui.Kind.OUTLINE,
            R.drawable.ic_shield
        )
        batteryButton.setOnClickListener {
            openSettings(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                "باز نشد. از تنظیمات گوشی، بخش باتری را پیدا کن."
            )
        }
        stableCard.addView(batteryButton)
        root.addView(stableCard)

        // ----- دکمه‌ها -----
        val saveButton = Ui.button(this, "ذخیره", Ui.Kind.GREEN, R.drawable.ic_check)
        val cancelButton = Ui.button(this, "بازگشت بدون ذخیره", Ui.Kind.OUTLINE)

        saveButton.setOnClickListener {
            val pass = wifiPassword.text.toString()
            val digits = AppSettings.normalizeDigits(cardNumber.text.toString())
                .filter { it.isDigit() }
            val p = currentPricing()

            if (pass.isNotEmpty() && pass.length < 8) {
                Toast.makeText(this, "رمز هات‌اسپات باید حداقل ۸ حرف باشد.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (digits.isNotEmpty() && digits.length !in 12..19) {
                Toast.makeText(this, "شماره کارت درست نیست (معمولاً ۱۶ رقم).", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!hidePrices.isChecked && p.perPhoto <= 0L) {
                Toast.makeText(
                    this,
                    "قیمت هر عکس را وارد کن، یا گزینهٔ «قیمت را به مشتری نشان نده» را فعال کن.",
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            if (p.bonusOn && !bonusValid(p)) {
                Toast.makeText(
                    this,
                    "عدد تخفیف درست نیست: تعداد رایگان باید کمتر از تعداد گروه باشد.",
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
                hidePrices.isChecked,
                p
            )
            val newWatermark = watermark.text.toString().trim()
            val newPos = posBar.progress - 20
            val newCount = countSpinner.selectedItemPosition + 1
            val newSpacing = spaceBar.progress
            val newOpacity = opacityBar.progress + 10
            val changed = newWatermark != AppSettings.watermarkRaw(this) ||
                newPos != AppSettings.watermarkPos(this) ||
                newCount != AppSettings.watermarkCount(this) ||
                newSpacing != AppSettings.watermarkSpacing(this) ||
                newOpacity != AppSettings.watermarkOpacity(this)
            AppSettings.saveWatermark(this, newWatermark)
            AppSettings.saveWatermarkPos(this, newPos)
            AppSettings.saveWatermarkStyle(this, newCount, newSpacing, newOpacity)
            if (changed) {
                val app = applicationContext
                Thread {
                    AlbumStore.regeneratePreviews(app, AppSettings.currentToken(app))
                }.start()
            }
            Toast.makeText(this, "ذخیره شد ✓", Toast.LENGTH_SHORT).show()
            finish()
        }
        cancelButton.setOnClickListener { finish() }

        root.addView(saveButton)
        root.addView(cancelButton)

        val scroll = ScrollView(this)
        scroll.setBackgroundResource(R.drawable.bg_app_backdrop)
        scroll.addView(root)
        setContentView(scroll)
    }
}
