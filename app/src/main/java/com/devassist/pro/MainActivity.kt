package com.devassist.pro

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = dpi(20)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad + dpi(16), pad, pad)
        }

        fun text(s: String, size: Float = 14f, bold: Boolean = false, color: Int = 0xFF212121.toInt()) =
            TextView(this).apply {
                text = s
                textSize = size
                setTextColor(color)
                if (bold) typeface = Typeface.DEFAULT_BOLD
                setPadding(0, dpi(6), 0, dpi(6))
            }

        fun button(label: String, onClick: () -> Unit) = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }

        root.addView(text("Developer Assistant Pro", 24f, true))
        status = text("", 15f, true)
        root.addView(status)

        root.addView(
            text(
                "Kurulum\n" +
                    "1) Aşağıdaki düğmeyle Erişilebilirlik ayarlarını açın.\n" +
                    "2) “Developer Assistant Pro” servisini açın.\n" +
                    "3) Yüzen </> ikonu belirir. Sürükleyin, dokunup menüyü açın.\n\n" +
                    "Android 13+ : Servis gri ise Ayarlar → Uygulamalar → bu uygulama → ⋮ → " +
                    "“Kısıtlı ayarlara izin ver”, sonra tekrar deneyin."
            )
        )
        root.addView(button("Erişilebilirlik ayarlarını aç") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("Baloncuğu göster") {
            val s = InspectorService.instance
            if (s == null) toast("Önce servisi açın") else s.showBubble()
        })
        root.addView(button("Baloncuğu gizle") {
            InspectorService.instance?.hideBubble()
        })

        root.addView(
            text(
                "Araçlar\n" +
                    "• İncele: dokunduğunuz öğenin sınıf, ID, metin, boyut (dp/px), üst öğeye göre boşluk, yazı boyutu\n" +
                    "• Yerleşim sınırları: tüm öğelerin çerçeveleri\n" +
                    "• Cetvel: sürükleyerek dp ölçümü\n" +
                    "• Izgara: 8dp ızgara\n" +
                    "• Renk seçici: dokunduğunuz pikselin HEX/RGB değeri (Android 11+)\n" +
                    "• Görünüm ağacı: tüm hiyerarşi, öğeye dokunarak ayrıntı\n" +
                    "• Uygulama bilgisi: sürüm, target SDK, activity\n" +
                    "• Sistem/ağ izleme: RAM, pil, ısı, uygulama ağ trafiği\n" +
                    "• Logcat: seviye filtreli canlı log\n" +
                    "• Rapor: metin olarak paylaş\n\n" +
                    "Compose, Flutter ve oyun motorlarında ağaç, uygulamanın erişilebilirlik " +
                    "bilgisini ne kadar verdiğine bağlıdır.",
                13f
            )
        )
        root.addView(
            text(
                "Tüm logcat için (bir kez, bilgisayardan):\n" +
                    "adb shell pm grant com.devassist.pro android.permission.READ_LOGS",
                12f, false, 0xFF1565C0.toInt()
            ).apply { setTextIsSelectable(true) }
        )
        root.addView(
            text(
                "Gizlilik: Ekran verisi yalnızca siz bir araca dokunduğunuzda, cihaz üzerinde işlenir. " +
                    "İnternet izni yoktur.",
                12f, false, Color.GRAY
            )
        )

        setContentView(ScrollView(this).apply {
            addView(root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
    }

    override fun onResume() {
        super.onResume()
        val on = InspectorService.instance != null
        status.text = if (on) "● Servis açık" else "○ Servis kapalı"
        status.setTextColor(if (on) 0xFF2E7D32.toInt() else 0xFFC62828.toInt())
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
