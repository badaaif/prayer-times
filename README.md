# PrayerTimes Android App

PrayerTimes is a Kotlin Android app that displays Islamic prayer times from a pre-populated SQLite database.

## Overview

- Platform: Android (Kotlin, View system, Material Components)
- Package: `com.faisal.prayertimes`
- Min SDK: 29
- Target/Compile SDK: 35
- Data source: bundled SQLite database (`app/src/main/assets/prayer_times_1.db`)

The app lets users:
- Browse prayer times for a selected city and date
- Move between days with previous/next controls
- Mark cities as favorites
- Quickly switch between favorite cities
- Use Arabic/English UI language
- Use Light/Dark/System theme
- Add a home screen widget for favorite cities

## Current Features

### Main Screen
- City selection using an exposed dropdown
- Date selection using `MaterialDatePicker`
- Daily prayer times:
  - Fajr
  - Sunrise
  - Dhuhr
  - Asr
  - Maghrib
  - Isha
- Favorite city chips (based on user selection)

### Preferences
- Saves last selected city
- Saves selected language (`en` / `ar`)
- Saves theme mode
- Stores favorite cities in `SharedPreferences`

### Home Screen Widget
- Displays today’s prayer times
- Shows the current favorite city
- Supports previous/next city navigation across favorite cities

## Project Structure

```text
app/src/main/java/com/faisal/prayertimes/
  MainActivity.kt
  PrayerTimesWidget.kt
  data/
    db/DatabaseHelper.kt
    model/City.kt
    model/PrayerTime.kt

app/src/main/assets/
  prayer_times_1.db
```

## Database

The app uses a pre-populated SQLite database copied from assets on first run.

Expected tables:
- `cities` (`id`, `mara_id`, `name_arabic`, `name_english`)
- `prayer_times` (`id`, `city_id`, `date`, `fajr`, `sunrise`, `dhuhr`, `asr`, `maghrib`, `isha`)

## Build and Run

### Android Studio
1. Open this folder in Android Studio.
2. Let Gradle sync complete.
3. Run the `app` configuration on an emulator or device.

### Command Line
```bash
./gradlew assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Localization and RTL

- Arabic and English strings are provided in:
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values-ar/strings.xml`
- RTL is enabled via `android:supportsRtl="true"` in the manifest.

## Notes

- `prayer_times.db` in the project root is currently empty; the app reads from `app/src/main/assets/prayer_times_1.db`.
- The current `instruction.md` describes target requirements and design expectations for the app.

## Known Issue

- In `DatabaseHelper.getPrayerTimes()`, the query currently joins `prayer_times.city_id` with `cities.mara_id`.  
  Based on the database schema, `prayer_times.city_id` references `cities.id`.  
  This can return incorrect prayer times for some city selections.

## License

No license file is currently defined in this repository.
