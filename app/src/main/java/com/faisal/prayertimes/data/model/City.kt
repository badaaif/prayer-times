package com.faisal.prayertimes.data.model

data class City(
    val id: Int,
    val maraId: Int,
    val nameArabic: String,
    val nameEnglish: String,
    var isFavorite: Boolean = false
) 