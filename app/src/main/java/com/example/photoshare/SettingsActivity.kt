package com.example.photoshare

import android.app.Activity
import android.content.Context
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

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(L10n.wrap(newBase))
    }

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
        root.layoutDirection =
            if (L10n.isEnglish(this)) View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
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

        val backBtn = Ui.iconCircleButton(
            this,
            if (L10n.isEnglish(this)) R.drawable.ic_back_ltr else R.drawable.ic_back_rtl
        )
        (backBtn.layoutParams as LinearLayout.LayoutParams).marginEnd = Ui.dp(this, 12)
        backBtn.setOnClickListener { finish() }
        header.addView(backBtn)

        header.addView(
            Ui.label(this, getString(R.string.settings), 22f, Ui.cText, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(Ui.iconBadge(this, R.drawable.ic_settings))
        root.addView(header)

        // ----- زبان -----
        val langCard = Ui.cardBox(this)
        langCard.addView(Ui.cardHeader(this, getString(R.string.language), R.drawable.ic_settings))
        langCard.addView(note(getString(R.string.language_note)))
        val langSpinner = Spinner(this)
        langSpinner.background = Ui.shape(this, Ui.cCardAlt, 14, Ui.cLine)
        langSpinner.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6))
        val langLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        langLp.topMargin = Ui.dp(this, 6)
        langSpinner.layoutParams = langLp
        val langOptions = listOf(
            getString(R.string.lang_persian),
            getString(R.string.lang_english)
        )
        val langAdapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_spinner_item, langOptions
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
        langSpinner.adapter = langAdapter
        langSpinner.setSelection(if (L10n.isEnglish(this)) 1 else 0, false)
        langSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?, view: View?, position: Int, id: Long
            ) {
                val newLang = if (position == 1) L10n.ENGLISH else L10n.PERSIAN
                if (newLang != AppSettings.language(this@SettingsActivity)) {
                    AppSettings.saveLanguage(this@SettingsActivity, newLang)
                    recreate()
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        langCard.addView(langSpinner)
        root.addView(langCard)

        // ----- هات‌اسپات -----
        val hotspotCard = Ui.cardBox(this)
        hotspotCard.addView(Ui.cardHeader(this, getString(R.string.hotspot), R.drawable.ic_wifi))
        hotspotCard.addView(
            note(getString(R.string.hotspot_note))
        )
        val wifiName: EditText = Ui.field(
            this, getString(R.string.hotspot_name), AppSettings.wifiName(this), InputType.TYPE_CLASS_TEXT
        )
        val wifiPassword: EditText = Ui.field(
            this, getString(R.string.hotspot_password), AppSettings.wifiPassword(this),
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        )
        hotspotCard.addView(wifiName)
        hotspotCard.addView(wifiPassword)
        val openHotspot = Ui.button(
            this,
            getString(R.string.open_phone_settings),
            Ui.Kind.OUTLINE,
            R.drawable.ic_settings
        )
        openHotspot.setOnClickListener {
            openSettings(
                Settings.ACTION_WIRELESS_SETTINGS,
                getString(R.string.open_hotspot_failed)
            )
        }
        hotspotCard.addView(openHotspot)
        root.addView(hotspotCard)

        // ----- پرداخت -----
        val payCard = Ui.cardBox(this)
        payCard.addView(Ui.cardHeader(this, getString(R.string.payment), R.drawable.ic_card))
        payCard.addView(
            note(getString(R.string.payment_note))
        )
        val cardNumber: EditText = Ui.field(
            this, getString(R.string.card_number),
            AppSettings.cardNumber(this).filter { it.isDigit() },
            InputType.TYPE_CLASS_NUMBER
        )
        val cardOwner: EditText = Ui.field(
            this, getString(R.string.card_owner), AppSettings.cardOwner(this), InputType.TYPE_CLASS_TEXT
        )
        payCard.addView(cardNumber)
        payCard.addView(cardOwner)
        root.addView(payCard)

        // ----- واترمارک -----
        val wmCard = Ui.cardBox(this)
        wmCard.addView(Ui.cardHeader(this, getString(R.string.watermark_title), R.drawable.ic_watermark))
        wmCard.addView(
            note(getString(R.string.watermark_note))
        )
        val watermark: EditText = Ui.field(
            this, getString(R.string.watermark_hint), AppSettings.watermarkRaw(this), InputType.TYPE_CLASS_TEXT
        )
        watermark.filters = arrayOf(InputFilter.LengthFilter(30))
        wmCard.addView(watermark)

        val wmSub = Ui.label(this, getString(R.string.watermark_style), 15f, Ui.cText, true)
        wmSub.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 4))
        wmCard.addView(wmSub)
        wmCard.addView(
            note(getString(R.string.watermark_style_note))
        )

        // تعداد واترمارک
        wmCard.addView(Ui.label(this, getString(R.string.watermark_count), 13.5f, Ui.cSub))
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
            posLabel.text = getString(R.string.watermark_pos_label, sign, s.pos)
            spaceLabel.text = getString(R.string.watermark_spacing_label, s.spacing)
            opacityLabel.text = getString(R.string.watermark_opacity_label, s.opacity)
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
        showCard.addView(Ui.cardHeader(this, getString(R.string.show_price_title), R.drawable.ic_tag))
        showCard.addView(
            note(getString(R.string.show_price_note))
        )
        val hidePrices = Ui.styledSwitch(this, getString(R.string.hide_prices), AppSettings.hidePrices(this))
        showCard.addView(hidePrices)
        root.addView(showCard)

        // ----- قیمت هر عکس -----
        val priceCard = Ui.cardBox(this)
        priceCard.addView(Ui.cardHeader(this, getString(R.string.price_per_photo), R.drawable.ic_tag))
        priceCard.addView(
            note(getString(R.string.price_per_photo_note))
        )
        val perPhoto: EditText = Ui.field(
            this, getString(R.string.price_hint),
            if (pr.perPhoto > 0) pr.perPhoto.toString() else "",
            InputType.TYPE_CLASS_NUMBER
        )
        priceCard.addView(perPhoto)
        root.addView(priceCard)

        // ----- تخفیف / عکس رایگان -----
        val bonusCard = Ui.cardBox(this)
        bonusCard.addView(Ui.cardHeader(this, getString(R.string.discount_title), R.drawable.ic_tag))
        bonusCard.addView(
            note(getString(R.string.discount_note))
        )
        val bonusOn = Ui.styledSwitch(this, getString(R.string.discount_enabled), pr.bonusOn)
        val every: EditText = Ui.field(
            this, getString(R.string.discount_every), pr.every.toString(), InputType.TYPE_CLASS_NUMBER
        )
        val free: EditText = Ui.field(
            this, getString(R.string.discount_free), pr.free.toString(), InputType.TYPE_CLASS_NUMBER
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
                preview.text = getString(R.string.discount_invalid)
                return
            }
            val samples = if (p.bonusOn) listOf(1, p.every, p.every * 2) else listOf(1, 2, 3)
            val lines = samples.joinToString("\n") { n ->
                val f = AppSettings.calcFree(p, n)
                val extra = if (f > 0) getString(R.string.includes_free, f) else ""
                getString(R.string.example_line, n, extra, money(AppSettings.calcPrice(p, n)))
            }
            preview.text = getString(R.string.example_header, lines)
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
        stableCard.addView(Ui.cardHeader(this, getString(R.string.server_stability), R.drawable.ic_shield))
        stableCard.addView(
            note(getString(R.string.stability_note))
        )
        val batteryButton = Ui.button(
            this,
            getString(R.string.open_battery_settings),
            Ui.Kind.OUTLINE,
            R.drawable.ic_shield
        )
        batteryButton.setOnClickListener {
            openSettings(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                getString(R.string.open_battery_failed)
            )
        }
        stableCard.addView(batteryButton)
        root.addView(stableCard)

        // ----- دکمه‌ها -----
        val saveButton = Ui.button(this, getString(R.string.save), Ui.Kind.GREEN, R.drawable.ic_check)
        val cancelButton = Ui.button(this, getString(R.string.back_without_save), Ui.Kind.OUTLINE)

        saveButton.setOnClickListener {
            val pass = wifiPassword.text.toString()
            val digits = AppSettings.normalizeDigits(cardNumber.text.toString())
                .filter { it.isDigit() }
            val p = currentPricing()

            if (pass.isNotEmpty() && pass.length < 8) {
                Toast.makeText(this, getString(R.string.err_password_short), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (digits.isNotEmpty() && digits.length !in 12..19) {
                Toast.makeText(this, getString(R.string.err_card_invalid), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!hidePrices.isChecked && p.perPhoto <= 0L) {
                Toast.makeText(
                    this,
                    getString(R.string.err_price_required),
                    Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            if (p.bonusOn && !bonusValid(p)) {
                Toast.makeText(
                    this,
                    getString(R.string.err_discount_invalid),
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
            Toast.makeText(this, getString(R.string.saved), Toast.LENGTH_SHORT).show()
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
