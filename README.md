# ردپا (Radpa) — Persian hiking & mountaineering app for Android

Package `com.sivr.radpa` · versionName 0.3.1 / versionCode 4 · minSdk 26 · target/compile 36 · RTL Persian UI.
Plain framework Java (no AndroidX, no Gradle, no native code). Target device: Realme C67 (Android 14).

## Rebuild
```
sh build.sh            # runs host unit tests first, then aapt2 → javac → R8 → align → apksigner
sh test/run.sh         # host-JVM tests only (pure logic in com.sivr.radpa.core)
```
Output: `dist/radpa-0.3.1.apk` (same signing key as 0.1.0–0.3.0, installs over them; DB migrates v1→v2→v3 in place, additive only; 0.3.1 has no DB change). Toolchain (aarch64 sandbox): `/workspace/work/android` — aapt2 `armtools/build-tools/aapt2`,
JDK `jdk/`, `plat/android-36/android.jar`, d8/R8 + apksigner from `bt/android-16`. `tools/align.py` does zip alignment.

Signing: the key is referenced by path only. `build.sh` uses `SIGN_KS=/workspace/work/signing/sivr-release.jks` if it exists,
otherwise `/workspace/work/bookee/signing/sivr-release.jks` (same keystore), alias `sivr`, password file `.pass` beside it.
Override with `SIGN_KS=… SIGN_PASS=… SIGN_ALIAS=…`.

To bump the version, edit `VERSION_NAME` / `VERSION_CODE` in `build.sh` and `BuildInfo.java` (the «دربارهٔ ردپا …» row in `MoreScreen` reads `BuildInfo`; `AboutActivity` reads the real version from the package).

## Layout
- `src/com/sivr/radpa/core/` pure Java, host-tested: Jalali calendar, Persian digits, geodesy (distance, DMS, UTM, distance-to-polyline),
  TrackStats (distance / moving time / ascent-descent with smoothing + hysteresis), GPX read/write (incl. wpt type/sym/desc), sunrise/sunset
  (+ civil twilight, horizon dip), tile math, procedural contour lines, SOS SMS text, Morse timing.
  Phase 2: `Stats` (Jalali month/year aggregation, records, peaks), `Checklists` (gear templates), `Json` + `Weather` (Open-Meteo
  parsing, wind chill, hazard), `FallLogic` (fall / inactivity state machine), `Baro` (barometric altitude, circular smoothing), `WptKind`.
- `src/com/sivr/radpa/ui/` design system: `T` = the one palette (4 combos: dark / light "paper" × normal / high contrast, chosen in «بیشتر ← ظاهر»,
  `T.apply` resolves mode + system night mode; colour fields are non-final so nothing is inlined), type scale `FS_*`, spacing `S1…S7/GUTTER`,
  chamfer cuts `R_*`, `T.line()` (thicker in HC); `ContourRule` (notebook section divider), `DialogBg`; chamfered surfaces, own Path icon set, contour backgrounds,
  instrument readouts, elevation chart, sliders/toggles/segmented, bottom nav with hexagon record button, hold-to-confirm button.
- `src/com/sivr/radpa/map/` own tile map view, tile sources, SQLite tile cache, loader, region downloader, map thumbnails.
- `src/com/sivr/radpa/` activities, tab screens, recording service, location hub, safety (SMS, return alarm, signals), DB.
- Phase-2 screens: `StatsActivity`, `ChecklistsActivity`/`ChecklistActivity`, `CompassActivity`, `AltimeterActivity`, `SunActivity`,
  `WaypointsActivity` (+ `Waypoints` editor/detail), `WeatherActivity` (+ `WeatherSvc` cache), `HealthActivity`, `FallAlertActivity`;
  `FallMonitor` and `StepMonitor` are `SafetyMonitor`s registered in `App`; `Health` wraps the Android 14 framework Health Connect API.
- Phase-3 core (host-tested): `Peaks` (bundled `assets/peaks/iran_peaks.json`, 30 sourced peaks; Persian-aware search, validation), `Training`
  (progressive plan generator), `Money` (Toman/Rial formatting & parsing, totals), `Backup` (.radpa manifest, path whitelist, prefs JSON).
- Phase-3 screens: `PeaksActivity` / `PeakActivity` (+ `PeakLib`, `ui/PeakRow`, `ui/AltLadder`), `TrainingActivity` (+ `Train` DB helper),
  `BudgetActivity` (+ `Expenses` editor shared with the trip page), `BackupActivity`, `OnboardingActivity`, `AboutActivity`;
  `Reminders` (daily training + monthly backup notifications, re-armed by `ReturnAlarm.Boot` on boot/app update). Data tooling for peaks: `tools/peaks/`.
- `test/CoreTest.java` (71 assertions) + `test/Phase2Test.java` (373) + `test/Phase3Test.java` (405).
- `assets/fonts/` Vazirmatn Regular/Medium/Bold (SIL OFL 1.1).

Visual QA harness (not shipped): `sh tools/render/render.sh` — an AWT-backed `android.graphics`/`View` shim that renders the real custom
Views (`T`, `Icons`, `BottomNav`, charts, compass, ladder, sun arc, toggles…) to PNG in all four palettes (`tools/render/harness/Harness.java`, output `tools/render/out/`).

See `NOTES-PHASES.md` for what is done, what is pending, and the database schema.
