package com.faisal.prayertimes

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZonedDateTime

class DatesTest {
    private val yesterday = LocalDate.of(2026, 12, 23)
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun followsTheDayWhenShowingToday() =
        assertEquals(today, rollSelectedDate(yesterday, yesterday, today))

    @Test
    fun keepsADateTheUserPicked() {
        val picked = LocalDate.of(2027, 3, 1)
        assertEquals(picked, rollSelectedDate(picked, yesterday, today))
    }

    @Test
    fun nextDayStartIsLocalMidnight() = assertEquals(
        ZonedDateTime.parse("2027-01-01T00:00+04:00[Asia/Muscat]"),
        nextDayStart(ZonedDateTime.parse("2026-12-31T23:59:59+04:00[Asia/Muscat]"))
    )
}
