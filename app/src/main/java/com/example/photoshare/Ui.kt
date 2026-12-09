package com.example.photoshare

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

object Ui {

    val cBg = Color.parseColor("#F2F4F8")
    val cCard = Color.WHITE
    val cPrimary = Color.parseColor("#1976D2")
    val cGreen = Color.parseColor("#2E9E5B")
    val cDanger = Color.parseColor("#D32F2F")
    val cText = Color.parseColor("#1B1F2A")
    val cSub = Color.parseColor("#6B7280")
    val cLine = Color.parseColor("#D9DEE8")
    val cWarnBg = Color.parseColor("#FFF4D6")
    val cWarnText = Color.parseColor("#7A5B00")

    enum class Kind { PRIMARY, GREEN, OUTLINE, DANGER }

    fun dp(ctx: Context, v: Int): Int =
        (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(ctx: Context, fill: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(ctx, radiusDp).toFloat()
        if (stroke != null) d.setStroke(dp(ctx, 1), stroke)
        return d
    }

    // رنگ نوار بالا و پایین گوشی
    @Suppress("DEPRECATION")
    fun setupWindow(activity: Activity) {
        val w = activity.window
        w.statusBarColor = cBg
        w.navigationBarColor = cBg
        w.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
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

    fun cardBox(ctx: Context, fill: Int = cCard): LinearLayout {
        val c = LinearLayout(ctx)
        c.orientation = LinearLayout.VERTICAL
        c.background = shape(ctx, fill, 16)
        c.elevation = dp(ctx, 2).toFloat()
        val p = dp(ctx, 16)
        c.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(ctx, 12)
        c.layoutParams = lp
        return c
    }

    fun style(ctx: Context, b: Button, kind: Kind) {
        var fill = cPrimary
        var txt = Color.WHITE
        var stroke: Int? = null
        when (kind) {
            Kind.PRIMARY -> {}
            Kind.GREEN -> { fill = cGreen }
            Kind.OUTLINE -> { fill = Color.WHITE; txt = cPrimary; stroke = cPrimary }
            Kind.DANGER -> { fill = Color.WHITE; txt = cDanger; stroke = cDanger }
        }
        b.setTextColor(txt)
        b.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#22000000")),
            shape(ctx, fill, 12, stroke),
            null
        )
    }

    fun button(ctx: Context, content: String, kind: Kind = Kind.PRIMARY): Button {
        val b = Button(ctx)
        b.text = content
        b.setAllCaps(false)
        b.textSize = 15f
        b.stateListAnimator = null
        b.minHeight = 0
        b.minimumHeight = 0
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 50))
        lp.topMargin = dp(ctx, 8)
        b.layoutParams = lp
        style(ctx, b, kind)
        return b
    }

    // برچسب گرد کوچک مثل «● روشن»
    fun setPill(ctx: Context, t: TextView, content: String, fill: Int, txt: Int) {
        t.text = content
        t.textSize = 13f
        t.setTextColor(txt)
        t.background = shape(ctx, fill, 20)
        t.setPadding(dp(ctx, 12), dp(ctx, 4), dp(ctx, 12), dp(ctx, 4))
    }

    // دکمهٔ گرد کوچک (مثل چرخ‌دنده)
    fun iconButton(ctx: Context, symbol: String): TextView {
        val t = TextView(ctx)
        t.text = symbol
        t.textSize = 20f
        t.gravity = Gravity.CENTER
        t.setTextColor(cText)
        t.isClickable = true
        t.background = RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#22000000")),
            shape(ctx, cCard, 22),
            null
        )
        t.elevation = dp(ctx, 2).toFloat()
        t.layoutParams = LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 44))
        return t
    }

    fun field(ctx: Context, hintText: String, value: String, type: Int): EditText {
        val e = EditText(ctx)
        e.hint = hintText
        e.setText(value)
        e.inputType = type
        e.setTextColor(cText)
        e.setHintTextColor(cSub)
        e.textSize = 15f
        e.background = shape(ctx, cBg, 12, cLine)
        val p = dp(ctx, 12)
        e.setPadding(p, p, p, p)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(ctx, 8)
        e.layoutParams = lp
        return e
    }
}