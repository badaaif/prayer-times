Create an elegant and user-friendly Android application that displays Islamic prayer times for the year 2025 using an existing SQLite database. The database has two tables: `cities` and `prayer_times`, structured as follows:

### Database Schema:

**Table: cities**
- `id`: INTEGER, primary key
- `mara_id`: INTEGER
- `name_arabic`: VARCHAR
- `name_english`: VARCHAR

**Table: prayer_times**
- `id`: INTEGER, primary key
- `city_id`: INTEGER (foreign key referencing `cities.id`)
- `date`: DATE
- `fajr`: TIME
- `sunrise`: TIME
- `dhuhr`: TIME
- `asr`: TIME
- `maghrib`: TIME
- `isha`: TIME

### App Functional Requirements:

- **Main Screen:**
  - Display prayer times (`Fajr`, `Sunrise`, `Dhuhr`, `Asr`, `Maghrib`, `Isha`) clearly for the user's currently selected city.
  - The default display shows prayer times for the current system date.
  

- **Navigation:**
  - Allow users to select a specific date (calendar or date picker) to view prayer times for that date.
  - Enable easy switching between different cities from the database.

- **City Management:**
  - Provide functionality to mark/unmark cities as favorites.
  - Enable quick switching between favorite cities through a simple dropdown or toggle.

- **Design & UX:**
  - Single-screen layout with elegant, minimalist design principles.
  - Utilize smooth transitions and animations for switching dates and cities.
  - Clear Arabic and English city names shown.
  - Consider day/night themes for better readability and user comfort.

### Technical Considerations:
- Efficiently query the SQLite database to minimize load times.
- Cache previously viewed dates and cities to enhance performance.
- Ensure robust error handling, e.g., if data for a city or date is missing.
- Maintain compatibility with recent Android SDKs, targeting modern Android devices.
- Should support arabic and english 

### Deliverables:
- Complete source code in Kotlin or Java (preference for Kotlin).
- Clear documentation on database integration and app deployment.
- Comprehensive testing across multiple Android devices and screen sizes.


The current project doesn't have any activities. Don't change anything in gradle files. If you want to add anything in gradle files you should ask first.
Build the app on top of the current project.