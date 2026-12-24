#!/usr/bin/env python3
"""Fetch one year of prayer times from mara.gov.om into the bundled database.

Usage: python3 scripts/fetch_mara.py YEAR [DB]
DB defaults to app/src/main/assets/prayer_times_1.db.

Source: Oman's Ministry of Endowments and Religious Affairs monthly calendar
(POST form, CityID 0-85). The site lists asr/maghrib/isha in 12-hour format;
they are converted to minutes since midnight (24-hour) before insert.
Existing rows for the same city and date are replaced.
The site omits Feb 29 in leap years; Feb 28 times are used for it. Any other missing day
is an error.

After running, bump DATABASE_VERSION in DatabaseHelper.kt so installed apps
pick up the new database.
"""
import calendar
import re
import sqlite3
import sys
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

URL = "https://www.mara.gov.om/arabic/calendar_page2.asp"
CITY_IDS = range(86)
ROW = re.compile(r"(?<![0-9/])(\d{1,2})/(\d{1,2})/(\d{4})((?:\s+\d{2}:\d{2}){6})")
DEFAULT_DB = Path(__file__).resolve().parent.parent / "app/src/main/assets/prayer_times_1.db"


def fetch(year, city, month):
    data = urllib.parse.urlencode({"year": year, "month": month, "CityID": city, "B1": "x"}).encode()
    err = None
    for attempt in range(4):
        try:
            req = urllib.request.Request(URL, data=data, headers={"User-Agent": "Mozilla/5.0"})
            html = urllib.request.urlopen(req, timeout=40).read().decode("utf-8", "replace")
            text = re.sub(r"<[^>]*>", " ", html)
            rows = []
            for d, m, y, times in ROW.findall(text):
                if int(y) != year or int(m) != month:
                    raise ValueError(f"unexpected date {d}/{m}/{y}")
                rows.append((city, f"{year}-{month:02d}-{int(d):02d}", *times.split()))
            if not rows:
                raise ValueError("no rows")
            return complete_month(rows, year, month)
        except Exception as e:  # network errors and bad pages are retried
            err = e
            time.sleep(2 * (attempt + 1))
    raise RuntimeError(f"city {city} month {month}: {err}")


def complete_month(rows, year, month):
    by_date = {r[1]: r for r in rows}
    last = calendar.monthrange(year, month)[1]
    expected = {f"{year}-{month:02d}-{d:02d}" for d in range(1, last + 1)}
    leap_day, day_before = f"{year}-02-29", f"{year}-02-28"
    if leap_day in expected and leap_day not in by_date and day_before in by_date:
        city, _, *times = by_date[day_before]
        by_date[leap_day] = (city, leap_day, *times)
    if by_date.keys() != expected:
        raise ValueError(f"wrong days: {sorted(by_date.keys() ^ expected)}")
    return [by_date[d] for d in sorted(by_date)]


def to_minutes(row):
    city, date, *times = row
    f, s, d, a, mg, i = (int(h) * 60 + int(m) for h, m in (t.split(":") for t in times))
    a, mg, i = (x + 720 if x < 720 else x for x in (a, mg, i))
    v = (f, s, d, a, mg, i)
    assert all(v[k] < v[k + 1] for k in range(5)), (row, v)
    assert 180 <= f < 420 and 300 <= s < 480 and 660 <= d < 780, (row, v)
    assert 840 <= a < 1080 and 1020 <= mg < 1200 and 1080 <= i < 1320, (row, v)
    return (city, date, *v)


def main():
    if len(sys.argv) not in (2, 3):
        sys.exit(__doc__)
    year = int(sys.argv[1])
    db = Path(sys.argv[2]) if len(sys.argv) == 3 else DEFAULT_DB

    jobs = [(c, m) for c in CITY_IDS for m in range(1, 13)]
    with ThreadPoolExecutor(4) as ex:
        chunks = list(ex.map(lambda j: fetch(year, *j), jobs))
    rows = [to_minutes(r) for chunk in chunks for r in chunk]

    con = sqlite3.connect(db)
    with con:
        con.executemany(
            "INSERT OR REPLACE INTO prayer_times"
            " (city_id, date, fajr, sunrise, dhuhr, asr, maghrib, isha)"
            " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            rows,
        )
    con.execute("VACUUM")
    assert con.execute("PRAGMA integrity_check").fetchone()[0] == "ok"
    con.close()
    print(f"{len(rows)} rows for {year} written to {db}")


if __name__ == "__main__":
    main()
