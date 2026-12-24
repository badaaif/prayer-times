package com.faisal.prayertimes

import java.time.LocalDate
import java.time.ZonedDateTime

/** Date to show once the day is [today]: follows the day if the user was on [previousToday]. */
fun rollSelectedDate(selected: LocalDate, previousToday: LocalDate, today: LocalDate): LocalDate =
    if (selected == previousToday) today else selected

/** Start of the day after [now], in the same time zone. */
fun nextDayStart(now: ZonedDateTime): ZonedDateTime =
    now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
