package com.devassist.pro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/** Tüm ekranı kaplayan çizim katmanı: sınırlar, ızgara, cetvel, seçili öğe, renk örneği. */
class ToolLayerView(ctx: Context) : View(ctx) {

    private var mStart: PointF? = null
    private var mEnd: PointF? = null
    private val loc = IntArray(2)

    var mode: Mode = Mode.NONE
        set(v) {
            field = v
            mStart = null
            mEnd = null
            picked = null
            invalidate()
        }
    var nodes: List<UiNode> = emptyList()
    var selected: UiNode? = null
        set(v) {
            field = v
            invalidate()
        }
    var suppress = false
    var picked: Triple<Float, Float, Int>? = null

    var onPick: ((UiNode?) -> Unit)? = null
    var onColorTap: ((Float, Float) -> Unit)? = null

    private val d = ctx.resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = d
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11 * d
        typeface = Typeface.MONOSPACE
    }
    private val palette = intArrayOf(
        0xFFE53935.toInt(), 0xFF1E88E5.toInt(), 0xFF43A047.toInt(),
        0xFFFB8C00.toInt(), 0xFF8E24AA.toInt(), 0xFF00ACC1.toInt()
    )

    override fun onDraw(c: Canvas) {
        if (suppress || mode == Mode.NONE) return
        getLocationOnScreen(loc)
        c.save()
        c.translate(-loc[0].toFloat(), -loc[1].toFloat())
        when (mode) {
            Mode.BOUNDS -> drawBounds(c)
            Mode.GRID -> drawGrid(c)
            Mode.INSPECT, Mode.PEEK -> drawSelected(c)
            Mode.MEASURE -> drawMeasure(c)
            Mode.COLOR -> drawPicked(c)
            Mode.NONE -> {}
        }
        c.restore()
    }

    private fun drawBounds(c: Canvas) {
        stroke.strokeWidth = d
        for (n in nodes) {
            if (!n.visible || n.bounds.width() <= 0 || n.bounds.height() <= 0) continue
            stroke.color = palette[n.depth % palette.size]
            c.drawRect(n.bounds, stroke)
        }
    }

    private fun drawGrid(c: Canvas) {
        val step = 8 * d
        val left = loc[0].toFloat()
        val top = loc[1].toFloat()
        val right = left + width
        val bottom = top + height
        var i = 0
        var x = 0f
        stroke.strokeWidth = 1f
        while (x <= right) {
            if (x >= left) {
                stroke.color = if (i % 6 == 0) 0x66E53935 else 0x331E88E5
                c.drawLine(x, top, x, bottom, stroke)
            }
            x += step
            i++
        }
        i = 0
        var y = 0f
        while (y <= bottom) {
            if (y >= top) {
                stroke.color = if (i % 6 == 0) 0x66E53935 else 0x331E88E5
                c.drawLine(left, y, right, y, stroke)
            }
            y += step
            i++
        }
    }

    private fun drawSelected(c: Canvas) {
        val s = selected ?: return
        fill.color = 0x331E88E5
        c.drawRect(s.bounds, fill)
        stroke.color = 0xFF1E88E5.toInt()
        stroke.strokeWidth = 2 * d
        c.drawRect(s.bounds, stroke)

        val p = nodes.getOrNull(s.parent)
        if (p != null) {
            stroke.color = 0xFFE53935.toInt()
            stroke.strokeWidth = d
            val cx = s.bounds.centerX().toFloat()
            val cy = s.bounds.centerY().toFloat()
            dim(c, p.bounds.left.toFloat(), cy, s.bounds.left.toFloat(), cy, s.bounds.left - p.bounds.left)
            dim(c, s.bounds.right.toFloat(), cy, p.bounds.right.toFloat(), cy, p.bounds.right - s.bounds.right)
            dim(c, cx, p.bounds.top.toFloat(), cx, s.bounds.top.toFloat(), s.bounds.top - p.bounds.top)
            dim(c, cx, s.bounds.bottom.toFloat(), cx, p.bounds.bottom.toFloat(), p.bounds.bottom - s.bounds.bottom)
        }

        val tag = "${s.shortClass}${s.shortId?.let { " #$it" } ?: " (ID yok)"}  ${fmt(s.bounds.width() / d)}×${fmt(s.bounds.height() / d)}dp"
        val ty = if (s.bounds.top > 40 * d) s.bounds.top - 8 * d else s.bounds.bottom + 22 * d
        label(c, tag, s.bounds.left.toFloat(), ty, 0xFF1E88E5.toInt())
    }

    private fun dim(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, px: Int) {
        if (px <= 0) return
        c.drawLine(x1, y1, x2, y2, stroke)
        label(c, fmt(px / d), (x1 + x2) / 2f, (y1 + y2) / 2f, 0xFFE53935.toInt())
    }

    private fun drawMeasure(c: Canvas) {
        val a = mStart ?: return
        val b = mEnd ?: return
        stroke.color = 0xFFFB8C00.toInt()
        stroke.strokeWidth = 2 * d
        fill.color = 0x22FB8C00
        val r = RectF(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
        c.drawRect(r, fill)
        c.drawRect(r, stroke)
        c.drawLine(a.x, a.y, b.x, b.y, stroke)
        val w = abs(b.x - a.x)
        val h = abs(b.y - a.y)
        val dist = Math.hypot(w.toDouble(), h.toDouble()).toFloat()
        label(
            c,
            "${fmt(w / d)}×${fmt(h / d)}dp  (↗ ${fmt(dist / d)}dp)",
            r.left, r.top - 8 * d, 0xFFFB8C00.toInt()
        )
        label(c, "${w.toInt()}×${h.toInt()}px", r.left, r.bottom + 22 * d, 0xFF424242.toInt())
    }

    private fun drawPicked(c: Canvas) {
        val p = picked ?: return
        fill.color = p.third
        c.drawCircle(p.first, p.second, 22 * d, fill)
        stroke.color = Color.WHITE
        stroke.strokeWidth = 3 * d
        c.drawCircle(p.first, p.second, 22 * d, stroke)
        stroke.color = Color.BLACK
        stroke.strokeWidth = d
        c.drawCircle(p.first, p.second, 25 * d, stroke)
        val hex = String.format("#%06X", p.third and 0xFFFFFF)
        val rgb = "rgb(${Color.red(p.third)}, ${Color.green(p.third)}, ${Color.blue(p.third)})"
        label(c, "$hex  $rgb", p.first - 60 * d, p.second - 34 * d, 0xFF212121.toInt())
    }

    private fun label(c: Canvas, text: String, x: Float, y: Float, bg: Int) {
        val w = txt.measureText(text)
        val pad = 4 * d
        val left = x.coerceIn(loc[0] + 2f, maxOf(loc[0] + 2f, loc[0] + width - w - 2 * pad - 2f))
        val rect = RectF(left, y - txt.textSize - pad, left + w + 2 * pad, y + pad)
        fill.color = bg
        c.drawRoundRect(rect, 4 * d, 4 * d, fill)
        c.drawText(text, left + pad, y - 2f, txt)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (mode) {
            Mode.INSPECT -> {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        selected = TreeReader.hit(nodes, e.rawX.toInt(), e.rawY.toInt())
                    MotionEvent.ACTION_UP -> onPick?.invoke(selected)
                }
                return true
            }
            Mode.MEASURE -> {
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        mStart = PointF(e.rawX, e.rawY)
                        mEnd = PointF(e.rawX, e.rawY)
                    }
                    MotionEvent.ACTION_MOVE -> mEnd = PointF(e.rawX, e.rawY)
                }
                invalidate()
                return true
            }
            Mode.COLOR -> {
                if (e.actionMasked == MotionEvent.ACTION_UP) onColorTap?.invoke(e.rawX, e.rawY)
                return true
            }
            else -> return false
        }
    }
}
