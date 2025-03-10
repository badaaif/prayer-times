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
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val DATABASE_NAME = "prayer_times_1.db"
        private const val DATABASE_VERSION = 3
        private const val TAG = "DatabaseHelper"
        private const val PREFS_NAME = "PrayerTimesFavorites"
        private const val FAVORITE_PREFIX = "favorite_city_"
        
        @Volatile
        private var instance: DatabaseHelper? = null
        
        fun getInstance(context: Context): DatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: DatabaseHelper(context).also { instance = it }
            }
        }
    }

    init {
        try {
            if (!isDatabaseExists()) {
                copyDatabaseFromAssets()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in init", e)
            throw RuntimeException("Failed to initialize database", e)
        }
    }

    private fun isDatabaseExists(): Boolean {
        val dbFile = context.getDatabasePath(DATABASE_NAME)
        return dbFile.exists()
    }

    private fun copyDatabaseFromAssets() {
        try {
            val dbFile = context.getDatabasePath(DATABASE_NAME)
            
            if (dbFile.exists()) {
                dbFile.delete()
            }

            dbFile.parentFile?.mkdirs()

            context.assets.open(DATABASE_NAME).use { input ->
                FileOutputStream(dbFile).use { output ->
                    input.copyTo(output)
                }
            }

            // Verify the database is valid
            SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val cursor = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null)
                cursor.use {
                    while (cursor.moveToNext()) {
                        Log.d(TAG, "Table found: ${cursor.getString(0)}")
                    }
                }
            }
        } catch (e: IOException) {
            Log.e(TAG, "Error copying database from assets", e)
            throw RuntimeException("Error copying database from assets", e)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Since we're using a pre-populated database from assets,
        // we don't need to create tables here
        Log.d(TAG, "onCreate called - using pre-populated database")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        Log.d(TAG, "onUpgrade called: $oldVersion -> $newVersion")
        try {
            // Close the database
            db.close()
            
            // Delete the existing database
            context.getDatabasePath(DATABASE_NAME).delete()
            
            // Copy the new database from assets
            copyDatabaseFromAssets()
            
            Log.d(TAG, "Database upgrade completed successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Error upgrading database", e)
            throw RuntimeException("Failed to upgrade database", e)
        }
    }

    override fun getWritableDatabase(): SQLiteDatabase {
        try {
            if (!isDatabaseExists()) {
                copyDatabaseFromAssets()
            }
            return super.getWritableDatabase()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting writable database", e)
            throw e
        }
    }

    override fun getReadableDatabase(): SQLiteDatabase {
        try {
            if (!isDatabaseExists()) {
                copyDatabaseFromAssets()
            }
            return super.getReadableDatabase()
        } catch (e: Exception) {
            Log.e(TAG, "Error getting readable database", e)
            throw e
        }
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
            SELECT pt.*, c.id as city_id 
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
        return PrayerTime(
            id = getInt(getColumnIndexOrThrow("id")),
            cityId = getInt(getColumnIndexOrThrow("city_id")),
            date = LocalDate.parse(getString(getColumnIndexOrThrow("date"))),
            fajr = LocalTime.parse(getString(getColumnIndexOrThrow("fajr"))),
            sunrise = LocalTime.parse(getString(getColumnIndexOrThrow("sunrise"))),
            dhuhr = LocalTime.parse(getString(getColumnIndexOrThrow("dhuhr"))),
            asr = LocalTime.parse(getString(getColumnIndexOrThrow("asr"))),
            maghrib = LocalTime.parse(getString(getColumnIndexOrThrow("maghrib"))),
            isha = LocalTime.parse(getString(getColumnIndexOrThrow("isha")))
        )
    }
} 