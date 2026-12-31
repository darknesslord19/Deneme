package com.nuvio.app.darktv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioDropdownChip
import com.nuvio.app.core.ui.NuvioDropdownOption
import com.nuvio.app.features.collection.CollectionSource
import com.nuvio.app.features.collection.TmdbCollectionFilters
import com.nuvio.app.features.collection.TmdbCollectionMediaType
import com.nuvio.app.features.watchprogress.CurrentDateProvider

/** Liste sayfasındaki "Sıralama" ve "Yıl" seçimi; boş alan listenin kendi ayarını kullanır. */
data class DarkTvFiltre(val sirala: String? = null, val yil: String? = null)

private val siralamalar = listOf("populer" to "Popüler", "yeni" to "Yeni", "puan" to "Puan")

internal val CollectionSource.suzulebilir: Boolean get() = isTmdb && tmdbSourceType == "DISCOVER"

internal fun CollectionSource.suzulmus(filtre: DarkTvFiltre): CollectionSource {
    if (!suzulebilir || (filtre.sirala == null && filtre.yil == null)) return this
    val bugun = CurrentDateProvider.todayIsoDate()
    val eski = filters ?: TmdbCollectionFilters()
    val siraAdi = filtre.sirala ?: siralamaAdi()
    val yilAraligi = when (val yil = filtre.yil) {
        null -> null
        "eski" -> null to "1999-12-31"
        else -> if (yil.endsWith("lar")) "${yil.take(4)}-01-01" to "${yil.take(3)}9-12-31" else "$yil-01-01" to "$yil-12-31"
    }
    val sonTarih = listOfNotNull(yilAraligi?.second, bugun.takeIf { siraAdi == "yeni" }).minOrNull()
    return copy(
        sortBy = when (siraAdi) {
            "yeni" ->
                if (TmdbCollectionMediaType.fromString(mediaType) == TmdbCollectionMediaType.TV) "first_air_date.desc"
                else "primary_release_date.desc"
            "puan" -> "vote_average.desc"
            else -> "popularity.desc"
        },
        filters = eski.copy(
            releaseDateGte = yilAraligi?.first,
            releaseDateLte = sonTarih,
            voteCountGte = if (siraAdi == "puan") maxOf(eski.voteCountGte ?: 0, 100) else null,
        ),
    )
}

internal fun CollectionSource.siralamaAdi(): String = when {
    sortBy.orEmpty().endsWith("date.desc") -> "yeni"
    sortBy == "vote_average.desc" -> "puan"
    else -> "populer"
}

@Composable
internal fun DarkTvFiltreSatiri(
    kaynak: CollectionSource,
    filtre: DarkTvFiltre,
    modifier: Modifier = Modifier,
    onDegisti: (DarkTvFiltre) -> Unit,
) {
    val yillar = remember {
        val buYil = CurrentDateProvider.todayIsoDate().take(4).toIntOrNull() ?: 2026
        listOf(NuvioDropdownOption("", "Tümü")) +
            (buYil downTo 2020).map { NuvioDropdownOption("$it", "$it") } +
            listOf(
                NuvioDropdownOption("2010lar", "2010'lar"),
                NuvioDropdownOption("2000lar", "2000'ler"),
                NuvioDropdownOption("eski", "2000 öncesi"),
            )
    }
    val sirala = filtre.sirala ?: kaynak.siralamaAdi()
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NuvioDropdownChip(
            title = "Sıralama",
            label = "Sıralama · ${siralamalar.first { it.first == sirala }.second}",
            selectedKey = sirala,
            options = siralamalar.map { NuvioDropdownOption(it.first, it.second) },
            onSelected = { onDegisti(filtre.copy(sirala = it.key)) },
        )
        NuvioDropdownChip(
            title = "Yıl",
            label = "Yıl · ${yillar.first { it.key == filtre.yil.orEmpty() }.label}",
            selectedKey = filtre.yil.orEmpty(),
            options = yillar,
            onSelected = { onDegisti(filtre.copy(yil = it.key.ifEmpty { null })) },
        )
    }
}
