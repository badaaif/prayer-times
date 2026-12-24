package com.faisal.prayertimes

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.MaterialDatePicker
import com.faisal.prayertimes.data.db.DatabaseHelper
import com.faisal.prayertimes.data.model.City
import com.faisal.prayertimes.data.model.PrayerTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import android.content.Context
import android.view.View
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {
    private lateinit var databaseHelper: DatabaseHelper
    private lateinit var cities: List<City>
    private var selectedCity: City? = null
    private var today: LocalDate = LocalDate.now()
    private var selectedDate: LocalDate = today
    private lateinit var favoritesChipGroup: ChipGroup
    private lateinit var cityAutoComplete: CityAutoCompleteTextView
    private lateinit var cityAdapter: ArrayAdapter<String>

    private val dateChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refreshToday()
    }

    companion object {
        private const val PREFS_NAME = "PrayerTimesPrefs"
        private const val LAST_CITY_ID = "lastCityId"
        private const val NIGHT_MODE = "night_mode"
        private const val SELECTED_LANGUAGE = "selected_language"
        private const val STATE_SELECTED_DATE = "selected_date"
        private const val STATE_TODAY = "today"
        private const val DATE_PICKER_TAG = "date_picker"
        private const val DEFAULT_CITY_MARA_ID = 0 // Muscat
    }

    private val locale get() = resources.configuration.locales[0]
    private fun City.label() = displayName(locale)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Load and apply saved preferences before setting content view
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Apply saved theme
        val savedThemeMode = prefs.getInt(NIGHT_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(savedThemeMode)

        // One-time migration of the old language pref to AppCompat per-app locales
        prefs.getString(SELECTED_LANGUAGE, null)?.let { savedLanguage ->
            prefs.edit().remove(SELECTED_LANGUAGE).apply()
            if (AppCompatDelegate.getApplicationLocales().isEmpty) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(savedLanguage))
            }
        }

        supportActionBar?.hide()
        setContentView(R.layout.activity_main)

        savedInstanceState?.getString(STATE_SELECTED_DATE)?.let { selectedDate = LocalDate.parse(it) }
        savedInstanceState?.getString(STATE_TODAY)?.let { today = LocalDate.parse(it) }

        databaseHelper = DatabaseHelper.getInstance(this)
        cities = databaseHelper.getCities().sortedBy { it.label() }
        favoritesChipGroup = findViewById(R.id.favoritesChipGroup)
        cityAutoComplete = findViewById(R.id.cityAutoComplete)

        // Load last selected city, defaulting to Muscat on first launch
        val lastCityId = prefs.getInt(LAST_CITY_ID, -1)
        selectedCity = cities.find { it.id == lastCityId }
            ?: cities.find { it.maraId == DEFAULT_CITY_MARA_ID }

        setupCitySelector()
        setupDatePicker()
        setupDateNavigation()
        setupFavorites()
        setupThemeAndLanguage()
        updateDateDisplay()
        
        updatePrayerTimes()

        // Apply animations
        ViewCompat.setTransitionName(findViewById(R.id.dateTextView), "date_text")

        // Picks up language changes, which recreate the activity
        PrayerTimesWidget.updateAll(this)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(this, dateChangeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshToday()
    }

    override fun onStop() {
        unregisterReceiver(dateChangeReceiver)
        super.onStop()
    }

    /** Moves to the new day if the user was looking at "today" when the date changed. */
    private fun refreshToday() {
        val now = LocalDate.now()
        if (now == today) return
        val newDate = rollSelectedDate(selectedDate, today, now)
        today = now
        if (newDate != selectedDate) showDate(newDate)
    }

    private fun showDate(date: LocalDate) {
        selectedDate = date
        updateDateDisplay()
        updatePrayerTimes()
    }

    /** Touching anything outside the city field ends the search. */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN && cityAutoComplete.isFocused) {
            val bounds = Rect()
            findViewById<View>(R.id.cityInputLayout).getGlobalVisibleRect(bounds)
            if (!bounds.contains(event.x.toInt(), event.y.toInt())) {
                WindowCompat.getInsetsController(window, cityAutoComplete).hide(WindowInsetsCompat.Type.ime())
                cityAutoComplete.clearFocus()
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun setupCitySelector() {
        cityAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_dropdown_item_1line,
            cities.map { it.label() }
        )
        cityAutoComplete.setAdapter(cityAdapter)
        cityAutoComplete.threshold = 1

        selectedCity?.let { city ->
            cityAutoComplete.setText(city.label(), false)
        }

        cityAutoComplete.setOnItemClickListener { _, _, position, _ ->
            val selectedCityName = cityAdapter.getItem(position)
            cities.find { it.label() == selectedCityName }?.let { selectCity(it) }
        }

        // Chained: TextInputLayout installs its own listener for the dropdown icon
        val textInputListener = cityAutoComplete.onFocusChangeListener
        cityAutoComplete.setOnFocusChangeListener { view, hasFocus ->
            textInputListener?.onFocusChange(view, hasFocus)
            if (!hasFocus) resetCityField()
        }

        // On the decor view because the system may consume insets before they reach the content
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            cityAutoComplete.post { cityAutoComplete.clearFocusIfClosed() }
            ViewCompat.onApplyWindowInsets(view, insets)
        }
    }

    /** Shows the selected city's name and lists every city in the dropdown again. */
    private fun resetCityField() {
        selectedCity?.let { cityAutoComplete.setText(it.label(), false) }
        cityAdapter.filter.filter(null)
    }

    private fun selectCity(city: City) {
        selectedCity = city
        resetCityField()
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(LAST_CITY_ID, city.id)
            .apply()
        updatePrayerTimes()
        updateFavoriteChips()
    }

    private fun toggleSelectedCityFavorite() {
        val city = selectedCity ?: return
        databaseHelper.toggleFavorite(city.id)
        updateFavoriteChips()
        PrayerTimesWidget.updateAll(this)
    }

    private fun updateFavoriteButton() {
        val button = findViewById<ImageButton>(R.id.favoriteButton)
        val city = selectedCity
        button.visibility = if (city == null) View.GONE else View.VISIBLE
        val isFavorite = city != null && databaseHelper.isCityFavorite(city.id)
        button.setImageResource(if (isFavorite) R.drawable.ic_star else R.drawable.ic_star_border)
        button.contentDescription = getString(
            if (isFavorite) R.string.remove_from_favorites else R.string.add_to_favorites
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_SELECTED_DATE, selectedDate.toString())
        outState.putString(STATE_TODAY, today.toString())
    }

    private fun setupFavorites() {
        updateFavoriteChips()

        findViewById<ImageButton>(R.id.favoriteButton).setOnClickListener {
            toggleSelectedCityFavorite()
        }

        // Long press on the city field still toggles the favorite
        cityAutoComplete.setOnLongClickListener {
            if (selectedCity == null) return@setOnLongClickListener false
            toggleSelectedCityFavorite()
            true
        }
    }

    private fun updateFavoriteChips() {
        favoritesChipGroup.removeAllViews()
        databaseHelper.getFavoriteCities().sortedBy { it.label() }.forEach { city ->
            val chip = Chip(this).apply {
                text = city.label()
                isCheckable = true
                isChecked = city.id == selectedCity?.id
                setOnClickListener { selectCity(city) }
            }
            favoritesChipGroup.addView(chip)
        }
        favoritesChipGroup.visibility = if (favoritesChipGroup.childCount > 0) View.VISIBLE else View.GONE
        updateFavoriteButton()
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
            val constraints = CalendarConstraints.Builder()
            databaseHelper.getDateRange()?.let {
                constraints.setStart(it.start.toUtcMillis()).setEnd(it.endInclusive.toUtcMillis())
            }
            val datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(getString(R.string.select_date))
                .setSelection(selectedDate.toUtcMillis())
                .setCalendarConstraints(constraints.build())
                .build()

            listenForDate(datePicker)
            datePicker.show(supportFragmentManager, DATE_PICKER_TAG)
        }

        // A picker that was open when the activity was recreated has lost its listener
        @Suppress("UNCHECKED_CAST")
        (supportFragmentManager.findFragmentByTag(DATE_PICKER_TAG) as? MaterialDatePicker<Long>)
            ?.let(::listenForDate)
    }

    private fun listenForDate(datePicker: MaterialDatePicker<Long>) {
        datePicker.addOnPositiveButtonClickListener { selection ->
            // MaterialDatePicker reports the selected day as UTC midnight
            showDate(Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate())
        }
    }

    private fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun setupDateNavigation() {
        findViewById<ImageButton>(R.id.prevDateButton).setOnClickListener {
            showDate(selectedDate.minusDays(1))
        }

        findViewById<ImageButton>(R.id.nextDateButton).setOnClickListener {
            showDate(selectedDate.plusDays(1))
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
        findViewById<View>(R.id.noPrayerTimesTextView).visibility =
            if (prayerTimes == null) View.VISIBLE else View.GONE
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
        timeView.text = time?.format(prayerTimeFormatter(this)) ?: "-"
    }

    private fun setupThemeAndLanguage() {
        findViewById<ImageButton>(R.id.themeButton).setOnClickListener {
            showThemeDialog()
        }

        findViewById<ImageButton>(R.id.languageButton).setOnClickListener {
            val isArabic = resources.configuration.locales[0].language == "ar"
            updateLocale(if (isArabic) "en" else "ar")
        }
    }

    private fun updateLocale(languageCode: String) {
        // Persisted automatically via autoStoreLocales; recreates the activity as needed
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageCode))
    }
} 
