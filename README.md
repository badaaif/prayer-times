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

The app uses a pre-populated SQLite database bundled in assets. It is copied to the app's
database directory on first run, and again whenever `DATABASE_VERSION` in `DatabaseHelper`
changes: bump it every time the bundled database is replaced.

Source: Ministry of Endowments and Religious Affairs (mara.gov.om), monthly prayer calendar.
Coverage: 86 cities, 2025-01-01 to 2031-12-31.

Tables:
- `cities` (`id`, `mara_id`, `name_arabic`, `name_english`)
- `prayer_times` (`city_id`, `date`, `fajr`, `sunrise`, `dhuhr`, `asr`, `maghrib`, `isha`)
  - `WITHOUT ROWID`, primary key `(city_id, date)`
  - `city_id` is the ministry city id and joins to `cities.mara_id`
  - `date` is `YYYY-MM-DD` text
  - prayer times are integers: minutes since midnight, 24-hour (e.g. `15:09` = `909`)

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

- The current `instruction.md` describes target requirements and design expectations for the app.

## License

No license file is currently defined in this repository.
