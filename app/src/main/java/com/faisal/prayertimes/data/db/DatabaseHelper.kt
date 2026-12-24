package com.faisal.prayertimes.data.db

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.Cursor
import android.util.Log
import com.faisal.prayertimes.data.model.City
import com.faisal.prayertimes.data.model.PrayerTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class DatabaseHelper private constructor(private val context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val DATABASE_NAME = "prayer_times_1.db"
        private const val DATABASE_VERSION = 6
        private const val TAG = "DatabaseHelper"
        private const val PREFS_NAME = "PrayerTimesFavorites"
        private const val FAVORITE_PREFIX = "favorite_city_"
        private const val DB_PREFS_NAME = "PrayerTimesDb"
        private const val ASSET_VERSION_KEY = "asset_version"
        
        @Volatile
        private var instance: DatabaseHelper? = null
        
        fun getInstance(context: Context): DatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context.applicationContext).also { instance = it }
            }
        }
    }

    init {
        try {
            ensureDatabase()
        } catch (e: Exception) {
            Log.e(TAG, "Error in init", e)
            throw RuntimeException("Failed to initialize database", e)
        }
    }

    /**
     * Copies the bundled database from assets when it is missing or when the bundled
     * version changed. Runs before any connection is opened, so the file is never
     * replaced underneath an open SQLiteDatabase.
     */
    private fun ensureDatabase() {
        val dbFile = context.getDatabasePath(DATABASE_NAME)
        val dbPrefs = context.getSharedPreferences(DB_PREFS_NAME, Context.MODE_PRIVATE)
        if (dbFile.exists() && dbPrefs.getInt(ASSET_VERSION_KEY, 0) == DATABASE_VERSION) return

        copyDatabaseFromAssets(dbFile)
        dbPrefs.edit().putInt(ASSET_VERSION_KEY, DATABASE_VERSION).commit()
    }

    private fun copyDatabaseFromAssets(dbFile: File) {
        try {
            dbFile.parentFile?.mkdirs()
            val tmpFile = File(dbFile.path + ".tmp")
            context.assets.open(DATABASE_NAME).use { input ->
                FileOutputStream(tmpFile).use { output -> input.copyTo(output) }
            }
            for (suffix in listOf("", "-journal", "-wal", "-shm")) {
                File(dbFile.path + suffix).delete()
            }
            if (!tmpFile.renameTo(dbFile)) {
                throw IOException("Could not move ${tmpFile.name} to ${dbFile.name}")
            }
            Log.d(TAG, "Database copied from assets (version $DATABASE_VERSION)")
        } catch (e: IOException) {
            Log.e(TAG, "Error copying database from assets", e)
            throw RuntimeException("Error copying database from assets", e)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Pre-populated database from assets; nothing to create.
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Handled by ensureDatabase() before the database is opened.
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Data is read-only and replaced wholesale; never fail on a version mismatch.
    }

    fun getCities(favoritesOnly: Boolean = false): List<City> {
        val cities = mutableListOf<City>()
        try {
            val query = "SELECT * FROM cities ORDER BY name_arabic"
            readableDatabase.rawQuery(query, null).use { cursor ->
                while (cursor.moveToNext()) {
                    val city = cursor.toCity()
                    if (!favoritesOnly || isCityFavorite(city.id)) {
                        cities.add(city)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting cities", e)
            throw e
        }
        return cities
    }

    fun getFavoriteCities(): List<City> = getCities(true)

    fun toggleFavorite(cityId: Int) {
        val key = FAVORITE_PREFIX + cityId
        if (isCityFavorite(cityId)) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putBoolean(key, true).apply()
        }
    }

    fun isCityFavorite(cityId: Int): Boolean {
        return prefs.getBoolean(FAVORITE_PREFIX + cityId, false)
    }

    fun getPrayerTimes(cityId: Int, date: LocalDate): PrayerTime? {
        val dateStr = date.format(DateTimeFormatter.ISO_DATE)
        val query = """
            SELECT c.id AS city_id, pt.date, pt.fajr, pt.sunrise, pt.dhuhr, pt.asr, pt.maghrib, pt.isha
            FROM prayer_times pt
            JOIN cities c ON pt.city_id = c.mara_id
            WHERE c.id = ? AND pt.date = ?
        """.trimIndent()
        
        readableDatabase.rawQuery(query, arrayOf(cityId.toString(), dateStr)).use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.toPrayerTime()
            }
        }
        return null
    }

    /** First and last dates with bundled prayer times, or null if there are none. */
    fun getDateRange(): ClosedRange<LocalDate>? {
        val query = "SELECT MIN(date), MAX(date) FROM prayer_times WHERE city_id = (SELECT MIN(mara_id) FROM cities)"
        readableDatabase.rawQuery(query, null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0)) return null
            return LocalDate.parse(cursor.getString(0))..LocalDate.parse(cursor.getString(1))
        }
    }

    private fun Cursor.toCity(): City {
        return City(
            id = getInt(getColumnIndexOrThrow("id")),
            maraId = getInt(getColumnIndexOrThrow("mara_id")),
            nameArabic = getString(getColumnIndexOrThrow("name_arabic")) ?: "",
            nameEnglish = getString(getColumnIndexOrThrow("name_english")) ?: "",
            isFavorite = false
        )
    }

    private fun Cursor.toPrayerTime(): PrayerTime {
        // Times are stored as minutes since midnight (24h)
        fun time(column: String) = LocalTime.ofSecondOfDay(getInt(getColumnIndexOrThrow(column)) * 60L)
        return PrayerTime(
            cityId = getInt(getColumnIndexOrThrow("city_id")),
            date = LocalDate.parse(getString(getColumnIndexOrThrow("date"))),
            fajr = time("fajr"),
            sunrise = time("sunrise"),
            dhuhr = time("dhuhr"),
            asr = time("asr"),
            maghrib = time("maghrib"),
            isha = time("isha")
        )
    }
} 