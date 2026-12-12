package com.example.photoshare

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.WindowCompat

object Ui {

    // پالت تیرهٔ بنفش-مشکی مدرن
    val cBg = Color.parseColor("#0D0A1A")
    val cCard = Color.parseColor("#18132B")
    val cCardAlt = Color.parseColor("#211B3A")
    val cStroke = Color.parseColor("#2E2650")
    val cPrimary = Color.parseColor("#7C3AED")
    val cPrimaryEnd = Color.parseColor("#5B46F6")
    val cPrimarySoft = Color.parseColor("#2B1F54")
    val cAccentLight = Color.parseColor("#A78BFA")
    val cGreen = Color.parseColor("#22C55E")
    val cGreenEnd = Color.parseColor("#16A34A")
    val cGreenSoft = Color.parseColor("#132F23")
    val cDanger = Color.parseColor("#F87171")
    val cDangerBg = Color.parseColor("#2A1520")
    val cDangerStroke = Color.parseColor("#5C2434")
    val cText = Color.parseColor("#F8F7FF")
    val cSub = Color.parseColor("#9E98BD")
    val cLine = Color.parseColor("#312856")
    val cWarnBg = Color.parseColor("#292014")
    val cWarnStroke = Color.parseColor("#6B4E1B")
    val cWarnText = Color.parseColor("#FCD34D")

    enum class Kind { PRIMARY, GREEN, OUTLINE, DANGER }

    fun dp(ctx: Context, v: Int): Int =
        (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(
        ctx: Context,
        fill: Int,
        radiusDp: Int,
        stroke: Int? = null,
        strokeDp: Int = 1
    ): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(ctx, radiusDp).toFloat()
        if (stroke != null) d.setStroke(dp(ctx, strokeDp), stroke)
        return d
    }

    fun gradientShape(
        ctx: Context,
        startColor: Int,
        endColor: Int,
        radiusDp: Int,
        stroke: Int? = null
    ): GradientDrawable {
        val d = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(startColor, endColor)
        )
        d.cornerRadius = dp(ctx, radiusDp).toFloat()
        if (stroke != null) d.setStroke(dp(ctx, 1), stroke)
        return d
    }

    private fun ripple(drawable: Drawable): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf(Color.parseColor("#33FFFFFF")), drawable, null)

    // رنگ نوار بالا و پایین گوشی (آیکون‌های سفید روی پس‌زمینهٔ تیره)
    @Suppress("DEPRECATION")
    fun setupWindow(activity: Activity) {
        val w = activity.window
        w.statusBarColor = cBg
        w.navigationBarColor = cBg
        val controller = WindowCompat.getInsetsController(w, w.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    // جلوگیری از رفتن محتوا زیر نوار بالا/پایین و کیبورد
    @Suppress("DEPRECATION")
    fun applyInsets(view: View, basePx: Int) {
        view.setPadding(basePx, basePx, basePx, basePx)
        view.setOnApplyWindowInsetsListener { v, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                top = b.top
                bottom = b.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }
            v.setPadding(basePx, basePx + top, basePx, basePx + bottom)
            insets
        }
    }

    fun label(
        ctx: Context,
        content: String,
        sizeSp: Float = 15f,
        color: Int = cText,
        bold: Boolean = false
    ): TextView {
        val t = TextView(ctx)
        t.text = content
        t.textSize = sizeSp
        t.setTextColor(color)
        if (bold) t.setTypeface(t.typeface, Typeface.BOLD)
        return t
    }

    fun cardBox(
        ctx: Context,
        fill: Int = cCard,
        stroke: Int = cStroke
    ): LinearLayout {
        val c = LinearLayout(ctx)
        c.orientation = LinearLayout.VERTICAL
        c.background = shape(ctx, fill, 20, stroke)
        c.elevation = dp(ctx, 4).toFloat()
        val p = dp(ctx, 16)
        c.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(ctx, 14)
        c.layoutParams = lp
        return c
    }

    // نشان آیکون گرد/مربعی با پس‌زمینهٔ رنگی لطیف
    fun iconBadge(
        ctx: Context,
        iconRes: Int,
        bgColor: Int = cPrimarySoft,
        tintColor: Int = cAccentLight,
        sizeDp: Int = 38,
        radiusDp: Int = 12,
        iconPaddingDp: Int = 8
    ): ImageView {
        val iv = ImageView(ctx)
        iv.setImageResource(iconRes)
        iv.imageTintList = ColorStateList.valueOf(tintColor)
        val pad = dp(ctx, iconPaddingDp)
        iv.setPadding(pad, pad, pad, pad)
        iv.background = shape(ctx, bgColor, radiusDp)
        iv.layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        return iv
    }

    // هدر هر کارت همراه با آیکون و زیرعنوان اختیاری
    fun cardHeader(
        ctx: Context,
        title: String,
        iconRes: Int,
        subtitle: String? = null,
        badgeBg: Int = cPrimarySoft,
        badgeTint: Int = cAccentLight
    ): LinearLayout {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(ctx, 8)
        row.layoutParams = lp

        val badge = iconBadge(ctx, iconRes, badgeBg, badgeTint)
        val blp = badge.layoutParams as LinearLayout.LayoutParams
        blp.marginEnd = dp(ctx, 12)
        badge.layoutParams = blp
        row.addView(badge)

        val textCol = LinearLayout(ctx)
        textCol.orientation = LinearLayout.VERTICAL
        textCol.addView(label(ctx, title, 17f, cText, true))
        if (!subtitle.isNullOrEmpty()) {
            textCol.addView(label(ctx, subtitle, 12.5f, cSub))
        }
        row.addView(textCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    // دکمهٔ مدرن با آیکون و متن وسط‌چین
    class ActionButton(
        ctx: Context,
        initialText: String,
        initialKind: Kind = Kind.PRIMARY,
        initialIcon: Int = 0
    ) : LinearLayout(ctx) {

        private val iconView = ImageView(ctx)
        private val textView = label(ctx, initialText, 14.5f, Color.WHITE, true)

        init {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            minimumHeight = dp(ctx, 50)
            val lp = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.topMargin = dp(ctx, 10)
            layoutParams = lp
            setPadding(dp(ctx, 12), dp(ctx, 11), dp(ctx, 12), dp(ctx, 11))

            val ilp = LayoutParams(dp(ctx, 18), dp(ctx, 18))
            ilp.marginEnd = dp(ctx, 8)
            iconView.layoutParams = ilp

            textView.gravity = Gravity.CENTER
            textView.maxLines = 2
            addView(iconView)
            addView(textView)
            update(initialText, initialKind, initialIcon)
        }

        fun update(text: String, kind: Kind, iconRes: Int = 0) {
            textView.text = text
            val bg: Drawable
            val fg: Int
            when (kind) {
                Kind.PRIMARY -> {
                    bg = gradientShape(context, cPrimary, cPrimaryEnd, 14)
                    fg = Color.WHITE
                }
                Kind.GREEN -> {
                    bg = gradientShape(context, cGreen, cGreenEnd, 14)
                    fg = Color.WHITE
                }
                Kind.OUTLINE -> {
                    bg = shape(context, cCardAlt, 14, cStroke)
                    fg = cText
                }
                Kind.DANGER -> {
                    bg = shape(context, cDangerBg, 14, cDangerStroke)
                    fg = cDanger
                }
            }
            background = ripple(bg)
            textView.setTextColor(fg)
            if (iconRes != 0) {
                iconView.setImageResource(iconRes)
                iconView.imageTintList = ColorStateList.valueOf(fg)
                iconView.visibility = View.VISIBLE
            } else {
                iconView.visibility = View.GONE
            }
        }
    }

    fun button(
        ctx: Context,
        content: String,
        kind: Kind = Kind.PRIMARY,
        iconRes: Int = 0
    ): ActionButton = ActionButton(ctx, content, kind, iconRes)

    // برچسب وضعیت کوچک مثل «● روشن»
    fun setPill(ctx: Context, t: TextView, content: String, fill: Int, txt: Int, stroke: Int? = null) {
        t.text = content
        t.textSize = 12.5f
        t.setTypeface(t.typeface, Typeface.BOLD)
        t.setTextColor(txt)
        t.background = shape(ctx, fill, 20, stroke)
        t.setPadding(dp(ctx, 12), dp(ctx, 5), dp(ctx, 12), dp(ctx, 5))
    }

    // دکمهٔ گرد آیکونی (مثل تنظیمات یا بازگشت)
    fun iconCircleButton(ctx: Context, iconRes: Int): ImageView {
        val iv = ImageView(ctx)
        iv.setImageResource(iconRes)
        iv.imageTintList = ColorStateList.valueOf(cText)
        val pad = dp(ctx, 10)
        iv.setPadding(pad, pad, pad, pad)
        iv.isClickable = true
        iv.isFocusable = true
        iv.background = ripple(shape(ctx, cCard, 22, cStroke))
        iv.elevation = dp(ctx, 3).toFloat()
        iv.layoutParams = LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44))
        return iv
    }

    fun field(ctx: Context, hintText: String, value: String, type: Int): EditText {
        val e = EditText(ctx)
        e.hint = hintText
        e.setText(value)
        e.inputType = type
        e.setTextColor(cText)
        e.setHintTextColor(cSub)
        e.textSize = 15f
        e.background = shape(ctx, cCardAlt, 14, cLine)
        val p = dp(ctx, 14)
        e.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(ctx, 8)
        e.layoutParams = lp
        return e
    }

    // سوییچ مدرن با رنگ بنفش
    fun styledSwitch(ctx: Context, title: String, checked: Boolean): SwitchCompat {
        val s = SwitchCompat(ctx)
        s.text = title
        s.isChecked = checked
        s.textSize = 15f
        s.setTextColor(cText)
        s.setPadding(0, dp(ctx, 6), 0, dp(ctx, 6))
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked)
        )
        s.thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, cSub))
        s.trackTintList = ColorStateList(states, intArrayOf(cPrimary, cCardAlt))
        return s
    }

    fun styledSeekBar(ctx: Context, max: Int, progress: Int): SeekBar {
        val s = SeekBar(ctx)
        s.layoutDirection = View.LAYOUT_DIRECTION_LTR
        s.max = max
        s.progress = progress
        s.progressTintList = ColorStateList.valueOf(cPrimary)
        s.progressBackgroundTintList = ColorStateList.valueOf(cLine)
        s.thumbTintList = ColorStateList.valueOf(cAccentLight)
        return s
    }
}
