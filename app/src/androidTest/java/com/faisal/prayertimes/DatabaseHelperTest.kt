package com.faisal.prayertimes

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.faisal.prayertimes.data.db.DatabaseHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class DatabaseHelperTest {
    private val db = DatabaseHelper.getInstance(InstrumentationRegistry.getInstrumentation().targetContext)

    @Test
    fun everyDayInRangeHasTimes() {
        val range = db.getDateRange()!!
        val cityId = db.getCities().first().id
        generateSequence(range.start) { it.plusDays(1) }
            .takeWhile { it <= range.endInclusive }
            .forEach { assertNotNull("$it", db.getPrayerTimes(cityId, it)) }
    }

    @Test
    fun leapDayUsesPreviousDayTimesInEveryCity() {
        val leapDay = LocalDate.of(2028, 2, 29)
        val cities = db.getCities()
        assertEquals(86, cities.size)
        cities.forEach {
            val previous = db.getPrayerTimes(it.id, leapDay.minusDays(1))
            assertEquals(previous?.copy(date = leapDay), db.getPrayerTimes(it.id, leapDay))
        }
    }
}
