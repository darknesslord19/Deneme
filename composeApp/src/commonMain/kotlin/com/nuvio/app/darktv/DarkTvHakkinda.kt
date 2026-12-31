package com.nuvio.app.darktv

import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nuvio.app.features.settings.MemberBrandWordmark
import kotlinx.coroutines.delay

private const val TELEGRAM = "https://t.me/darknes_lord"
private val VURGU = Color(0xFFF2663B)

/** Hakkında sayfasının başındaki geliştirici ve iletişim kartı. */
@Composable
internal fun DarkTvGelistiriciKarti() {
    val baglanti = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF8F2F24), Color(0xFF2A1622))))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MemberBrandWordmark(height = 40.dp)
            Spacer(Modifier.height(10.dp))
            Text("Darknes Lord", style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold)
            Text("Yazılım Geliştirme", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f))
            Spacer(Modifier.height(10.dp))
            Text(
                "Fikirden ekrana: mobil ve TV uygulamaları, sade arayüzler ve uzaktan yönetim panelleri.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2AA5E0), Color(0xFF155A9E))))
                .clickable { baglanti.openUri(TELEGRAM) }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Telegram'dan ulaş", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text("t.me/darknes_lord", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
            }
            Text("↗", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    }
}

private val METINLER = listOf(
    "Darknes Lord" to "Yazılım Geliştirme",
    "Biz kimiz?" to "İzlemeyi ve dinlemeyi tek çatı altında toplamak isteyen bağımsız bir geliştirme ekibiyiz.",
    "Ne yapıyoruz?" to "Telefon ve TV için uygulamalar, sade arayüzler ve uzaktan yönetim panelleri geliştiriyoruz.",
    "Tasarım anlayışımız" to "Karanlık, şık ve sade. Aradığın şey bir iki dokunuş uzağında olsun.",
    "Sürekli gelişim" to "Her güncellemede daha hızlı, daha kullanışlı ve daha güzel bir deneyim için çalışıyoruz.",
    "Senin fikrin" to "Bir önerin mi var? Telegram'dan yaz: t.me/darknes_lord",
    "İyi seyirler" to "Darknes Lord",
)

/** İki saniye sonra yukarı doğru kayan tanıtım yazısı; dokununca durur. */
@Composable
internal fun DarkTvBizKimiz() {
    val kaydirma = rememberScrollState()
    var durdu by remember { mutableStateOf(false) }
    LaunchedEffect(durdu) {
        if (durdu) return@LaunchedEffect
        delay(2_000)
        var onceki = withFrameNanos { it }
        var artan = 0f
        while (true) {
            val simdi = withFrameNanos { it }
            // Saniyede 70 piksel: rahat okunur hız
            artan += (simdi - onceki) / 1_000_000_000f * 70f
            onceki = simdi
            val adim = artan.toInt()
            if (adim > 0) {
                artan -= adim
                kaydirma.scrollTo(kaydirma.value + adim)
            }
            if (kaydirma.maxValue > 0 && kaydirma.value >= kaydirma.maxValue) {
                delay(1_500)
                kaydirma.scrollTo(0)
                delay(1_000)
                onceki = withFrameNanos { it }
            }
        }
    }
    Box(
        Modifier.fillMaxWidth()
            .height(520.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2A1622), Color(0xFF0D0D0D))))
            .clickable { durdu = !durdu },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(kaydirma, enabled = false).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(60.dp))
            MemberBrandWordmark(height = 40.dp)
            METINLER.forEach { (baslik, metin) ->
                Spacer(Modifier.height(34.dp))
                Text(baslik, style = MaterialTheme.typography.titleLarge, color = VURGU, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(metin, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
            }
            // Yazı tümüyle yukarı çıkıp gözden kaybolsun
            Spacer(Modifier.height(520.dp))
        }
    }
}
