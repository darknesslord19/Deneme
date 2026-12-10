package com.devassist.pro

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.drawable.GradientDrawable
import java.util.Locale

enum class Mode { NONE, INSPECT, BOUNDS, MEASURE, GRID, COLOR, PEEK }

fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun Context.dpi(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun fmt(v: Float): String =
    if (v == v.toInt().toFloat()) v.toInt().toString()
    else String.format(Locale.US, "%.1f", v)

fun Context.roundBg(color: Int, radiusDp: Float): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = dpf(radiusDp)
    }

fun Context.copyToClipboard(label: String, text: String) {
    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ---- Renkler ve ikon yardımcıları ----
val ACCENT_LIGHT: Int = 0xFF64B5F6.toInt()
val TEXT_PRIMARY: Int = 0xFFECEFF1.toInt()
val TEXT_MUTED: Int = 0xFF90A4AE.toInt()

fun Context.iconView(res: Int, color: Int): android.widget.ImageView =
    android.widget.ImageView(this).apply {
        setImageResource(res)
        setColorFilter(color)
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
    }
