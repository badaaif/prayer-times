package com.faisal.prayertimes

import android.content.Context
import android.text.format.DateFormat
import java.time.format.DateTimeFormatter

/** Prayer-time formatter following the device's 12/24-hour setting and the app locale. */
fun prayerTimeFormatter(context: Context): DateTimeFormatter =
    DateTimeFormatter.ofPattern(
        if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a",
        context.resources.configuration.locales[0]
    )
