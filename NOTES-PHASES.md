# Radpa — phase notes

## Phase 1 (0.1.0) — DONE (built, unit-tested on host; NOT yet tested on a device)

### Recording
- Foreground service `RecordService` (type `location`), partial wake lock, persistent notification (distance, ascent/descent,
  altitude, time, remaining route distance) with Pause/Resume and Stop actions.
- Start / pause / resume / stop (stop = long-press). Works with screen off while the FGS runs.
- Live: distance, moving time, total time, current and average speed, altitude, total ascent/descent, live elevation profile, GPS accuracy + satellites, sunrise/sunset.
- Noise handling (`core/TrackStats`): reject fixes with accuracy > 30 m or vertical accuracy > 30 m, reject speed spikes > 60 m/s,
  4 s position EMA + accuracy-scaled jitter radius before distance accrues, 12 s altitude EMA + 5 m hysteresis for ascent/descent.
- Altitude converted to mean sea level: Android 14 `AltitudeConverter`, else NMEA GGA altitude, else raw GPS.
- Crash safety: every fix (acc ≤ 50 m) streams into SQLite. On START_STICKY restart, or next app launch, the trip is rebuilt by replaying its points (deterministic).
- Permission flow: fine location → notifications (13+) → optional "Allow all the time" explanation → GPS-on check. Battery-optimisation banner + Realme guide screen.

### Map
- Own `MapView`: pan, fling, pinch-zoom, two-finger rotate (after 14° threshold), double-tap zoom, +/- buttons (glove friendly), follow / heading-up (compass) mode, north arrow (tap = north up), scale bar, attribution.
- Sources: OpenTopoMap (default, max z17), OSM standard, custom URL template ({s} {z} {x} {y} {-y}). User-Agent `Radpa/0.1 (Android)`.
- Disk cache `tiles.db` (src,z,x,y,blob,pinned). Browse tiles evicted LRU above 250 MB; region tiles pinned. Parent-tile fallback while loading. "Offline only" switch. Night (inverted, hue-restored) map filter.
- Region download: frame on the map, zoom range slider, tile count and MB estimate, ≤ 60 000 tiles, throttled ≈ 8 tiles/s, 3 retries,
  pause/resume (resumes by skipping stored tiles), list/delete (delete keeps tiles still used by other regions).
  Bulk download is disabled for tile.openstreetmap.org (OSM tile policy) — OpenTopoMap or custom only.
- Overlays: position + accuracy circle + heading wedge, recorded track, followed route, waypoints (long-press map → save point / copy coordinates / distance & bearing).

### GPX
- Import: SAF (`ACTION_OPEN_DOCUMENT`) and VIEW/SEND intents (.gpx from file managers / Telegram). Parses trk/trkseg/rte/wpt, ele, time, names (CDATA, entities). Stored as a route + waypoints.
- Follow route: remaining distance; off-route alert when distance > configurable threshold (default 50 m, plus half the GPS accuracy) for > configurable time (default 30 s) → vibration + alarm-usage notification sound; repeats every 2 min while off route; works in background while recording.
- Export any trip to GPX 1.1 (segments, ele, time, waypoints) via `ACTION_CREATE_DOCUMENT` or share (own content provider).

### Logbook (دفترچه)
- Trip list with contour-styled rows, summit altitude, sparkline, difficulty ridges; totals header; manual entries.
- Trip page: peak name, Jalali date picker, companions, notes, difficulty 1–5 (custom ridge scale), photos (gallery multi-select or camera; downscaled, EXIF-rotated, thumbnails, in app storage), stats, elevation chart with scrub, offline map preview from cached tiles, 3D view, GPX save/share, delete.

### 3D route view
- GLES 2.0: track polyline coloured by elevation or slope, ground grid, track shadow, translucent curtain, vertical drop lines, start/end/highest markers, MSAA if available.
- Exaggeration slider ×1–×5, drag to rotate/pitch, pinch zoom, auto slow spin (pauses 3.5 s after touch), legend.

### Safety (ایمنی)
- SOS: hold 3 s → 5 s cancel countdown → SMS (multipart, UCS-2) to all emergency contacts with decimal + DMS coords, altitude, accuracy, Jalali time, fix age, Google Maps / OSM / geo: links. Waits up to 20 s for a fresh fix, else last known (hub → LocationManager → saved). Result dialog with "call 112" and "send again". Delivery status notifications.
- Contacts: pick from phone (`ACTION_PICK`, no READ_CONTACTS needed) or manual; tap a contact = test SMS.
- 112 / 115 buttons: `ACTION_DIAL` by default, `ACTION_CALL` if the user enables direct calling (requests CALL_PHONE).
- Big coordinates screen: decimal, DMS, UTM, altitude, accuracy, fix age; keep screen on, max brightness; Persian/Latin digit switch; copy / send by SMS app.
- Return-time alarm: exact alarm (`setAlarmClock`) → full-screen alarm activity + alarm-channel notification ("I'm OK" / +30 min). If not acknowledged within the grace period (default 30 min, 10–120 configurable) → "overdue" SMS with last coordinates to all contacts. Re-armed after reboot.
- SMS breadcrumbs: every 30 or 60 min to one chosen contact while recording.
- Signals: torch SOS in Morse (220 ms unit), full-screen white/red SOS flashing in sync, generated ≈3.15 kHz warbling whistle (AudioTrack, alarm stream at max volume, 3 blasts + pause).
- Phase-2 hook: `SafetyMonitor` interface + `SafetyMonitor.Registry.MONITORS`; RecordService calls onStart/onFix/onPause/onResume/onStop.

### Settings (بیشتر)
- Map source, regions, clear browse cache; routes, GPX import; off-route distance (20–200 m) and delay (10–120 s); grace period; direct-call toggle; battery guide; units fixed metric; about/attributions.

## Phase 2 (0.2.0) — DONE (built, host-tested; NOT yet tested on a device)
All new tools live in a 2-column tile grid at the top of «بیشتر».
- **Stats & records** (`StatsActivity`, `core/Stats`): totals; chamfered bar chart (RTL, tap a bar) of km or ascent for the last 12 Jalali
  months or per Jalali year (month = local Jalali month of `date_ms`); records: longest distance, longest duration, highest point, most ascent;
  peaks list = unique normalised logbook titles («قلهٔ توچال از دربند» → «توچال»; Arabic ي/ك folded) with count and best altitude/date.
- **Gear checklists** (`Checklists*`, `core/Checklists`): templates هایک یک‌روزه / زمستانی / چندروزه / دماوند (categories, 27–37 items each);
  create from template or blank, tick, long-press edit/delete, add item/category, reset ticks, rename, delete, attach to a trip (also from the trip page), progress bar.
- **Compass** (`CompassActivity`, `ui/CompassView`): rotation vector (fallback accel+mag), remap when held upright, circular low-pass
  (τ≈0.22 s), true north via `GeomagneticField` declination (toggle magnetic), calibration banner from magnetometer accuracy, heading accuracy
  from rotation-vector values[4], bearing lock, navigate-to-waypoint (distance, bearing, altitude difference, turn hint, haptic tick when aligned).
- **Altimeter** (`AltimeterActivity`, `core/Baro`): barometer if present — auto-calibrated from a GPS fix with vertical accuracy ≤ 10 m
  (re-calibrates after 6 h unless manual), manual “known altitude”, reset to ISA; else GPS altitude (MSL if converted). Source always shown; pressure trend.
  Recording still uses GPS altitude only.
- **Sun** (`SunActivity`, `ui/SunArcView`): sunrise/sunset, civil dawn/dusk (zenith 96°), solar noon, day length, remaining daylight
  (red < 1 h) for current position / waypoint / trip high point and any Jalali date (picker + prev/next day).
- **Waypoints** (`WaypointsActivity`, `Waypoints`): kinds چشمه/پناهگاه/جای کمپ/خطر/دید/دیگر with own icons (new: DANGER, EYE; reuse SPRING,
  SHELTER, TENT, FLAG), name, note, optional photo (gallery/camera, stored in files/photos as wp_*), altitude; list with filter chips and live
  distance/bearing, detail sheet → navigate (compass), show on map, edit, delete; map long-press and the record screen open the editor;
  standalone waypoints always drawn on the map with kind icons. GPX: export writes `<desc><sym><type>`; import maps type/sym/name (Garmin/Wikiloc
  style) to kinds; waypoint-only GPX import/export from the manager.
- **Mountain weather** (`WeatherActivity`, `WeatherSvc`, `core/Weather`, `ui/WeatherChart`): Open-Meteo forecast (no key) with
  `elevation=` (peak/waypoint/trip/GPS altitude, editable), hourly temp, wind/gusts/direction, precipitation/snow, freezing level, cloud, WMO code,
  wind chill (EC/NWS formula); 3/7-day list with caution/danger badges, hourly chart + 3-hourly table; last JSON cached per ~1 km/50 m key in
  `weather_cache`, shown offline with timestamp; auto-refresh if cache > 1 h.
- **Health** (`Health`, `HealthActivity`, `HealthRationaleActivity`, `StepMonitor`): Android 14+ framework Health Connect — READ_STEPS,
  READ_HEART_RATE, READ_DISTANCE, WRITE_EXERCISE requested with the normal runtime-permission call (fallback button opens HC's manage screen).
  On trip end (and on opening a trip without data) aggregates steps + BPM avg/min/max for start..end into trips columns; "write" inserts an
  `ExerciseSessionRecord` (HIKING, clientRecordId radpa-trip-<id>, no duplicates) manually or automatically (toggle). Fallback: TYPE_STEP_COUNTER while
  recording (ACTIVITY_RECOGNITION), paused time excluded, saved as steps_src='sensor'. Manifest has the rationale activity
  (`androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE`) and the `VIEW_PERMISSION_USAGE`/`HEALTH_PERMISSIONS` activity-alias.
- **Fall / inactivity** (`FallMonitor`, `FallAlertActivity`, `core/FallLogic`): runs only while recording (suspended while paused), accelerometer
  25 Hz on a background thread. Impact: |a| > 3 g, 1.5 s settle, then 15 s with std(|a|) < 1.2 m/s²; resumed movement cancels; ignored for 60 s
  after GPS speed > 12 m/s. Inactivity: no GPS displacement > max(25 m, 1.5×acc) and no body movement (2 s std > 1.5 m/s²) for N min (5–60, default 10).
  Alert: alarm stream at max volume + vibration, full-screen «خوبی؟» (over lock screen via full-screen-intent notification) with 60 s ring;
  «خوبم», «خوبم — ۳۰ دقیقه استراحت» (inactivity snooze), «SOS همین حالا». Timeout → `Sms.sendAll(kind "fall")` with fresh fix (≤ 20 s).
  Settings in «بیشتر ← تشخیص سقوط و بی‌حرکتی» (default ON), including a test button that never sends SMS. Events: fall_alert / fall_ok.

## Known limits / untested (no device available)
- Nothing has run on a real phone yet: layouts, GPS behaviour on the Realme C67, Realme background killing, SMS sending, full-screen alarm, torch, GL view are untested.
- Barometer not used (C67 likely has none); GPS altitude only. Elevation gain accuracy depends on GPS vertical noise.
- Geoid correction relies on Android 14 AltitudeConverter / NMEA; on other phones altitude may be ellipsoidal (≈ ±20 m offset in Iran).
- Off-route alert and breadcrumbs run only while recording (they live in the recording service).
- Overdue SMS uses the last saved fix if the phone cannot get a fresh one in the background (no FGS running).
- Map rotation does not rotate labels in raster tiles (inherent to raster). No vector maps, no hillshade.
- Camera capture relies on the camera app honouring EXTRA_OUTPUT with our content provider.
- The app was built without screenshots; visual QA is pending on device.
- Phase 2 untested on device: Health Connect permission dialog & reads/writes, compass accuracy/remap, barometer (C67 probably has none → GPS path),
  fall thresholds in real falls/jumps (possible false alarms on hard jumps followed by standing still 15 s), full-screen alert over the lock screen,
  step counter on Realme, Open-Meteo live fetch (sandbox IP was rate-limited; parser tested against a fixture of the documented format).

## Phase 3 (0.3.0) — DONE (built, signed, host-tested; NOT yet tested on a device)
New tiles in the «بیشتر» grid: قله‌های ایران · برنامهٔ تمرین · هزینه‌ها · پشتیبان‌گیری; «دربارهٔ ردپا» row opens the About screen.
- **Peaks library** (`PeaksActivity`, `PeakActivity`, `PeakLib`, `core/Peaks`, `assets/peaks/iran_peaks.json`): 30 Iranian peaks, offline. Summit
  coords from OSM cross-checked with Wikipedia/Wikidata; elevation = value ≥2 sources agree on (±15 m) else median with range (shown as «≈» and
  «بازهٔ منابع»); routes/shelters only where a source states them, each with its source URL. List: search (Persian letter folding, «قله/کوه»
  prefixes, English, province), province chips, sort by height/alphabet, conquered count + bar. Detail: elevation readouts + per-source values
  + coordinate disagreement, distance from last fix, altitude ladder with shelters, routes, shelters (tap = show on map), season/hazards/notes,
  sources (tap = browser) + last-checked date + licence + disclaimer «اطلاعات راهنماست؛ قبل از برنامه از منابع محلی و هلال احمر بپرسید».
  Actions: sun (SunActivity with the peak as place), weather (Open-Meteo at summit elevation), show on map (`MapScreen.focusPt`, peak icon),
  training plan for this peak, «فتح کرده‌ام» (peak_log; links the latest logbook trip by peak_id or normalised title).
  Stats: new section «قله‌های فتح‌شدهٔ کتابخانه» (count/total, progress, highest, list → peak page).
- **Training** (`TrainingActivity`, `Train`, `core/Training`): target = library peak or manual altitude, Jalali target date, level
  مبتدی/متوسط/حرفه‌ای. Weeks run Saturday→Friday (long pack hike Friday); phases پایه/ساخت/اوج/کاهش بار, recovery week every 4th (≥8-week plans),
  ≤24 weeks (longer horizons start 24 weeks before), >4000 m adds acclimatisation sessions + altitude advice. Generic numbers only; no body data
  used or stored; physician note on setup and plan screens. Today / this week / all weeks (expand), tick sessions, advice, new/delete plan.
  Daily reminder (06/07/08/18/20 h, inexact `setWindow`, skipped on rest days or when ticked), re-armed after boot and app update.
- **Budget** (`BudgetActivity`, `Expenses`, `core/Money`): amounts stored in Toman; display Toman or Rial (×10) with Persian digits and «٬»;
  categories حمل‌ونقل/غذا/اقامت/وسایل/مجوز/دیگر; month/year/total, gear total, 6-month bar chart, per-category bars (tap = filter), list
  (tap edit, hold delete). Editor: amount (digits as typed, grouped Persian echo + compact «۱٫۲ میلیون»), category chips, note, Jalali date,
  optional trip link, «خرید وسیله» + item name. Trip page: «هزینه‌ها» section (total, up to 8 rows, add). Deleting a trip unlinks its expenses.
- **Backup/restore** (`BackupActivity`, `core/Backup`): one `.radpa` zip — manifest.json first, prefs.json, db/radpa.db (VACUUM INTO on API 30+,
  else WAL checkpoint + copy), files/photos/*, files/gpx/*, optional tiles/tiles.db (off by default). Save via ACTION_CREATE_DOCUMENT or share
  (files/share via own provider). Restore via ACTION_OPEN_DOCUMENT: manifest checked (format/version/db version/whitelisted paths), summary +
  «جایگزین کن» confirmation, refused while recording; staged extraction with per-entry size checks and canonical-path check; DB integrity
  probe; swap DB/photos/gpx/(tiles)/prefs (return-alarm state and fx_* last fix are not restored/overwritten), photo paths re-pointed, then app
  task restarted in-process. Monthly reminder (30 days after last backup, then weekly nudges).
- **Onboarding** (`OnboardingActivity`, 5 pages: intro/privacy, location permission, notifications + Realme battery guide, safety, offline &
  new tools) replaces the old first-run dialog; re-openable from About. **About** (`AboutActivity`): version from the package, credits/licences
  (OSM ODbL, OpenTopoMap CC-BY-SA + SRTM, Open-Meteo CC BY 4.0, Vazirmatn SIL OFL 1.1, Wikipedia CC BY-SA / Wikidata CC0), privacy, disclaimer.
- **GPS interval** 1/5/10 s («بیشتر ← GPS», `LocationHub.GPS_SEC`, applied live via `LocationHub.restart()`); TrackStats is time-aware so
  distance/moving time stay valid at 5–10 s.
- New notification channel `remind` (یادآوری‌ها). `MY_PACKAGE_REPLACED` added to the boot receiver (re-arms return alarm + reminders after updates).
- **No new permissions** in 0.3.0.

### Phase 3 known limits / untested (no device)
- Nothing in Phase 3 has run on a phone: layouts of the new screens, reminder delivery on Realme (inexact alarms may be delayed/killed by
  battery optimisation), SAF create/open on the C67, share of the .radpa file, restore + in-process restart, VACUUM INTO path.
- Restore while the map's tile loader is busy could briefly race with the tiles.db swap (only when a backup includes tiles).
- Backup files are not encrypted (they contain emergency contacts and tracks) — stated in the UI.
- Peaks data is a 30-peak snapshot checked 2026-12-17; shelters/routes are sparse where sources are thin.
- Training phase labels for a saved plan are re-derived from (elevation, level, weeks) — deterministic, but would drift if `core/Training` changes.

## 0.3.1 — visual polish + theming — DONE (built, signed, host-tested, custom Views rendered headlessly; NOT yet tested on a device)
- **Themes** («بیشتر ← ظاهر»): تیره / روشن / خودکار (system night mode) + toggle «کنتراست بالا» → four palettes in `ui/T`
  (night notebook; day notebook = warm paper `#F1E8D4`, sepia labels, burnt-orange accent, ink text; HC dark = pure black, HC light = pure white,
  text ≥ 15:1, borders/lines ×1.5, icon strokes ×1.25). Prefs `theme_mode` (0 dark, 1 light, 2 auto) / `theme_hc` in the `radpa` prefs.
  Switching calls `BaseAct.applyTheme` → recreate now; activities behind compare `T.GEN` on resume and recreate; MainActivity (configChanges uiMode)
  follows system dark mode live; current tab and the «بیشتر» scroll survive. Activity theme `Radpa` / `RadpaLight` set before `super.onCreate`
  (system widgets: EditText handles, NumberPicker), status/nav bar colours + light/dark bar icons per palette (API 30 insets controller, else flags).
- All colours routed through `T` (new roles: TOPO/TOPO2 contours, ON_ACCENT, ON_RED, NAVBAR, SHADOW, ALARM_BG, SHADE, MAP_ATTR_*); map casings,
  scale bar, region dim, map thumbnails, 3D GL clear colour + marker centres, compass, charts, ladder, sun arc, alarm screens follow the theme.
  Night map filter only applies in the dark theme; light theme shows tiles unfiltered (dark theme keeps the slight glare dim).
- Design tokens: type scale `FS_*`, spacing `S1…S7`/`GUTTER`, chamfer cuts `R_S/M/L/XL`; one-off sizes in screens normalised to the scale.
- Notebook touches: section headers = orange index tick + sand label + `ContourRule` (two fading isolines); same rule under every scaffold
  header and the logbook header; dialogs on `DialogBg` (contour band at the top) with tick + title; themed in-window notice replaces Toast
  (falls back to Toast if the activity is finishing).
- Touch targets: back button 48dp (shared `BaseAct.backButton`, content description «بازگشت»), Toggle 56×48 (50×30 drawn), Segmented/Slider 48dp,
  chips 48dp touch / 40dp drawn, icon buttons ≥48, inputs ≥48 with accent border on focus; press feedback (ripple + 2% sink) on buttons.
- RTL: Gravity.START/END instead of RIGHT/LEFT, map controls use marginStart, dialog buttons at END; activity transitions slide from the left
  (RTL forward) and back out to the left; 150 ms cross-fade between tabs.
- Digits: elevations/values via `Fa.grp` («۵٬۶۱۰») everywhere in the UI, version shown as «۰٫۳٫۱», licence numbers in Persian digits.
- Fixes: altitude-ladder shelter label collided with the base-altitude label; compass sub-label overlapped dial numerals; empty logbook uses `Ui.empty`.
- **No new permissions, no DB change**; tests unchanged (71 + 373 + 405 pass).

### 0.3.1 untested (no device)
- Real look on the C67 screen (TextView layout, line wrapping, ScrollView behaviour) — only custom Views/drawables were rendered via the AWT shim
  (text shaping by Java2D, not Android's; close but not identical). Recreate-on-theme-switch flow, bar icon tint, edge-to-edge on Android 15+,
  window transition animations, NumberPicker divider colour in the light theme, in-window notice placement over the IME.
- Cold start always shows the dark window background for a frame before the light theme applies (theme is a user pref, not a resource qualifier).

## Phase 4 — ideas
- Barometric altitude inside recording (trackpoints.src=1), food checklists, waypoint photos in GPX export, map tap on a waypoint icon,
  more peaks + GPX routes per peak, encrypted backups, budget per-trip share/split.

## Database schema (radpa.db, version 3) — extend additively in `Db.onUpgrade` (fresh installs run v1 DDL + every upgrade step)
| table | columns | notes |
|---|---|---|
| trips | id, title, status('rec','paused','done'), start_ms, end_ms, paused_ms, pause_start, segment, distance_m, moving_ms, total_ms, ascent_m, descent_m, max_ele, min_ele, date_ms, companions, notes, difficulty(0–5), route_id, return_ms, peak_id, created_ms, updated_ms, extra(JSON) | peak_id reserved for the Phase-3 peaks library; extra = free JSON for small additions |
| trackpoints | id, trip_id, seg, t, lat, lon, ele(MSL), acc, vacc, speed, bearing, src | index (trip_id,id); src reserved (0=GPS, future: baro/fused) |
| photos | id, trip_id, path, thumb, t, lat, lon, caption | files in files/photos |
| routes | id, name, file, imported_ms, length_m, ascent_m, n_points, source | original GPX kept in files/gpx |
| route_points | route_id, seq, lat, lon, ele | PK(route_id,seq) |
| waypoints | id, route_id, trip_id, name, kind, lat, lon, ele, t, note, photo(v2) | kind: spring, shelter, camp, danger, view, other (legacy generic/user = other); both ids NULL = standalone |
| contacts | id, name, phone, sort, breadcrumb | emergency contacts |
| regions | id, name, src, url, north, south, east, west, zmin, zmax, total, done, failed, bytes, status, created_ms | status: queued/running/paused/done/partial |
| events | id, t, kind, trip_id, lat, lon, detail | safety/audit log: sos, overdue, crumb, sms_ok/fail, off_route, return_set/ack, resume_after_kill, fgs_fail |
| kv | k, v | spare key/value store for later phases |
| trips (v2 cols) | steps, steps_src('hc'/'sensor'), hr_avg, hr_min, hr_max, hc_written | health per trip |
| checklists (v2) | id, name, template, trip_id, created_ms, updated_ms | template = core.Checklists id |
| checklist_items (v2) | id, list_id, cat, text, done, sort | index (list_id, sort) |
| weather_cache (v2) | k, name, lat, lon, ele, t, json | k = core.Weather.key (2-decimal lat/lon + elevation/50 m) |

| peak_log (v3) | peak_id PK, done_ms, trip_id, note | conquered library peaks (core.Peaks id) |
| training_plan (v3) | id, name, target_ele, peak_id, target_ms, start_ms, level, weeks, advice, created_ms, active | start_ms = local midnight of first Saturday; one active |
| training_session (v3) | id, plan_id, week, day(0=Sat), kind, title, detail, minutes, ascent, pack_kg, done, done_ms | index (plan_id, week, day) |
| expenses (v3) | id, t, amount(Toman), cat, note, trip_id, gear, gear_name, created_ms | index t, trip_id |

tiles.db (separate): tiles(src, z, x, y, data BLOB, ts, pinned, size) PK(src,z,x,y), index (pinned, ts).

Peaks themselves are not in SQLite: they ship as `assets/peaks/iran_peaks.json` (rebuilt by `tools/peaks/build_peaks.py`).
