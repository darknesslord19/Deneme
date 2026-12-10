package com.devassist.pro

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val bg = 0xFFF3F5F9.toInt()
    private val ink = 0xFF1B1F2A.toInt()
    private val muted = 0xFF6B7385.toInt()
    private val accent = 0xFF1565C0.toInt()
    private val ok = 0xFF2E7D32.toInt()
    private val bad = 0xFFC62828.toInt()

    private lateinit var statusDot: View
    private lateinit var statusTitle: TextView
    private lateinit var statusSub: TextView
    private lateinit var enableBtn: View
    private lateinit var bubbleRow: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16), dpi(16), dpi(16), dpi(28))
        }

        root.addView(hero())
        root.addView(statusCard())
        root.addView(stepsCard())
        root.addView(toolsCard())
        root.addView(logsCard())
        root.addView(footer())

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            isVerticalScrollBarEnabled = false
            addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    // ------------------------------------------------------------------ bölümler

    private fun hero(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(20), dpi(24), dpi(20), dpi(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0D47A1.toInt(), 0xFF1E88E5.toInt())
            ).apply { cornerRadius = dpf(24f) }
        }
        val tile = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            background = roundBg(0x33FFFFFF, 18f)
        }
        tile.addView(iconView(R.drawable.ic_code, Color.WHITE), LinearLayout.LayoutParams(dpi(30), dpi(30)))
        box.addView(tile, LinearLayout.LayoutParams(dpi(56), dpi(56)))

        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(16), 0, 0, 0)
        }
        texts.addView(label("Developer Assistant Pro", 21f, Color.WHITE, true))
        texts.addView(label("Android arayüz inceleme aracı", 13f, 0xCCFFFFFF.toInt(), false))
        box.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return box
    }

    private fun statusCard(): View {
        val c = card()
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        statusDot = View(this)
        top.addView(statusDot, LinearLayout.LayoutParams(dpi(12), dpi(12)).apply { rightMargin = dpi(12) })
        val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        statusTitle = label("", 17f, ink, true)
        statusSub = label("", 13f, muted, false)
        t.addView(statusTitle)
        t.addView(statusSub)
        top.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        c.addView(top)

        enableBtn = button("Erişilebilirliği etkinleştir", R.drawable.ic_accessibility, true) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        c.addView(enableBtn, lpTop(16))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val show = button("Baloncuğu göster", R.drawable.ic_visibility, true) {
            val s = InspectorService.instance
            if (s == null) toast("Önce servisi açın") else s.showBubble()
        }
        val hide = button("Gizle", R.drawable.ic_hide, false) {
            InspectorService.instance?.hideBubble()
        }
        row.addView(show, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f))
        row.addView(
            hide,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dpi(10) }
        )
        bubbleRow = row
        c.addView(row, lpTop(16))
        return c
    }

    private fun stepsCard(): View {
        val c = card()
        c.addView(title("Kurulum"))
        val steps = listOf(
            "Erişilebilirlik ayarlarını açın.",
            "“Developer Assistant Pro” servisini etkinleştirin.",
            "Yüzen ikon belirir: sürükleyin, dokunup menüyü açın."
        )
        steps.forEachIndexed { i, s ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dpi(8), 0, dpi(2))
            }
            val n = TextView(this).apply {
                text = "${i + 1}"
                gravity = Gravity.CENTER
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = roundBg(accent, 14f)
            }
            r.addView(n, LinearLayout.LayoutParams(dpi(28), dpi(28)))
            r.addView(
                label(s, 14f, ink, false).apply { setPadding(dpi(12), 0, 0, 0) },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            c.addView(r)
        }
        val note = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dpi(12), dpi(10), dpi(12), dpi(10))
            background = roundBg(0xFFEAF2FD.toInt(), 12f)
        }
        note.addView(
            iconView(R.drawable.ic_info, accent),
            LinearLayout.LayoutParams(dpi(18), dpi(18)).apply { topMargin = dpi(2) }
        )
        note.addView(
            label(
                "Android 13+ ve servis gri ise: Ayarlar → Uygulamalar → bu uygulama → ⋮ → " +
                    "“Kısıtlı ayarlara izin ver”.",
                12.5f, 0xFF27406B.toInt(), false
            ).apply { setPadding(dpi(10), 0, 0, 0) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        c.addView(note, lpTop(14))
        return c
    }

    private fun toolsCard(): View {
        val c = card()
        c.addView(title("Araçlar"))
        val tools = listOf(
            Triple(R.drawable.ic_inspect, "İncele", "Sınıf, ID, metin, boyut, boşluk, yazı boyutu"),
            Triple(R.drawable.ic_bounds, "Yerleşim sınırları", "Tüm öğelerin çerçevelerini göster"),
            Triple(R.drawable.ic_ruler, "Cetvel", "Sürükleyerek dp / px ölç"),
            Triple(R.drawable.ic_grid, "Izgara", "8dp hizalama ızgarası"),
            Triple(R.drawable.ic_color, "Renk seçici", "Pikselin HEX / RGB değeri (Android 11+)"),
            Triple(R.drawable.ic_tree, "Görünüm ağacı", "Tüm hiyerarşi, öğeye dokunup ayrıntı"),
            Triple(R.drawable.ic_info, "Uygulama bilgisi", "Sürüm, target SDK, aktif activity"),
            Triple(R.drawable.ic_speed, "Sistem / ağ izleme", "RAM, pil, ısı, uygulama trafiği"),
            Triple(R.drawable.ic_terminal, "Logcat", "Seviye filtreli canlı log"),
            Triple(R.drawable.ic_share, "Rapor", "Ağaç ve bilgileri metin olarak paylaş")
        )
        tools.forEach { (ic, name, desc) ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dpi(9), 0, dpi(9))
            }
            val tile = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                background = roundBg(0xFFE8F0FB.toInt(), 12f)
            }
            tile.addView(iconView(ic, accent), LinearLayout.LayoutParams(dpi(20), dpi(20)))
            r.addView(tile, LinearLayout.LayoutParams(dpi(40), dpi(40)))
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dpi(14), 0, 0, 0)
            }
            t.addView(label(name, 14.5f, ink, true))
            t.addView(label(desc, 12.5f, muted, false))
            r.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            c.addView(r)
        }
        c.addView(
            label(
                "Compose, Flutter ve oyun motorlarında bir öğenin ID'si yoksa uygulama onu " +
                    "erişilebilirliğe açmamıştır. Böyle öğelerde en yakın üst ID gösterilir.",
                12f, muted, false
            ),
            lpTop(10)
        )
        return c
    }

    private fun logsCard(): View {
        val c = card()
        c.addView(title("Tüm logcat için"))
        c.addView(label("Bilgisayardan bir kez çalıştırın, sonra servisi kapatıp açın:", 12.5f, muted, false))
        val cmd = "adb shell pm grant com.devassist.pro android.permission.READ_LOGS"
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(14), dpi(10), dpi(6), dpi(10))
            background = roundBg(0xFF1E2430.toInt(), 12f)
        }
        box.addView(
            TextView(this).apply {
                text = cmd
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                setTextColor(0xFFB9E6C9.toInt())
                setTextIsSelectable(true)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        box.addView(
            iconView(R.drawable.ic_copy, 0xFF9FB3C8.toInt()).apply {
                setPadding(dpi(10), dpi(10), dpi(10), dpi(10))
                contentDescription = "Kopyala"
                setOnClickListener {
                    copyToClipboard("adb", cmd)
                    toast("Kopyalandı")
                }
            },
            LinearLayout.LayoutParams(dpi(40), dpi(40))
        )
        c.addView(box, lpTop(10))
        return c
    }

    private fun footer(): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(6), dpi(18), dpi(6), 0)
        }
        r.addView(iconView(R.drawable.ic_shield, muted), LinearLayout.LayoutParams(dpi(18), dpi(18)))
        r.addView(
            label(
                "Ekran verisi yalnızca bir araca dokunduğunuzda, cihaz üzerinde işlenir. İnternet izni yoktur.",
                12f, muted, false
            ).apply { setPadding(dpi(10), 0, 0, 0) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        return r
    }

    // ------------------------------------------------------------------ durum

    private fun refreshStatus() {
        val on = InspectorService.instance != null
        val color = if (on) ok else bad
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        statusTitle.text = if (on) "Servis çalışıyor" else "Servis kapalı"
        statusTitle.setTextColor(color)
        statusSub.text =
            if (on) "Yüzen ikon ekranda görünür." else "Başlamak için erişilebilirliği etkinleştirin."
        enableBtn.visibility = if (on) View.GONE else View.VISIBLE
        bubbleRow.visibility = if (on) View.VISIBLE else View.GONE
    }

    // ------------------------------------------------------------------ yardımcılar

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(Color.WHITE, 20f)
        elevation = dpf(2f)
        setPadding(dpi(18), dpi(16), dpi(18), dpi(16))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dpi(14) }
    }

    private fun lpTop(dp: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dpi(dp) }

    private fun title(s: String) = label(s, 16f, ink, true).apply { setPadding(0, 0, 0, dpi(4)) }

    private fun label(s: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun button(text: String, icon: Int, filled: Boolean, onClick: () -> Unit): LinearLayout {
        val fg = if (filled) Color.WHITE else accent
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dpi(14), dpi(13), dpi(14), dpi(13))
            background = if (filled) roundBg(accent, 14f) else GradientDrawable().apply {
                cornerRadius = dpf(14f)
                setColor(0xFFEAF2FD.toInt())
            }
            isClickable = true
            setOnClickListener { onClick() }
            addView(iconView(icon, fg), LinearLayout.LayoutParams(dpi(20), dpi(20)))
            addView(TextView(this@MainActivity).apply {
                this.text = text
                textSize = 14.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(fg)
                setPadding(dpi(10), 0, 0, 0)
            })
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
