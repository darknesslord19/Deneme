package com.nuvio.tv.core.player

import com.nuvio.tv.domain.model.Stream
import java.util.Locale

/**
 * Guesses from a stream's labels whether it has Turkish audio or Turkish subtitles.
 * Addons expose no language field, so this can only be as good as the release name.
 */
internal object TurkishStreamRanker {
    private const val DUB = 2
    private const val SUBTITLE = 1
    private const val OTHER = 0

    private val TURKISH_CODES = setOf("tr", "tur", "turkish", "türkçe", "turkce")

    private const val TURKISH = "(?:turkce|turkish|tur|tr)"
    private const val OTHER_LANGUAGES = "(?:english|eng|en|german|ger|french|fre|spanish|spa|multi)"

    private val subtitlePattern = Regex(
        "\\b$TURKISH[ ._-]*(?:alt ?yazi(?:li)?|sub(?:s|bed|titles?)?)\\b" +
            "|\\bsub(?:s|titles?)?[ ._:-]*(?:$OTHER_LANGUAGES[ ,/|+._-]+)*$TURKISH\\b" +
            "|\\balt ?yazi(?:li)?\\b"
    )
    private val dubPattern = Regex(
        "\\b(?:turkce|turkish|tur)\\b|\\bdublaj(?:li)?\\b|\\btr[ ._-]*(?:dub(?:bed)?|audio|ses)\\b|\\bses ?: ?tr\\b|🇹🇷"
    )

    /**
     * Turkish film and series sites. Their links rarely name a language, yet carry a Turkish dub or
     * subtitles, so they count at least as subtitled and are not passed over for a foreign source.
     */
    private val turkishSitePattern = Regex(
        "dizi|hdfilm|filmizle|filmmodu|filmmakinesi|filmizyon|jetfilm|kultfilm|sinema|sinewix|sinefy|" +
            "selcukflix|webteizle|rectv|inatbox|animecix|cizgimax"
    )

    private fun rankSite(stream: Stream): Int {
        val source = listOfNotNull(stream.addonName, stream.name).joinToString(" ").lowercase(Locale.ROOT)
        return if (turkishSitePattern.containsMatchIn(source)) SUBTITLE else OTHER
    }

    /** The best of what the labels claim, the listed subtitles and the probed playlist show. */
    fun rank(stream: Stream): Int = maxOf(
        rankText(
            listOfNotNull(
                stream.name,
                stream.title,
                stream.description,
                stream.behaviorHints?.filename
            ).joinToString(" \n ")
        ),
        if (stream.subtitles.any { it.lang.lowercase(Locale.ROOT) in TURKISH_CODES }) SUBTITLE else OTHER,
        TurkishHlsProbe.rankOf(stream.getStreamUrl()),
        rankSite(stream)
    )

    fun rankText(text: String): Int {
        val normalized = text.replace('İ', 'i')
            .lowercase(Locale.ROOT)
            .replace('ü', 'u')
            .replace('ç', 'c')
            .replace('ı', 'i')
        // Subtitle phrases are removed first so "Türkçe altyazılı" is not read as a dub.
        val withoutSubtitles = subtitlePattern.replace(normalized, " ")
        return when {
            dubPattern.containsMatchIn(withoutSubtitles) -> DUB
            withoutSubtitles != normalized -> SUBTITLE
            else -> OTHER
        }
    }
}
