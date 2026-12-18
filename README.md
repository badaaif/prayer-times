# PrayerTimes Android App

PrayerTimes is a Kotlin Android app that displays official prayer times for 86 cities in Oman,
from a pre-populated SQLite database.

## Overview

- Platform: Android (Kotlin, View system, Material Components)
- Package: `com.faisal.prayertimes`
- Min SDK: 29
- Target/Compile SDK: 35
- Data source: bundled SQLite database (`app/src/main/assets/prayer_times_1.db`)

The app lets users:
- Browse prayer times for a selected city and date (Muscat by default)
- Move between days with previous/next controls
- Mark cities as favorites (star button next to the city field, or long-press)
- Quickly switch between favorite cities
- Use Arabic/English UI language
- Use Light/Dark/System theme
- Add a home screen widget for favorite cities

## Current Features

### Main Screen
- City selection using an exposed dropdown, names shown in the app language
- Star button to add/remove the selected city from favorites
- Date selection using `MaterialDatePicker`
- Daily prayer times:
  - Fajr
  - Sunrise
  - Dhuhr
  - Asr
  - Maghrib
  - Isha
- Times follow the device 12/24-hour setting
- Favorite city chips (based on user selection)

### Preferences
- Saves last selected city
- Saves selected language (`en` / `ar`)
- Saves theme mode
- Stores favorite cities in `SharedPreferences`; they survive app updates
- The database is excluded from cloud backup and device transfer (it is restored from assets)

### Home Screen Widget
- Displays today’s prayer times
- Shows the current favorite city
- Supports previous/next city navigation across favorite cities
- Refreshes when favorites change in the app

## Project Structure

```text
app/src/main/java/com/faisal/prayertimes/
  MainActivity.kt
  PrayerTimesWidget.kt
  TimeFormat.kt
  data/
    db/DatabaseHelper.kt
    model/City.kt
    model/PrayerTime.kt

app/src/main/assets/
  prayer_times_1.db

scripts/
  fetch_mara.py
```

## Database

The app uses a pre-populated SQLite database bundled in assets. It is copied to the app's
database directory on first run, and again whenever `DATABASE_VERSION` in `DatabaseHelper`
changes: bump it every time the bundled database is replaced.

Source: Oman's Ministry of Endowments and Religious Affairs (mara.gov.om), monthly prayer calendar.
Coverage: 86 cities, 2025-01-01 to 2031-12-31.

Tables:
- `cities` (`id`, `mara_id`, `name_arabic`, `name_english`)
- `prayer_times` (`city_id`, `date`, `fajr`, `sunrise`, `dhuhr`, `asr`, `maghrib`, `isha`)
  - `WITHOUT ROWID`, primary key `(city_id, date)`
  - `city_id` is the ministry city id and joins to `cities.mara_id`
  - `date` is `YYYY-MM-DD` text
  - prayer times are integers: minutes since midnight, 24-hour (e.g. `15:09` = `909`)

### Adding a year

```bash
python3 scripts/fetch_mara.py 2032
```

Fetches all 86 cities for the year from mara.gov.om and writes them into the bundled database
(existing dates are replaced). The site lists Asr, Maghrib and Isha in 12-hour format; the script
converts them to 24-hour and checks every row is in order and in range. Then bump `DATABASE_VERSION`.

## Build and Run

### Android Studio
1. Open this folder in Android Studio.
2. Let Gradle sync complete.
3. Run the `app` configuration on an emulator or device.

### Command Line
Requires JDK 21 and the Android SDK. Point Gradle at the SDK with `local.properties`
(not committed):

```properties
sdk.dir=/path/to/Android/Sdk
```

```bash
./gradlew assembleDebug lintDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Releasing an Update

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. If the database changed, bump `DATABASE_VERSION` in `DatabaseHelper.kt`.
3. Sign with the same key as the installed app. Android refuses an update signed with a
   different key ("App not installed"), and the only way round it is uninstalling, which
   deletes favorites. Never commit keystores or their passwords.

## Localization and RTL

- Arabic and English strings are provided in:
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values-ar/strings.xml`
- RTL is enabled via `android:supportsRtl="true"` in the manifest.

## Notes

- The current `instruction.md` describes target requirements and design expectations for the app.

## License

No license file is currently defined in this repository.
