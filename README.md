<p align="center"><img src="docs/icon.png" width="112" alt="Prayer Times icon"></p>

<h1 align="center">Prayer Times · مواقيت الصلاة</h1>

<p align="center">
  Official prayer times for 86 cities in Oman, offline, in Arabic and English.<br>
  مواقيت الصلاة الرسمية لـ 86 مدينة في سلطنة عُمان، بدون إنترنت.
</p>

<p align="center">
  <a href="https://github.com/badaaif/prayer-times/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/badaaif/prayer-times?label=release"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-1.9-7F52FF?logo=kotlin&logoColor=white">
  <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/github/license/badaaif/prayer-times"></a>
  <img alt="Last commit" src="https://img.shields.io/github/last-commit/badaaif/prayer-times">
</p>

<p align="center">
  <img src="docs/screenshots/01-main-light-en.webp" width="200" alt="Main screen, light theme, English">
  <img src="docs/screenshots/02-main-dark-ar.webp" width="200" alt="Main screen, dark theme, Arabic">
  <img src="docs/screenshots/03-date-picker.webp" width="200" alt="Date picker">
  <img src="docs/screenshots/04-widget.webp" width="200" alt="Home screen widget">
</p>

## Features

- **86 cities across Oman**, 2025 to 2031, from the Ministry of Endowments and Religious Affairs
- **Simple and private**: no permissions, no internet access, no ads or tracking
- **Works offline**: all times ship inside the app
- **Favorites**: star a city, switch between favorites with one tap
- **Home screen widget**: today's times, flip through your favorite cities
- **Any date**: previous/next day or pick from a calendar
- **Arabic and English**, full right-to-left layout, city names in both languages
- **Light, dark or system theme**, and times follow the phone's 12/24-hour setting

## Download

Get the APK from the [latest release](https://github.com/badaaif/prayer-times/releases/latest)
and open it on your phone (allow installs from your browser or file manager when asked).
Requires Android 10 or newer.

## Data

Times come from the monthly prayer calendar published by Oman's Ministry of Endowments and
Religious Affairs ([mara.gov.om](https://www.mara.gov.om)) and are bundled as a 7.5 MB SQLite
database in `app/src/main/assets/prayer_times_1.db`.

<details>
<summary>Schema and how to add a year</summary>

- `cities` (`id`, `mara_id`, `name_arabic`, `name_english`)
- `prayer_times` (`city_id`, `date`, `fajr`, `sunrise`, `dhuhr`, `asr`, `maghrib`, `isha`)
  - `WITHOUT ROWID`, primary key `(city_id, date)`
  - `city_id` is the ministry city id and joins to `cities.mara_id`
  - `date` is `YYYY-MM-DD` text
  - times are minutes since midnight, 24-hour (e.g. `15:09` = `909`)
  - the ministry omits Feb 29 in leap years, so 2028-02-29 uses the Feb 28 times

The database is copied to the app's storage on first run, and again whenever
`DATABASE_VERSION` in `DatabaseHelper.kt` changes. Favorites live in `SharedPreferences`, so
they survive updates. The database is excluded from cloud backup and device transfer.

To add a year:

```bash
python3 scripts/fetch_mara.py 2032
```

This fetches all 86 cities from mara.gov.om, converts Asr, Maghrib and Isha from the site's
12-hour format, checks every row is in order and in range, and writes them into the bundled
database. Then bump `DATABASE_VERSION`.

</details>

## Build

Requires JDK 21 and the Android SDK (or just open the folder in Android Studio).

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties   # not committed
./gradlew assembleDebug lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

<details>
<summary>Release builds and signing</summary>

`./gradlew assembleRelease` signs with a keystore described in a properties file kept outside
the repo (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). The file is found at
`-Pprayertimes.signing=PATH`, `$PRAYERTIMES_SIGNING`, or
`~/.config/prayertimes-signing/keystore.properties`. Without it, release builds are unsigned.

Before each release:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. If the database changed, bump `DATABASE_VERSION` in `DatabaseHelper.kt`.
3. Sign with the same key as before. Android refuses an update signed with a different key
   ("App not installed"). Never commit keystores or passwords.

</details>

## Tech Stack

Kotlin · Android Views · Material Components · SQLite · `AppWidgetProvider` ·
`AppCompatDelegate` per-app language and night mode

```text
app/src/main/java/com/faisal/prayertimes/
  MainActivity.kt          main screen
  PrayerTimesWidget.kt     home screen widget
  CityAutoCompleteTextView.kt  city search field
  Dates.kt                 day rollover helpers
  TimeFormat.kt            12/24-hour formatting
  data/db/DatabaseHelper.kt
  data/model/City.kt, PrayerTime.kt
scripts/fetch_mara.py      yearly data import
```

## License

Code is released under the [MIT License](LICENSE). The prayer time data comes from
mara.gov.om and is not covered by it.
