package com.faisal.prayertimes

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.faisal.prayertimes.data.db.DatabaseHelper
import com.faisal.prayertimes.data.model.City
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class PrayerTimesWidget : AppWidgetProvider() {

    companion object {
        private const val TAG = "PrayerTimesWidget"
        private const val ACTION_NEXT_CITY = "com.faisal.prayertimes.NEXT_CITY"
        private const val ACTION_PREV_CITY = "com.faisal.prayertimes.PREV_CITY"
        private const val PREFS_NAME = "PrayerTimesWidgetPrefs"
        private const val CURRENT_CITY_INDEX = "current_city_index"
        private const val CURRENT_CITY_ID = "current_city_id"

        /** Re-renders every placed widget, e.g. after the favorites change. */
        /** Favorites in the same order as the app's chips: by name in the current language. */
        private fun sortedFavorites(context: Context, databaseHelper: DatabaseHelper): List<City> {
            val locale = context.resources.configuration.locales[0]
            return databaseHelper.getFavoriteCities().sortedBy { it.displayName(locale) }
        }

        fun updateAll(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, PrayerTimesWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(
                Intent(context, PrayerTimesWidget::class.java)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            )
        }

        /** Index of the city the widget shows, tracked by city id so it survives favorite changes. */
        private fun currentIndex(prefs: android.content.SharedPreferences, favorites: List<City>): Int {
            val savedId = prefs.getInt(CURRENT_CITY_ID, -1)
            val byId = favorites.indexOfFirst { it.id == savedId }
            if (byId >= 0) return byId
            // Migrate from the old index-based pref
            return prefs.getInt(CURRENT_CITY_INDEX, 0).coerceIn(0, favorites.size - 1)
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        // Initialize widget when first added
        try {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, PrayerTimesWidget::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            onUpdate(context, appWidgetManager, appWidgetIds)
        } catch (e: Exception) {
            Log.e(TAG, "Error in onEnabled", e)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        try {
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onUpdate", e)
            // Show error state in widget
            for (appWidgetId in appWidgetIds) {
                showErrorState(context, appWidgetManager, appWidgetId)
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        try {
            super.onReceive(context, intent)
            
            when (intent.action) {
                ACTION_NEXT_CITY -> {
                    handleCityChange(context, true)
                }
                ACTION_PREV_CITY -> {
                    handleCityChange(context, false)
                }
                AppWidgetManager.ACTION_APPWIDGET_UPDATE -> {
                    val appWidgetManager = AppWidgetManager.getInstance(context)
                    val thisWidget = ComponentName(context, PrayerTimesWidget::class.java)
                    val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
                    onUpdate(context, appWidgetManager, appWidgetIds)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in onReceive", e)
        }
    }

    private fun handleCityChange(context: Context, next: Boolean) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val databaseHelper = DatabaseHelper.getInstance(context)
            val favoriteCities = sortedFavorites(context, databaseHelper)
            
            if (favoriteCities.isEmpty()) return
            
            var currentIndex = currentIndex(prefs, favoriteCities)

            if (next) {
                currentIndex = (currentIndex + 1) % favoriteCities.size
            } else {
                currentIndex = if (currentIndex > 0) currentIndex - 1 else favoriteCities.size - 1
            }
            
            prefs.edit()
                .putInt(CURRENT_CITY_ID, favoriteCities[currentIndex].id)
                .remove(CURRENT_CITY_INDEX)
                .apply()
            
            // Update all widgets
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(
                ComponentName(context, PrayerTimesWidget::class.java)
            )
            onUpdate(context, appWidgetManager, appWidgetIds)
        } catch (e: Exception) {
            Log.e(TAG, "Error in handleCityChange", e)
        }
    }

    private fun showErrorState(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.prayer_times_widget)
        views.setTextViewText(R.id.widget_city_name, "Error")
        views.setTextViewText(R.id.widget_date, "Please refresh widget")
        
        // Clear prayer times
        views.setTextViewText(R.id.widget_fajr, "-")
        views.setTextViewText(R.id.widget_sunrise, "-")
        views.setTextViewText(R.id.widget_dhuhr, "-")
        views.setTextViewText(R.id.widget_asr, "-")
        views.setTextViewText(R.id.widget_maghrib, "-")
        views.setTextViewText(R.id.widget_isha, "-")
        
        // Add refresh action
        val refreshIntent = PendingIntent.getBroadcast(
            context,
            appWidgetId,
            Intent(context, PrayerTimesWidget::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        views.setOnClickPendingIntent(R.id.widget_city_name, refreshIntent)
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun updateAppWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        try {
            val views = RemoteViews(context.packageName, R.layout.prayer_times_widget)
            val databaseHelper = DatabaseHelper.getInstance(context)
            val favoriteCities = sortedFavorites(context, databaseHelper)
            
            if (favoriteCities.isEmpty()) {
                views.setTextViewText(R.id.widget_city_name, context.getString(R.string.no_favorite_cities))
                views.setTextViewText(R.id.widget_date, "")
                clearPrayerTimes(context, views)
                appWidgetManager.updateAppWidget(appWidgetId, views)
                return
            }

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val currentCity = favoriteCities[currentIndex(prefs, favoriteCities)]
            
            // Set city name
            views.setTextViewText(
                R.id.widget_city_name,
                currentCity.displayName(context.resources.configuration.locales[0])
            )
            
            // Set date
            val today = LocalDate.now()
            val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            views.setTextViewText(R.id.widget_date, today.format(dateFormatter))
            
            // Get and set prayer times
            val prayerTimes = databaseHelper.getPrayerTimes(currentCity.id, today)
            if (prayerTimes != null) {
                val timeFormatter = prayerTimeFormatter(context)
                views.setTextViewText(R.id.widget_fajr, formatPrayerTime(context.getString(R.string.fajr), prayerTimes.fajr.format(timeFormatter)))
                views.setTextViewText(R.id.widget_sunrise, formatPrayerTime(context.getString(R.string.sunrise), prayerTimes.sunrise.format(timeFormatter)))
                views.setTextViewText(R.id.widget_dhuhr, formatPrayerTime(context.getString(R.string.dhuhr), prayerTimes.dhuhr.format(timeFormatter)))
                views.setTextViewText(R.id.widget_asr, formatPrayerTime(context.getString(R.string.asr), prayerTimes.asr.format(timeFormatter)))
                views.setTextViewText(R.id.widget_maghrib, formatPrayerTime(context.getString(R.string.maghrib), prayerTimes.maghrib.format(timeFormatter)))
                views.setTextViewText(R.id.widget_isha, formatPrayerTime(context.getString(R.string.isha), prayerTimes.isha.format(timeFormatter)))
            } else {
                clearPrayerTimes(context, views)
            }

            // Set up navigation buttons
            val prevIntent = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, PrayerTimesWidget::class.java).setAction(ACTION_PREV_CITY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            val nextIntent = PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, PrayerTimesWidget::class.java).setAction(ACTION_NEXT_CITY),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            views.setOnClickPendingIntent(R.id.widget_prev_city, prevIntent)
            views.setOnClickPendingIntent(R.id.widget_next_city, nextIntent)

            // Update the widget
            appWidgetManager.updateAppWidget(appWidgetId, views)
        } catch (e: Exception) {
            Log.e(TAG, "Error in updateAppWidget", e)
            showErrorState(context, appWidgetManager, appWidgetId)
        }
    }

    private fun formatPrayerTime(name: String, time: String): String {
        return "$name\n$time"
    }

    private fun clearPrayerTimes(context: Context, views: RemoteViews) {
        views.setTextViewText(R.id.widget_fajr, formatPrayerTime(context.getString(R.string.fajr), "-"))
        views.setTextViewText(R.id.widget_sunrise, formatPrayerTime(context.getString(R.string.sunrise), "-"))
        views.setTextViewText(R.id.widget_dhuhr, formatPrayerTime(context.getString(R.string.dhuhr), "-"))
        views.setTextViewText(R.id.widget_asr, formatPrayerTime(context.getString(R.string.asr), "-"))
        views.setTextViewText(R.id.widget_maghrib, formatPrayerTime(context.getString(R.string.maghrib), "-"))
        views.setTextViewText(R.id.widget_isha, formatPrayerTime(context.getString(R.string.isha), "-"))
    }
} 