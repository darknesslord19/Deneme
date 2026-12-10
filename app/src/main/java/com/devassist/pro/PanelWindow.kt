package com.devassist.pro

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView

/** Ekranın altında açılan bilgi paneli (metin, hiyerarşi listesi, canlı izleme). */
class PanelWindow(private val ctx: Context, private val wm: WindowManager) {

    private val h = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var tick: Runnable? = null
    var onClose: (() -> Unit)? = null

    val isShowing: Boolean get() = root != null

    fun close() {
        dismiss()
        onClose?.invoke()
    }

    private fun dismiss() {
        tick?.let { h.removeCallbacks(it) }
        tick = null
        root?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        root = null
    }

    private fun frame(
        title: String,
        extras: List<Pair<String, () -> Unit>>,
        copy: (() -> String)?,
        content: View
    ): LinearLayout {
        val r = ctx.dpf(16f)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(0xF2181818.toInt())
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dpi(14), ctx.dpi(4), ctx.dpi(4), ctx.dpi(4))
        }
        head.addView(
            TextView(ctx).apply {
                text = title
                setTextColor(Color.WHITE)
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        fun btn(label: String, action: () -> Unit) = TextView(ctx).apply {
            text = label
            setTextColor(0xFF80CBC4.toInt())
            textSize = 13f
            setPadding(ctx.dpi(10), ctx.dpi(10), ctx.dpi(10), ctx.dpi(10))
            setOnClickListener { action() }
        }
        extras.forEach { head.addView(btn(it.first, it.second)) }
        if (copy != null) {
            head.addView(btn("Kopyala") {
                ctx.copyToClipboard("rapor", copy())
                android.widget.Toast.makeText(ctx, "Kopyalandı", android.widget.Toast.LENGTH_SHORT).show()
            })
        }
        head.addView(btn("✕") { close() })

        box.addView(head)
        box.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return box
    }

    private fun present(v: View, heightFraction: Float) {
        dismiss()
        val hpx = (ctx.resources.displayMetrics.heightPixels * heightFraction).toInt()
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            hpx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        wm.addView(v, lp)
        root = v
    }

    fun showText(
        title: String,
        provider: () -> String,
        periodMs: Long = 0L,
        heightFraction: Float = 0.5f,
        autoScroll: Boolean = false,
        extras: List<Pair<String, () -> Unit>> = emptyList()
    ) {
        val tv = TextView(ctx).apply {
            setTextColor(0xFFE0E0E0.toInt())
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setPadding(ctx.dpi(12), ctx.dpi(4), ctx.dpi(12), ctx.dpi(12))
        }
        val sv = ScrollView(ctx).apply { addView(tv) }

        fun update() {
            val child = sv.getChildAt(0)
            val atBottom = child.bottom - (sv.height + sv.scrollY) < ctx.dpi(40)
            tv.text = provider()
            if (autoScroll && atBottom) sv.post { sv.fullScroll(View.FOCUS_DOWN) }
        }
        update()
        present(frame(title, extras, provider, sv), heightFraction)

        if (periodMs > 0) {
            val r = object : Runnable {
                override fun run() {
                    if (root == null) return
                    update()
                    h.postDelayed(this, periodMs)
                }
            }
            tick = r
            h.postDelayed(r, periodMs)
        }
    }

    fun showHierarchy(
        title: String,
        nodes: List<UiNode>,
        onClick: (UiNode) -> Unit,
        dump: () -> String
    ) {
        val lv = ListView(ctx).apply {
            divider = null
            adapter = object : BaseAdapter() {
                override fun getCount() = nodes.size
                override fun getItem(position: Int): Any = nodes[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                    val tv = (convertView as? TextView) ?: TextView(ctx).apply {
                        textSize = 11f
                        typeface = Typeface.MONOSPACE
                    }
                    val n = nodes[position]
                    tv.setPadding(
                        ctx.dpi(8 + minOf(n.depth, 20) * 8), ctx.dpi(5), ctx.dpi(8), ctx.dpi(5)
                    )
                    tv.setTextColor(if (n.clickable) 0xFF80DEEA.toInt() else 0xFFE0E0E0.toInt())
                    tv.text = NodeFormat.line(ctx, n)
                    return tv
                }
            }
            setOnItemClickListener { _, _, pos, _ -> onClick(nodes[pos]) }
        }
        present(frame(title, emptyList(), dump, lv), 0.55f)
    }
}
