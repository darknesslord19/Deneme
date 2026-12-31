package com.nuvio.app.darktv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.features.profiles.parseHexColor

/** Kategorili profil resmi seçici. */
@Composable
internal fun DarkTvAvatarSecici(secili: String?, onSec: (DarkTvAvatar) -> Unit) {
    var kategori by rememberSaveable {
        mutableStateOf(DarkTvAvatarlar.bul(secili)?.kategori ?: DarkTvAvatarlar.kategoriler.first())
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DarkTvAvatarlar.kategoriler.forEach { ad ->
                val acik = ad == kategori
                Text(
                    text = ad,
                    modifier = Modifier.clip(CircleShape)
                        .background(if (acik) Color.White else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { kategori = ad }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (acik) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DarkTvAvatarlar.liste.filter { it.kategori == kategori }.chunked(4).forEach { satir ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                satir.forEach { avatar ->
                    val sec = avatar.adres == secili
                    AsyncImage(
                        model = avatar.adres,
                        contentDescription = avatar.ad,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .clip(CircleShape)
                            .background(parseHexColor(avatar.renk))
                            .border(if (sec) 3.dp else 0.dp, if (sec) Color.White else Color.Transparent, CircleShape)
                            .clickable { onSec(avatar) },
                    )
                }
                repeat(4 - satir.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
