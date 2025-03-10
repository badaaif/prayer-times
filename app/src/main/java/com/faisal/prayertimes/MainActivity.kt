package com.faisal.prayertimes

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.datepicker.MaterialDatePicker
import com.faisal.prayertimes.data.db.DatabaseHelper
import com.faisal.prayertimes.data.model.City
import com.faisal.prayertimes.data.model.PrayerTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import android.content.Context
import android.util.Log
import android.view.View
import android.widget.ImageButton
import androidx.core.view.ViewCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var cities: List<City>
    private var selectedCity: City? = null
    private var selectedDate: LocalDate = LocalDate.now()
    private lateinit var favoritesChipGroup: ChipGroup
    private lateinit var cityAutoComplete: AutoCompleteTextView

    companion object {
        private const val PREFS_NAME = "PrayerTimesPrefs"
        private const val LAST_CITY_ID = "lastCityId"
        private const val NIGHT_MODE = "night_mode"
        private const val SELECTED_LANGUAGE = "selected_language"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Load and apply saved preferences before setting content view
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        
        // Apply saved theme
        val savedThemeMode = prefs.getInt(NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(savedThemeMode)
        
        // Apply saved language
        val savedLanguage = prefs.getString(SELECTED_LANGUAGE, null)
        if (savedLanguage != null) {
            val locale = java.util.Locale(savedLanguage)
            java.util.Locale.setDefault(locale)
            
            val config = resources.configuration
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            
            createConfigurationContext(config)
            resources.updateConfiguration(config, resources.displayMetrics)
        }

        supportActionBar?.hide()
        setContentView(R.layout.activity_main)

        // Now we can safely initialize UI elements
        updateNavigationButtonsForLocale(resources.configuration.locales[0].language == "ar")

        databaseHelper = DatabaseHelper.getInstance(this)
        cities = databaseHelper.getCities()
        favoritesChipGroup = findViewById(R.id.favoritesChipGroup)
        cityAutoComplete = findViewById(R.id.cityAutoComplete)

        // Setup touch listener to clear focus when clicking outside
        findViewById<androidx.core.widget.NestedScrollView>(R.id.rootScrollView).setOnTouchListener { _, _ ->
            if (currentFocus != null) {
                currentFocus?.clearFocus()
            }
            false
        }

        // Load last selected city
        val lastCityId = prefs.getInt(LAST_CITY_ID, -1)
        if (lastCityId != -1) {
            selectedCity = cities.find { it.id == lastCityId }
            selectedCity?.let { city ->
                cityAutoComplete.setText(city.nameArabic, false)
            }
        }

        setupCitySelector()
        setupDatePicker()
        setupDateNavigation()
        setupFavorites()
        setupThemeAndLanguage()
        updateDateDisplay()
        
        // Update prayer times if we have a saved city
        if (selectedCity != null) {
            updatePrayerTimes()
            updateFavoriteChips()
        }

        // Apply animations
        ViewCompat.setTransitionName(findViewById(R.id.dateTextView), "date_text")
    }

    private fun setupCitySelector() {
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            cities.map { it.nameArabic }
        )
        cityAutoComplete.setAdapter(adapter)
        cityAutoComplete.threshold = 1

        selectedCity?.let { city ->
            cityAutoComplete.setText(city.nameArabic, false)
        }

        cityAutoComplete.setOnItemClickListener { _, _, position, _ ->
            val selectedCityName = adapter.getItem(position) as String
            selectedCity = cities.find { it.nameArabic == selectedCityName }
            selectedCity?.let { city ->
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(LAST_CITY_ID, city.id)
                    .apply()
                updatePrayerTimes()
                updateFavoriteChips()
            }
        }
    }

    private fun setupFavorites() {
        updateFavoriteChips()
        
        // Long press on city to toggle favorite
        cityAutoComplete.setOnLongClickListener {
            selectedCity?.let { city ->
                val selectedCityName = cityAutoComplete.text.toString()
                val cityToToggle = cities.find { it.nameArabic == selectedCityName }
                cityToToggle?.let {
                    databaseHelper.toggleFavorite(it.id)
                    updateFavoriteChips()
                }
                true
            } ?: false
        }
    }

    private fun updateFavoriteChips() {
        favoritesChipGroup.removeAllViews()
        databaseHelper.getFavoriteCities().forEach { city ->
            val chip = Chip(this).apply {
                text = city.nameArabic
                isCheckable = true
                isChecked = city.id == selectedCity?.id
                setOnClickListener {
                    selectedCity = city
                    cityAutoComplete.setText(city.nameArabic, false)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putInt(LAST_CITY_ID, city.id)
                        .apply()
                    updatePrayerTimes()
                }
            }
            favoritesChipGroup.addView(chip)
        }
        favoritesChipGroup.visibility = if (favoritesChipGroup.childCount > 0) View.VISIBLE else View.GONE
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_theme -> {
                showThemeDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showThemeDialog() {
        val themes = arrayOf(
            getString(R.string.theme_light),
            getString(R.string.theme_dark),
            getString(R.string.theme_system)
        )
        
        // Get current theme mode
        val currentThemeMode = AppCompatDelegate.getDefaultNightMode()
        val currentSelection = when (currentThemeMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> 0
            AppCompatDelegate.MODE_NIGHT_YES -> 1
            else -> 2
        }
        
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.choose_theme))
            .setSingleChoiceItems(themes, currentSelection) { dialog, which ->
                val mode = when (which) {
                    0 -> AppCompatDelegate.MODE_NIGHT_NO
                    1 -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
                AppCompatDelegate.setDefaultNightMode(mode)
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(NIGHT_MODE, mode)
                    .apply()
                dialog.dismiss()
            }
            .show()
    }

    private fun setupDatePicker() {
        val datePickerButton = findViewById<MaterialButton>(R.id.datePickerButton)
        datePickerButton.setOnClickListener {
            val datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(getString(R.string.select_date))
                .setSelection(MaterialDatePicker.todayInUtcMilliseconds())
                .build()

            datePicker.addOnPositiveButtonClickListener { selection ->
                selectedDate = Instant.ofEpochMilli(selection)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
                updateDateDisplay()
                updatePrayerTimes()
            }

            datePicker.show(supportFragmentManager, "date_picker")
        }
    }

    private fun setupDateNavigation() {
        findViewById<ImageButton>(R.id.prevDateButton).setOnClickListener {
            selectedDate = selectedDate.minusDays(1)
            updateDateDisplay()
            updatePrayerTimes()
        }

        findViewById<ImageButton>(R.id.nextDateButton).setOnClickListener {
            selectedDate = selectedDate.plusDays(1)
            updateDateDisplay()
            updatePrayerTimes()
        }
    }

    private fun updateDateDisplay() {
        val dateTextView = findViewById<TextView>(R.id.dateTextView)
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
        dateTextView.text = selectedDate.format(formatter)
    }

    private fun updatePrayerTimes() {
        val city = selectedCity ?: return
        val prayerTimes = databaseHelper.getPrayerTimes(city.id, selectedDate)
        Log.d("Asr",prayerTimes?.asr.toString())
        updatePrayerTimeView(R.id.fajrLayout, R.string.fajr, prayerTimes?.fajr)
        updatePrayerTimeView(R.id.sunriseLayout, R.string.sunrise, prayerTimes?.sunrise)
        updatePrayerTimeView(R.id.dhuhrLayout, R.string.dhuhr, prayerTimes?.dhuhr)
        updatePrayerTimeView(R.id.asrLayout, R.string.asr, prayerTimes?.asr)
        updatePrayerTimeView(R.id.maghribLayout, R.string.maghrib, prayerTimes?.maghrib)
        updatePrayerTimeView(R.id.ishaLayout, R.string.isha, prayerTimes?.isha)
    }

    private fun updatePrayerTimeView(layoutId: Int, nameResId: Int, time: java.time.LocalTime?) {
        val layout = findViewById<android.view.View>(layoutId)
        val nameView = layout.findViewById<TextView>(R.id.prayerNameTextView)
        val timeView = layout.findViewById<TextView>(R.id.prayerTimeTextView)

        nameView.text = getString(nameResId)
        timeView.text = time?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "-"
    }

    private fun setupThemeAndLanguage() {
        findViewById<ImageButton>(R.id.themeButton).setOnClickListener {
            showThemeDialog()
        }

        findViewById<ImageButton>(R.id.languageButton).setOnClickListener {
            showLanguageDialog()
        }
    }

    private fun showLanguageDialog() {
        val languages = arrayOf(
            getString(R.string.language_english),
            getString(R.string.language_arabic)
        )
        
        val currentLocale = resources.configuration.locales[0]
        val currentSelection = if (currentLocale.language == "ar") 1 else 0

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.choose_language))
            .setSingleChoiceItems(languages, currentSelection) { dialog, which ->
                val locale = if (which == 1) "ar" else "en"
                updateLocale(locale)
                dialog.dismiss()
                recreate()
            }
            .show()
    }

    private fun updateLocale(languageCode: String) {
        val locale = java.util.Locale(languageCode)
        java.util.Locale.setDefault(locale)
        
        val config = resources.configuration
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        
        createConfigurationContext(config)
        resources.updateConfiguration(config, resources.displayMetrics)

        // Save the selected language
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SELECTED_LANGUAGE, languageCode)
            .apply()

        // Recreate the activity to apply changes
        recreate()
    }

    private fun updateNavigationButtonsForLocale(isArabic: Boolean) {
        val prevButton = findViewById<ImageButton>(R.id.prevDateButton)
        val nextButton = findViewById<ImageButton>(R.id.nextDateButton)

        if (isArabic) {
            prevButton.setImageResource(R.drawable.ic_chevron_right)
            nextButton.setImageResource(R.drawable.ic_chevron_left)
        } else {
            prevButton.setImageResource(R.drawable.ic_chevron_left)
            nextButton.setImageResource(R.drawable.ic_chevron_right)
        }
    }
} 