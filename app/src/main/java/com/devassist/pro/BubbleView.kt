package com.devassist.pro

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import kotlin.math.abs

/** Sürüklenebilir yüzen ikon. Dokununca menü açar. */
class BubbleView(
    ctx: Context,
    private val wm: WindowManager,
    private val lp: WindowManager.LayoutParams,
    private val onTap: () -> Unit,
    private val onMoved: () -> Unit
) : View(ctx) {

    var active = false
        set(v) {
            field = v
            invalidate()
        }

    private val d = ctx.resources.displayMetrics.density
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFFFFFFF.toInt()
        strokeWidth = 1.5f * d
        alpha = 200
    }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33000000 }
    private val icon = ctx.getDrawable(R.drawable.ic_code)?.mutate()?.apply { setTint(0xFFFFFFFF.toInt()) }

    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false

    override fun onDraw(c: Canvas) {
        bg.color = if (active) 0xF0E65100.toInt() else 0xF01565C0.toInt()
        val r = width / 2f
        c.drawCircle(r, r + d, r - 2 * d, glow)
        c.drawCircle(r, r, r - 2 * d, bg)
        c.drawCircle(r, r, r - 2 * d, ring)
        val sz = (width * 0.52f).toInt()
        val l = (width - sz) / 2
        icon?.setBounds(l, l, l + sz, l + sz)
        icon?.draw(c)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                startX = lp.x
                startY = lp.y
                moved = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = e.rawX - downX
                val dy = e.rawY - downY
                if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                if (moved) {
                    lp.x = startX + dx.toInt()
                    lp.y = startY + dy.toInt()
                    try {
                        wm.updateViewLayout(this, lp)
                    } catch (_: Exception) {
                    }
                }
            }
            MotionEvent.ACTION_UP -> if (moved) onMoved() else onTap()
        }
        return true
    }
}
