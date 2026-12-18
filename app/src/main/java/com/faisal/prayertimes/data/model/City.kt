package com.faisal.prayertimes.data.model

import java.util.Locale

data class City(
    val id: Int,
    val maraId: Int,
    val nameArabic: String,
    val nameEnglish: String,
    var isFavorite: Boolean = false
) {
    /** English name in non-Arabic locales when available, otherwise the Arabic name. */
    fun displayName(locale: Locale): String =
        if (locale.language != "ar" && nameEnglish.isNotBlank()) nameEnglish else nameArabic
}
