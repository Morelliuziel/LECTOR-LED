package com.laserfachadas.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.roundToInt

object Ui {
    const val BG = 0xFF101827.toInt()
    const val CARD = 0xFF1D2A3B.toInt()
    const val TEXT = 0xFFF2F5FB.toInt()
    const val MUTED = 0xFFB2C0D1.toInt()
    const val ACCENT = 0xFFE74C5B.toInt()
    const val OUTLINE = 0xFF3C4D61.toInt()

    fun Context.dp(n: Float): Int = (n * resources.displayMetrics.density).roundToInt()

    fun shape(color: Int, stroke: Int? = null, radius: Float = 12f): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = radius * android.content.res.Resources.getSystem().displayMetrics.density
            setColor(color)
            if (stroke != null) setStroke(2, stroke)
        }

    fun column(context: Context): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(BG)
        // Android 15/16 edge-to-edge: keep controls clear of the status/nav bars.
        setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
    }

    fun heading(context: Context, text: String, size: Float = 24f): TextView = TextView(context).apply {
        this.text = text
        setTextSize(size)
        setTextColor(TEXT)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, context.dp(9f), 0, context.dp(9f))
    }

    fun subtitle(context: Context, text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(MUTED)
        textSize = 14f
        setPadding(0, context.dp(5f), 0, context.dp(8f))
    }

    fun button(context: Context, label: String, danger: Boolean = false, action: () -> Unit): Button =
        Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(TEXT)
            setBackgroundColor(if (danger) 0xFF9E3645.toInt() else ACCENT)
            setOnClickListener { action() }
        }

    fun field(context: Context, hint: String, multiline: Boolean = false): EditText = EditText(context).apply {
        this.hint = hint
        setHintTextColor(MUTED)
        setTextColor(TEXT)
        textSize = 16f
        background = shape(CARD, OUTLINE, 9f)
        setPadding(context.dp(12f), context.dp(12f), context.dp(12f), context.dp(12f))
        inputType = if (multiline) android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        else android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        if (multiline) {
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP
        } else setSingleLine(true)
    }

    fun pad(context: Context, top: Int = 8): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { setMargins(0, context.dp(top.toFloat()), 0, 0) }

    fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun header(activity: Activity, titleText: String, back: () -> Unit = { activity.finish() }): LinearLayout =
        LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(activity.dp(12f), activity.dp(8f), activity.dp(12f), activity.dp(8f))
            setBackgroundColor(BG)
            val goBack = TextView(activity).apply {
                text = "‹"
                textSize = 34f
                setTextColor(TEXT)
                gravity = Gravity.CENTER
                setOnClickListener { back() }
            }
            addView(goBack, LinearLayout.LayoutParams(activity.dp(52f), activity.dp(48f)))
            addView(Ui.heading(activity, titleText, 20f))
        }
}
