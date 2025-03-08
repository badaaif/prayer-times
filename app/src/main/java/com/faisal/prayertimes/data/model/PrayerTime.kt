package com.faisal.prayertimes.data.model

import java.time.LocalDate
import java.time.LocalTime

data class PrayerTime(
    val id: Int,
    val cityId: Int,
    val date: LocalDate,
    val fajr: LocalTime,
    val sunrise: LocalTime,
    val dhuhr: LocalTime,
    val asr: LocalTime,
    val maghrib: LocalTime,
    val isha: LocalTime
) 