package com.devassist.pro

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InspectorService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: InspectorService? = null
    }

    private lateinit var wm: WindowManager
    private lateinit var panel: PanelWindow
    private lateinit var perf: PerfMonitor
    private val main = Handler(Looper.getMainLooper())
    private val logcat = LogcatReader()
    private val prefs by lazy { getSharedPreferences("prefs", MODE_PRIVATE) }

    private var layer: ToolLayerView? = null
    private var bubble: BubbleView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var menu: View? = null

    private var mode = Mode.NONE
    private var nodes: List<UiNode> = emptyList()
    private var curPkg = ""
    private var curCls = ""
    private var refreshJob: Runnable? = null

    // ---------------------------------------------------------------- yaşam döngüsü

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        panel = PanelWindow(this, wm)
        panel.onClose = { logcat.stop() }
        perf = PerfMonitor(this)
        addLayer()
        if (prefs.getBoolean("bubble", true)) showBubble()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        instance = null
        logcat.stop()
        closeMenu()
        if (this::panel.isInitialized) panel.close()
        bubble?.let { safeRemove(it) }
        bubble = null
        layer?.let { safeRemove(it) }
        layer = null
    }

    private fun safeRemove(v: View) {
        try {
            wm.removeView(v)
        } catch (_: Exception) {
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        e ?: return
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val p = e.packageName?.toString() ?: return
        val c = e.className?.toString() ?: ""
        if (p == "com.android.systemui") return
        if (p == packageName && c != MainActivity::class.java.name) return
        curPkg = p
        curCls = c
        if (mode == Mode.BOUNDS || mode == Mode.INSPECT) {
            refreshJob?.let { main.removeCallbacks(it) }
            val job = Runnable { refreshNodes() }
            refreshJob = job
            main.postDelayed(job, 500)
        }
    }

    // ---------------------------------------------------------------- baloncuk ve menü

    fun showBubble() {
        prefs.edit().putBoolean("bubble", true).apply()
        if (bubble != null || !this::wm.isInitialized) return
        val size = dpi(48)
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("bx", dpi(8))
        lp.y = prefs.getInt("by", dpi(220))
        val b = BubbleView(this, wm, lp, { toggleMenu() }, {
            prefs.edit().putInt("bx", lp.x).putInt("by", lp.y).apply()
            closeMenu()
        })
        b.active = mode != Mode.NONE && mode != Mode.PEEK
        bubbleLp = lp
        bubble = b
        wm.addView(b, lp)
    }

    fun hideBubble() {
        prefs.edit().putBoolean("bubble", false).apply()
        closeMenu()
        bubble?.let { safeRemove(it) }
        bubble = null
    }

    private fun toggleMenu() {
        if (menu != null) closeMenu() else openMenu()
    }

    private fun closeMenu() {
        menu?.let { safeRemove(it) }
        menu = null
    }

    private fun openMenu() {
        val blp = bubbleLp ?: return
        fun m(label: String, md: Mode) = (if (mode == md) "✓ " else "") + label to { setMode(md) }
        val items: List<Pair<String, () -> Unit>> = listOf(
            m("🎯  İncele (öğe seç)", Mode.INSPECT),
            m("▦  Yerleşim sınırları", Mode.BOUNDS),
            m("📏  Cetvel (ölç)", Mode.MEASURE),
            m("#  Izgara (8dp)", Mode.GRID),
            m("🎨  Renk seçici", Mode.COLOR),
            "🌳  Görünüm ağacı" to { showHierarchy() },
            "ℹ  Uygulama bilgisi" to { showAppInfo() },
            "⚡  Sistem / ağ izleme" to { showPerf() },
            "📜  Logcat" to { showLogcat() },
            "📤  Rapor paylaş" to { shareReport() },
            "⟳  Yenile" to { refreshNodes(); toast("Yenilendi") },
            "✕  Baloncuğu gizle" to { hideBubble() },
            "⏻  Servisi kapat" to { disableSelf() }
        )

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(0xF2212121.toInt(), 14f)
            setPadding(0, dpi(6), 0, dpi(6))
        }
        for ((label, action) in items) {
            box.addView(TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(dpi(16), dpi(11), dpi(16), dpi(11))
                setOnClickListener {
                    closeMenu()
                    action()
                }
            })
        }

        val dm = resources.displayMetrics
        val w = dpi(220)
        box.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val maxH = (dm.heightPixels * 0.85f).toInt()
        val h = minOf(box.measuredHeight, maxH)
        val bs = dpi(48)
        val x = if (blp.x + bs / 2 > dm.widthPixels / 2) blp.x - w - dpi(6) else blp.x + bs + dpi(6)
        val y = blp.y.coerceIn(0, maxOf(0, dm.heightPixels - h - dpi(8)))

        val sv = ScrollView(this).apply { addView(box) }
        val lp = WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = x.coerceAtLeast(0)
        lp.y = y
        wm.addView(sv, lp)
        menu = sv
    }

    // ---------------------------------------------------------------- katman ve modlar

    private fun addLayer() {
        val l = ToolLayerView(this)
        l.onPick = { n -> if (n != null) showNodeInfo(n) }
        l.onColorTap = { x, y -> pickColor(x, y) }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(l, lp)
        layer = l
    }

    private fun setTouchable(t: Boolean) {
        val l = layer ?: return
        val lp = l.layoutParams as WindowManager.LayoutParams
        lp.flags = if (t) lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        wm.updateViewLayout(l, lp)
    }

    private fun applyMode(m: Mode) {
        mode = m
        val l = layer ?: return
        l.mode = m
        l.selected = null
        setTouchable(m == Mode.INSPECT || m == Mode.MEASURE || m == Mode.COLOR)
        bubble?.active = m != Mode.NONE && m != Mode.PEEK
    }

    private fun setMode(m: Mode) {
        val next = if (m == mode) Mode.NONE else m
        if (next == Mode.INSPECT || next == Mode.BOUNDS) refreshNodes()
        applyMode(next)
        when (next) {
            Mode.INSPECT -> toast("Bir öğeye dokunun / sürükleyin")
            Mode.MEASURE -> toast("Parmağınızı sürükleyerek ölçün")
            Mode.COLOR -> toast("Renk almak için dokunun")
            else -> {}
        }
    }

    private fun targetRoot(): AccessibilityNodeInfo? {
        return try {
            val apps = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            val pick = apps.firstOrNull { it.isActive } ?: apps.maxByOrNull { it.layer }
            pick?.root ?: rootInActiveWindow
        } catch (_: Exception) {
            rootInActiveWindow
        }
    }

    private fun refreshNodes() {
        val root = targetRoot()
        nodes = if (root != null) TreeReader.read(root) else emptyList()
        root?.packageName?.toString()?.let { if (it != "com.android.systemui") curPkg = it }
        layer?.nodes = nodes
        layer?.invalidate()
    }

    // ---------------------------------------------------------------- paneller

    private fun showNodeInfo(n: UiNode) {
        n.loadTextSize()
        val text = NodeFormat.info(this, n, nodes)
        panel.showText(
            title = "${n.shortClass}${n.shortId?.let { " #$it" } ?: ""}",
            provider = { text },
            heightFraction = 0.38f,
            extras = listOf(
                "↑ Üst" to {
                    val par = nodes.getOrNull(n.parent)
                    if (par != null) {
                        layer?.selected = par
                        showNodeInfo(par)
                    }
                    Unit
                },
                "ID" to {
                    copyToClipboard("id", n.id ?: n.cls)
                    toast("Kopyalandı")
                },
                "Ağaç" to { showHierarchy() }
            )
        )
    }

    private fun showHierarchy() {
        refreshNodes()
        if (nodes.isEmpty()) {
            toast("Ekran okunamadı. Erişilebilirlik izni açık mı?")
            return
        }
        panel.showHierarchy(
            title = "Görünüm ağacı (${nodes.size})",
            nodes = nodes,
            onClick = { n ->
                if (mode == Mode.NONE) applyMode(Mode.PEEK)
                layer?.selected = n
                showNodeInfo(n)
            },
            dump = { NodeFormat.dump(this, nodes) }
        )
    }

    private fun showAppInfo() {
        refreshNodes()
        panel.showText(
            title = "Uygulama bilgisi",
            provider = { AppInfo.describe(this, curPkg, curCls) + "\n" + AppInfo.device() },
            heightFraction = 0.45f
        )
    }

    private fun showPerf() {
        panel.showText(
            title = "Sistem / ağ izleme",
            provider = { "Hedef: ${curPkg.ifEmpty { "-" }}\n\n" + perf.text(curPkg) },
            periodMs = 1000L,
            heightFraction = 0.5f
        )
    }

    private fun showLogcat() {
        logcat.start()
        panel.showText(
            title = "Logcat",
            provider = { logcat.text() },
            periodMs = 1000L,
            heightFraction = 0.55f,
            autoScroll = true,
            extras = listOf("Seviye" to { logcat.cycleLevel(); toast("Seviye ≥ ${logcat.minLevel}") })
        )
    }

    // ---------------------------------------------------------------- renk seçici

    private fun pickColor(x: Float, y: Float) {
        if (Build.VERSION.SDK_INT < 30) {
            toast("Renk seçici Android 11+ gerektirir")
            return
        }
        val l = layer ?: return
        l.suppress = true
        l.invalidate()
        main.postDelayed({
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        try {
                            val hb = result.hardwareBuffer
                            val hw = Bitmap.wrapHardwareBuffer(hb, result.colorSpace)
                            val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                            hb.close()
                            if (bmp != null) {
                                val px = bmp.getPixel(
                                    x.toInt().coerceIn(0, bmp.width - 1),
                                    y.toInt().coerceIn(0, bmp.height - 1)
                                )
                                l.picked = Triple(x, y, px)
                                val hex = String.format("#%06X", px and 0xFFFFFF)
                                copyToClipboard("renk", hex)
                                toast("$hex kopyalandı")
                            }
                        } catch (e: Exception) {
                            toast("Renk okunamadı")
                        }
                        l.suppress = false
                        l.invalidate()
                    }

                    override fun onFailure(errorCode: Int) {
                        l.suppress = false
                        l.invalidate()
                        toast("Ekran görüntüsü alınamadı (kod $errorCode). 1 sn bekleyip tekrar deneyin.")
                    }
                }
            )
        }, 150)
    }

    // ---------------------------------------------------------------- rapor

    private fun shareReport() {
        refreshNodes()
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val sb = StringBuilder()
        sb.appendLine("Developer Assistant Pro raporu — ${df.format(Date())}")
        sb.appendLine()
        sb.append(AppInfo.describe(this, curPkg, curCls))
        sb.append(AppInfo.device())
        sb.appendLine()
        sb.appendLine("--- Görünüm ağacı (ilk 400 öğe) ---")
        sb.append(NodeFormat.dump(this, nodes, 400))
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "UI raporu: $curPkg")
            putExtra(Intent.EXTRA_TEXT, sb.toString().take(90_000))
        }
        val chooser = Intent.createChooser(i, "Raporu paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(chooser)
        } catch (_: Exception) {
            toast("Paylaşım açılamadı")
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
