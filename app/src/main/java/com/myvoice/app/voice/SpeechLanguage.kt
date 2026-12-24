package com.myvoice.app.voice

import java.util.Locale

/** The languages the owner speaks. Each one is a tap away while listening. */
enum class SpeechLanguage(
    val code: String,
    /** The language's name in that language. */
    val ownName: String,
    private val fallback: String,
    private val regions: Set<String>,
) {
    ARABIC(
        "ar",
        "العربية",
        "ar-AE",
        setOf(
            "AE", "BH", "DZ", "EG", "IQ", "JO", "KW", "LB", "MA", "MR", "OM", "PS", "QA", "SA", "SY", "TN", "YE",
        ),
    ),
    ENGLISH(
        "en",
        "English",
        "en-US",
        setOf("AU", "CA", "GB", "GH", "HK", "IE", "IN", "KE", "NG", "NZ", "PH", "PK", "SG", "TZ", "US", "ZA"),
    ),
    ;

    /** The tag to ask a recognizer for: the phone's own dialect where recognizers know it. */
    fun tag(locales: List<Locale>): String {
        val own = locales.firstOrNull { it.language == code && it.country in regions }
        if (own != null) return "$code-${own.country}"
        val country = locales.firstOrNull { it.country in regions }?.country
        return if (country != null) "$code-$country" else fallback
    }

    fun matches(tag: String) = Locale.forLanguageTag(tag.replace('_', '-')).language == code

    companion object {
        fun of(code: String?) = entries.firstOrNull { it.code == code }

        /** Arabic when the phone is in Arabic, otherwise English. */
        fun default(locales: List<Locale>) =
            locales.firstNotNullOfOrNull { of(it.language) } ?: ENGLISH
    }
}
