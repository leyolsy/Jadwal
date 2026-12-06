# Migration Roadmap: Jadwal (Flutter) → Kotlin + Jetpack Compose

## Active Session Cockpit

- **Target Directory**: `/home/node/Documents/Lark/Jadwal Kotlin`
- **Source Directory**: `/home/node/Documents/Lark/Jadwal` (read-only after shipping)
- **Active Phase**: Phase 9 — Self-Update, Release Packaging & End-to-End Verification
- **Phase Status**: Phase 9 in progress — automated gates passed (224 tests, `lintRelease` green, two signed release APKs); manual device checklist pending
- **Prerequisites Satisfied**: `/migread` 85/85 files, `sketch.md` verified, `/miglyze` gate passed, Phase 1 build + theme contract green, Phase 2 domain + codecs green, Phase 3 persistence + legacy migration green, Phase 4 notification/alarm engine green, Phase 5 Glance widget + background refresh green, Phase 6 repositories + boot shell + deep-link intake green, Phase 7 Home + Setup screens green, Phase 8 Edit/Timings/Library/Misc screens green, Phase 9 self-update + release packaging + test parity green
- **Immediate Next Action**: Attach a device/emulator and run the Phase 9 manual checklist (first run → import → alarms → widget/re-add → edit → library → timings → share → update check) plus the Phase 5 widget-after-reboot render
- **Resumption Guide for New Sessions**:
  1. Read this Cockpit for `Target Directory` and `Active Phase`.
  2. Confirm the phase baseline compiles: `./gradlew testDebugUnitTest`.
  3. Dispatch the phase's assigned subagents for remaining `- [ ]` tasks.
  4. Run the phase's verification command before ticking any task complete.
  5. Never edit files under `Target Directory` from the source workspace, and never run Flutter tooling from the target.

---

## Executive Plain-English Summary (TL;DR)

- **Current State**: `sketch.md` documents 50 Dart files (15,047 lines) plus a 1,023-line hand-written Kotlin layer. Complexity score is **72.5** (`50 + 1.5×6 screens + 2.0×3 models + 2.5×3 stores`), nominally Tier 2; the plan escalates to **9 phases** because four subsystems each need their own verifiable phase: the alarm/notification engine, the Glance widget, the `FlutterSharedPreferences` migration, and the byte-exact share codec.
- **Primary Paradigm Shift**: From library-free `ValueNotifier`/`ChangeNotifier`/`setState` over JSON blobs in `SharedPreferences`, to `ViewModel` + `StateFlow` over an atomic single-file `DataStore`, with alarms and the widget reading the same store instead of a Dart-written snapshot.
- **Primary Win**: The four things most likely to break quietly — alarm parity, widget freshness, legacy data, and shared-profile links — become testable Kotlin code with golden fixtures, instead of untested channel calls.
- **Biggest risk**: the app is already shipping with two APKs and a debug-keystore App Link. Release signing, `applicationId` and FileProvider authority must not change, or self-update and all deep links break for existing installs.

---

## 0. Decisions & Deviations from Source

These are deliberate, and each replaces a documented defect. Every later phase assumes them.

| # | Decision | Rationale |
|---|---|---|
| D1 | **No Room, no KSP, no serialization plugin.** Persistence is one Preferences DataStore file plus `org.json` mappers. | Every stored value in §4.4 is a document or scalar; there are no queries beyond "read all". `DataStore.edit {}` is atomic across keys in one file, which fixes the non-atomic 3-key save (§7.8-3) without codegen. Byte-exact export (§7.4) needs hand-written emitters either way. |
| D2 | **`applicationId` stays `com.example.jadwal`**, FileProvider stays `${applicationId}.fileprovider`, release keeps the existing debug keystore this cycle. | `assetlinks.json` pins the debug SHA-256; changing either silently kills `/p#…` App Links and in-place updates (§9-10, §9-11). |
| D3 | **Navigation Compose with string route constants**, no `kotlinx.serialization` nav routes. | 7 routes, one integer/one string argument. Type-safe routes would add a compiler plugin for zero behavioural gain. |
| D4 | **Deep links do not become nav destinations.** `MainActivity` parses every intake form into `DeeplinkBus`, Home consumes it once and shows the matching sheet. | Nav deep links cannot match a `#fragment`, which is the canonical `/p#payload` form. A bus also preserves the source's consume-once behaviour and keeps sheets off the back stack. |
| D5 | **`period_count` in the store stays authoritative.** The edit grid drafts its own count and persists it on save; the render window may widen to fit a timetable but never rewrites the stored value. | Resolves the source bug §7.8-15 (silently raising the count) without losing the "timetable has 11 periods" render case. |
| D6 | **Widget status is computed in Kotlin at render time.** Midnight alarm (7701) + a `updateAll` fired by each period alarm. The 5-minute `setInexactRepeating` tick (7702) is dropped. | §9-3. The period alarms already fire at exactly the moments the widget would need to re-render. |
| D7 | **Notification permission is requested after first frame, never in `init()`.** | §4.5-8, §9: cold-start permission prompts are an anti-pattern and currently unconditional. |
| D8 | **All 10 `ColorScheme`s are checked in as literals**, generated once by `tools/gen_schemes.py` from the Flutter theme. | §9-17. Running OKLCH/`fromSeed` at startup costs frames and drifts from the shipped palette. |
| D9 | **`onAction` and `onPrimaryContainer` use corrected per-accent tables**, not the luminance threshold. | §2.1 a11y defect: white-on-gold is 2.63:1. A unit test enforces ≥4.5:1 across all 10 schemes. |

**Deliberately not ported**: widget `loading` state (never written, §8.3), the 7702 5-minute tick, `getInitialDeepLink`'s cached-replay path (replaced by D4), Dart `String.hashCode` clipboard dismissals (re-based to SHA-256, dismissals reset once), `PeriodVisuals`' dead `period` argument, and `flutter.*` global dependency pins.

---

## 1. Cross-Stack Architectural Mapping

**Target Stack Archetype:** Modern Lightweight — first-party Android APIs, manual DI, no code generation. One module and one store writer make the heavier alternatives unnecessary; the risky contracts are byte formats, not schemas.

| Component / Layer | Source (Flutter + hand-written Kotlin) | Target (Kotlin + Compose) | Rationale |
|---|---|---|---|
| Root shell | `main.dart` blocking pre-`runApp` chain | `JadwalApplication` + `BootViewModel` → `StateFlow<BootState>` + `SplashScreen` keep-on | No disk I/O before first frame (§4.5-1) |
| Design tokens | `primitives.dart` → `relational_colors.dart` → `relational_theme.dart` | `Primitives.kt` → `ColorSchemes.kt` (10 literals) → `JadwalColors` CompositionLocal | Same two tiers, no runtime color math (D8) |
| Typography | `fontFamily = Geist` + ~60 inline `TextStyle`s | `Type.kt` single `FontFamily` source, `JadwalType` recipe object | Kills hardcoded sizes in widgets (§2.3 defect) |
| State | `ValueNotifier` (theme/accent), `ChangeNotifier` (edit), `setState` (rest) | `ViewModel` + `StateFlow<UiState>`, `SharedFlow<Effect>` | Lifecycle-safe, survives rotation |
| Event dispatch | Direct notifier/screen calls | Sealed `UiEvent` per screen | Single ingestion point, testable |
| Persistence | 12 `SharedPreferences` JSON blobs, non-atomic | One Preferences `DataStore`, `edit {}` transactions | D1; fixes §7.8-3 |
| Legacy data | `FlutterSharedPreferences` XML | One-shot migration reader → DataStore, quarantine on failure | §9-5 |
| Alarms | `flutter_local_notifications` `zonedSchedule` + `cancelAll()→recreate` | `AlarmManager` + own receivers, per-ID diff under `Mutex` | §9-1, §9-2, §4.5-10 (no zero-alarm window) |
| Widget | Dart writes a JSON snapshot; native Glance reads prefs | Glance reads the store, computes state in Kotlin | §9-4 |
| Navigation | Navigator 1.0 `push` / `pushReplacement` / `pop(bool)` | Nav Compose `NavHost`, 7 routes, repository-driven reload | 3 of 4 boolean results become observable state |
| Deep links | `MainActivity.handleDeepLink` → method channel | `DeeplinkBus` (`Channel`, consume-once) | D4 |
| Files | `file_picker`, `share_plus`-style channel methods | SAF `OpenDocument`, `FileProvider`, `MediaStore` | Platform APIs, no dependency |
| Update check | `dart:io` `HttpClient` + channel APK install | `HttpURLConnection` + `DownloadManager` + `PackageInstaller` intent | §8.1 preserved byte-for-byte in behaviour |
| Tests | 10 Dart files (1,126 lines), native layer untested | JUnit4 + Robolectric + Compose UI test + golden fixtures | §10 + §9-21 |

### 1.1 Alternatives Considered & Translation Friction

| Decision | Selected | Alternatives Considered | Rationale | TFI |
|---|---|---|---|:---:|
| Persistence | Preferences DataStore | Room 2.6, SQLDelight 2.0 | One document per concern, no queries; atomic multi-key `edit {}` | Tier 2 |
| DI | Manual `AppContainer` | Hilt 2.5x, Koin 4.x | One module, constructor injection only; no KSP/codegen | Tier 1 |
| JSON | Hand-written `TimetableJson` + `org.json` | kotlinx.serialization, Moshi | Byte-exact emitter, unknown inner-key preservation | Tier 2 |
| Alarms | `AlarmManager` + own receivers | WorkManager, `flutter_local_notifications` | Exact start times and per-ID diff without a zero-alarm window | Tier 2 |
| Widget | Glance 1.2 reading the store | RemoteViews, Dart-written snapshot | Same Compose model; state computed at render | Tier 2 |
| Navigation | Navigation Compose string routes | Type-safe routes via `kotlinx.serialization` | 7 routes, one int/one string arg; no compiler plugin | Tier 1 |
| Async | Coroutines + `StateFlow` | RxJava 3, LiveData | Suspend store reads, lifecycle-aware collection, testable | Tier 1 |
| Files | SAF + `FileProvider` + `MediaStore` | `file_picker`, `share_plus` | No dependency; authority and App Links unchanged | Tier 2 |

---

## 2. Phased Implementation Checklist

> Phases 1–5 were executed before the refined contract schema and are recorded as shipped. Phases 6–9 carry the full Producer → Implementer → Gatekeeper contract.

### Phase 1: Scaffolding, Build Configuration & Theme Engine

**Phase Status:** Complete (one manual item open: on-device theme preview)
**Prerequisites:** Phase 0 (shipping handoff complete)
**Assigned Subagents:** `miglate-scaffold`, `miglate-verify`
**Target Files:**
- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`
- `app/build.gradle.kts` (AGP 8.13, Kotlin 2.3, Compose BOM, `splits.abi`, R8, desugaring)
- `local.properties` → `sdk.dir=/home/node/android-sdk`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/values/themes.xml`, `res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`, `res/xml/filepaths.xml`
- `app/src/main/res/font/geist_{regular,medium,semibold,bold}.ttf`, `jetbrains_mono_{regular,semibold}.ttf`
- `app/src/main/java/com/example/jadwal/ui/theme/{Primitives,Accents,ColorSchemes,JadwalColors,Type,Dimens,Motion,JadwalTheme}.kt`
- `tools/gen_schemes.py`, `tools/dump_schemes.dart` (one-off, not in the build)
- `app/src/test/java/com/example/jadwal/ui/theme/ColorSchemeContractTest.kt`

**Tasks:**
- [x] 1.1 Create the single-module project with `namespace`/`applicationId` `com.example.jadwal`, JDK 17 toolchain, `minSdk 24`, `compileSdk`/`targetSdk 36`, versionCode 67 / versionName 2.10.8, core-library desugaring on.
- [x] 1.2 Wire dependencies exactly as the dependency table in §1: Compose BOM, `activity-compose`, `lifecycle-*-compose`, `navigation-compose`, `glance-appwidget`, `datastore-preferences`, `core-ktx`, `core-splashscreen`, `material-icons-extended`; test deps JUnit4, Robolectric, `kotlinx-coroutines-test`, `ui-test-junit4`, `ui-test-manifest`. Add no others.
- [x] 1.3 Configure `splits.abi` for `arm64-v8a` + `armeabi-v7a` with one versionCode, release R8 full mode + resource shrinking, and keep rules for Glance receivers and `PeriodAlarmReceiver`/`BootReceiver`/`MidnightReceiver`.
- [x] 1.4 Write `AndroidManifest.xml`: keep `singleTop`, all 5 `<queries>`, FileProvider authority `${applicationId}.fileprovider` narrowed to `external-files-path`, `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` (pick `USE_EXACT_ALARM` + `SCHEDULE_EXACT_ALARM` conditional), `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, `REQUEST_INSTALL_PACKAGES`; App Link filters for `/p` and `/profile` with `autoVerify="true"`; `jadwal://profile` custom scheme; `text/plain` send-target; `.jadwal`/`.json` view filters.
- [x] 1.5 Declare `backup_rules.xml` + `data_extraction_rules.xml` including `datastore/` and keeping `shared_prefs/FlutterSharedPreferences.xml` until migration is marked done (§8.1 of storage decision).
- [x] 1.6 Bundle Geist (400/500/600/700) and JetBrainsMono (400/600) in `res/font`; drop Newsreader, map the editorial title to Geist (§2.6-1).
- [x] 1.7 Generate the 10 `ColorScheme` literals from the Flutter theme with `tools/gen_schemes.py`; check them in. No `fromSeed`, no dynamic color, no MCU at runtime.
- [x] 1.8 Apply the corrected `onAction` / `onPrimaryContainer` tables (D9) and pin all 11 semantic slots.
- [x] 1.9 Build `JadwalColors` (13 tokens), `JadwalType` (14 recipes from §2.2), `Dimens` (spacing 4–48, radii 2–24, strokes 0.5–2.5), `Motion` (durations + `LocalMotionDurationScale` awareness), `JadwalTheme` assembly.
- [x] 1.10 Write `ColorSchemeContractTest`: exactly 10 entries; every pinned slot equals its expected hex; contrast ≥ 4.5:1 for `onAction/action`, `onPrimaryContainer/actionSubtle`, `onError/error` in all 10.
- [x] 1.11 `git init` in the target workspace with a `.gitignore` covering `build/`, `.gradle/`, `local.properties`, `*.keystore`, so phase work is committable.

**Phase Definition of Done (DoD):**
- [x] `./gradlew testDebugUnitTest` is green and `./gradlew assembleDebug` succeeds from a clean checkout.
- [x] No `Color(0x…)`, `fontSize`, `fontWeight` or `fontFamily` outside `ui/theme/` (grep check).
- [ ] Theme previews render for at least gold-light and navy-dark. *(compiled + switchable in `ThemeGalleryHost`; not yet seen on a device/emulator)*

**Phase Verification Command:**
```bash
./gradlew testDebugUnitTest --tests "*.ColorSchemeContractTest" && ./gradlew assembleDebug
```

---

### Phase 2: Domain Model, Time Grammar & Interchange Codecs

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.domain.*"`)
**Prerequisites:** Phase 1
**Assigned Subagents:** `miglate-domain`, `miglate-verify`
**Target Files:**
- `app/src/main/java/com/example/jadwal/domain/{MinuteOfDay,DayKey,Weekday,Period,Timetable,SavedTimetable,TimingProfile,BellSchedule}.kt`
- `app/src/main/java/com/example/jadwal/domain/TimetableJson.kt` (validator + emitter)
- `app/src/main/java/com/example/jadwal/domain/JadwalEnvelope.kt`
- `app/src/main/java/com/example/jadwal/domain/TimingProfileCodec.kt`
- `app/src/test/java/com/example/jadwal/domain/{MinuteOfDayTest,TimetableValidatorTest,TimingProfileCodecTest,SavedTimetableTest}.kt`
- `app/src/test/resources/golden/*.golden`

**Tasks:**
- [x] 2.1 `MinuteOfDay` value class with the exact Dart grammar (12h `^0?(\d{1,2}):(\d{2})\s*(AM|PM)$`, 24h `^0?(\d{1,2}):(\d{2})$`), `format()` emitting `h:mm AM/PM` with `%1440` wrap.
- [x] 2.2 `DayKey` enum with exactly 6 values (Friday unconstructible); `Weekday` enum for display and scheduling only (§7.8-18).
- [x] 2.3 `Period` / `Timetable` / `SavedTimetable` / `TimingProfile` as immutable data classes; times as `Int` minutes; `extras` map preserves unknown inner keys (§7.4-7); UUID ids for new entries, epoch ids accepted from imports (§7.8-4).
- [x] 2.4 `TimetableValidator`: fence stripping, outermost-object extraction, teacher aliasing (`teacher`/`teacher_name`/`teacherName`/`name`), lowercase+trim day keys, missing-day auto-heal, per-entry validation, time normalization, unknown-day quarantine warning, and the eight exact error strings from §7.4.
- [x] 2.5 `TimetableJson` emitter producing `{teacher, timetable{6 keys}}` with the five period keys in order `period, subject, classroom, start, end`, occupied cells only, UTF-8 no BOM — asserted against a golden fixture.
- [x] 2.6 `JadwalEnvelope`: `.jadwal` read/write with `format_version: 1`, 2-space indent, ISO-8601 timestamps with 3 fraction digits; numeric `createdAt` coerced not cast (§7.8-1).
- [x] 2.7 `TimingProfileCodec`: `JP\x01` compact encoder/decoder (magic, u8 name length on a codepoint boundary, u8 slot count, `period u8 / start u16 / end u16` big-endian), base64Url **unpadded**; JSON fallback base64Url **padded with `=` kept**; decoder matrix for compact / JSON / zlib / bare JSON / four textual wrappers, `null` on junk (§7.5, §7.8-12, §7.8-13).
- [x] 2.8 `BellSchedule` (9 periods + `970 + (n-10)*45` rule) and `defaultProfile(periodCount, timetable)` seeding.
- [x] 2.9 Golden tests: codec hex for a 3-slot ASCII profile and a 256-byte CJK name; round-trip parity; the 12-case decoder table; all 8 validator error strings; `activeDays` / `timeSpan` (en dash U+2013) parity.

**Phase Definition of Done (DoD):**
- [x] Codec emits byte-identical output to the Dart implementation for both golden fixtures.
- [x] Validator accepts every case from the source `json_validator_test.dart` table (`14:00→2:00 PM`, `2:00PM→2:00 PM`, `0:00→12:00 AM`, string `period`).
- [x] No `!!`, no silent `0`/`''` coercion anywhere in `domain/`.

**Phase Verification Command:**
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.domain.*"
```

---

### Phase 3: Persistence Layer & Legacy `FlutterSharedPreferences` Migration

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.data.*"` — 23 tests green; full suite 70)
**Prerequisites:** Phase 2
**Assigned Subagents:** `miglate-domain`, `miglate-verify`
**Target Files:**
- `app/src/main/java/com/example/jadwal/data/{StoreKeys,SettingsStore,TimetableStore,LibraryStore,ProfileStore,OverrideStore}.kt`
- `app/src/main/java/com/example/jadwal/data/legacy/{LegacyPrefsReader,LegacyMigration}.kt`
- `app/src/test/java/com/example/jadwal/data/{StoreContractTest,LegacyMigrationTest}.kt`

**Tasks:**
- [x] 3.1 `StoreKeys` maps the 12 legacy keys onto DataStore preferences: `timetable_json` (verbatim String), `theme_mode`, `accent_name`, `period_count`, `timing_profiles` (JSON), `active_timing_profile_id`, `saved_timetables_library` (JSON), `active_saved_timetable_id`, `finished_overrides_<day>`, `last_github_update_check_time`, plus `dismissed_clipboard_hashes` as SHA-256 strings; drop `timetable_loaded` and `widget_data` (§4.4).
- [x] 3.2 One `SettingsStore` (theme/accent/period count/update check/hashes) and one `TimetableStore` exposing `Flow<Timetable?>`; every write goes through `dataStore.edit {}` so multi-key saves are atomic (§7.8-3).
- [x] 3.3 Library and profile stores: append/update/delete by id, corrupt rows quarantined and never overwritten on read (§7.8-1, §7.8-6); reads are pure, no writes (§7.8-7).
- [x] 3.4 Override store: per-element decode, one bad entry loses one override, not the day (§7.8-16).
- [x] 3.5 `LegacyPrefsReader`: `getSharedPreferences("FlutterSharedPreferences", MODE_PRIVATE).all` on `Dispatchers.IO`, strip the literal `flutter.` prefix, quarantine unknown keys.
- [x] 3.6 `LegacyMigration`: `Mutex` + `legacy_prefs_v1` marker guard, idempotent by PK, re-runs are no-ops, clears legacy keys only after the marker is written; a corrupt `timetable_json` quarantines and leaves the app on Setup instead of losing data.
- [x] 3.7 Robolectric test writing a real `FlutterSharedPreferences` XML fixture (`flutter.` prefixed, epoch `createdAt`, one non-int override, one padded profile) and asserting the migrated store; a second run asserting zero changes; a corrupt-blob run asserting quarantine.

**Notes:** Clipboard hashes are an ordered JSON array (a Preferences string set is unordered, and the 50-entry drop-oldest rule needs order). Whole-blob corruption is copied to `quarantine_<key>` on the next write; unparsable rows stay in place. The marker is written in the same `edit` as the values, and only migrated keys are cleared from the legacy file, so quarantined/ignored keys survive.

**Phase Definition of Done (DoD):**
- [x] A legacy XML fixture migrates completely with no data loss and no double-write on re-run.
- [x] No read path performs a write (grep: no `edit` inside a `get`).
- [x] Corrupt-blob tests pass for every stored document.

**Phase Verification Command:**
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.data.*"
```

---

### Phase 4: Notification & Alarm Engine

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.notifications.*"` — 21 tests green; full suite 91; `assembleDebug` builds both ABIs)
**Prerequisites:** Phase 3
**Assigned Subagents:** `miglate-domain`, `miglate-verify`
**Phase Notes:**
- Channel creation is idempotent from the scheduler/receivers; the `Application` owner arrives in Phase 6 (6.4 calls `ensureCreated` post-`Ready`).
- `PeriodAlarmReceiver` is the single fire path; its widget `updateAll` is wired by Phase 5 task 5.5, not duplicated here.
- Exact→inexact `SecurityException` fallback is code-verified only: Robolectric 4.18 cannot force `setExactAndAllowWhileIdle` to throw while `canScheduleExactAlarms()` is true.

**Target Files:**
- `app/src/main/java/com/example/jadwal/notifications/{NotificationScheduler,ScheduleResult,WeeklyOccurrence,NotificationChannels}.kt`
- `app/src/main/java/com/example/jadwal/notifications/{PeriodAlarmReceiver,BootReceiver,TimeChangeReceiver,ExactAlarmStateReceiver}.kt`
- `app/src/test/java/com/example/jadwal/notifications/{WeeklyOccurrenceTest,SchedulerDiffTest,ChannelContractTest}.kt`

**Tasks:**
- [x] 4.1 `NotificationChannels`: create `period_reminders` (`Period Reminders`, description from §4.3, `IMPORTANCE_HIGH`, `CATEGORY_REMINDER`, colour `#D4930D`) once in `Application.onCreate`; importance is immutable after creation. *(idempotent `ensureCreated`; Phase 6 owns the `Application` call)*
- [x] 4.2 `WeeklyOccurrence`: next occurrence for `dayIndex*100 + periodNumber` using `ZonedDateTime` + `TemporalAdjusters.nextOrSame`, never in the past, `00:00–00:04` shifts the weekday back; DST-safe one-shot arming per fire (§4.5-9).
- [x] 4.3 `NotificationScheduler` singleton with `Mutex`; desired state as `Map<Id, Alarm>`; actual state read via `PendingIntent.getBroadcast(FLAG_NO_CREATE)`; per-Id diff sets/cancels/updates only. Never `cancelAll()` (§4.5-10).
- [x] 4.4 Dispatch: re-read `alarmManager.canScheduleExactAlarms()` **inside the lock**; `setExactAndAllowWhileIdle` when permitted else `setAndAllowWhileIdle`; one inexact retry on `SecurityException` (§9-1, §4.5-6).
- [x] 4.5 `ScheduleResult` sealed type (`Success`, `Partial`, `Denied`, `Invalid`), persisted as `last_schedule_result` and surfaced as the Home AppBar warning instead of being ignored (§4.5-5). *(warning surface lands in Phase 7)*
- [x] 4.6 Per-entry validation inside the day loop: one bad period produces `Partial`, never aborts the batch (§4.5-11).
- [x] 4.7 `PeriodAlarmReceiver` (notify with title `"Period N · SUBJECT"`, body `"Starts at 8:00 AM in Room 4"`, then re-arm that ID +7 days and refresh the widget), `BootReceiver` (`BOOT_COMPLETED` + `MY_PACKAGE_REPLACED` → re-arm from the store), `TimeChangeReceiver` (`TIMEZONE_CHANGED`/`TIME_CHANGED`/`DATE_CHANGED`), `ExactAlarmStateReceiver` (`SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` → reconcile). *(widget refresh wired by 5.5)*
- [x] 4.8 Test notification on id `9999`, excluded from every diff; `POST_NOTIFICATIONS` requested only from a rationale surface (D7). *(request surface lands in Phase 7)*
- [x] 4.9 Tests: 7 weekdays × hours 7–17 occurrence table; diff test with Robolectric `ShadowAlarmManager` (no cancel-all, no window where a valid alarm is absent); channel identity test; `Partial` on a malformed day entry.

**Phase Definition of Done (DoD):**
- [x] A diff against an unchanged desired set performs zero `AlarmManager` writes.
- [x] Every re-arm trigger in §4.3 is wired to exactly one entry point.
- [x] `exact_alarm` denial degrades to inexact with a visible `ScheduleResult.Denied`, never a crash.

**Phase Verification Command:**
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.notifications.*"
```

---

### Phase 5: Glance Widget & Background Refresh

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.widget.*"` — 9 tests green; full suite 100; `assembleDebug` builds both ABIs)
**Prerequisites:** Phase 3
**Assigned Subagents:** `miglate-ui`, `miglate-verify`
**Phase Notes:**
- The widget reads the raw timetable blob at render time, so a corrupt blob renders `Error` while an absent one renders `NoTimetable`.
- Midnight 7701 is armed on first widget placement, every midnight, and after boot. The 7702 repeating tick is gone.
- The provider component moved to `com.example.jadwal.widget.JadwalWidgetReceiver`; widgets placed by the shipped Flutter build are bound to the old root-package component and must be re-added once after upgrade (verify in Phase 9).

**Target Files:**
- `app/src/main/java/com/example/jadwal/widget/{WidgetState,JadwalGlanceWidget,JadwalWidgetReceiver,WidgetRefreshScheduler,MidnightReceiver}.kt`
- `app/src/main/res/xml/jadwal_widget_info.xml`
- `app/src/test/java/com/example/jadwal/widget/{WidgetStateTest,MidnightReceiverTest}.kt`

**Tasks:**
- [x] 5.1 `WidgetState` sealed type with the four live variants (`NoTimetable`, `NoClassesToday`, `Today`, `Error`); deliberately no `Loading` (§8.3).
- [x] 5.2 `WidgetState.from(timetable, now, zone)` computes "Now:"/"Next:" in Kotlin at render time; the same function feeds the widget and the app (§9-4).
- [x] 5.3 `JadwalGlanceWidget` rendering all four variants with theme tokens, not the 8 hardcoded ARGB values in the source `JadwalGlanceWidget.kt`.
- [x] 5.4 `jadwal_widget_info.xml` parity: `minWidth 110dp`, `minHeight 40dp`, `maxResize 400×180`, `resizeMode horizontal|vertical`, `targetCellWidth/Height 4×1`, `updatePeriodMillis 0`.
- [x] 5.5 `WidgetRefreshScheduler`: midnight exact alarm 7701 (replacing `MidnightReceiver`'s exported intent) + `updateAll` fired by `PeriodAlarmReceiver`; no 7702 repeating tick (D6). *(also armed by `BootReceiver` and `JadwalWidgetReceiver.onEnabled`)*
- [x] 5.6 `MidnightReceiver` with `exported="false"` (fixing §9-15) and a Robolectric test that it re-renders and re-arms.
- [x] 5.7 `WidgetStateTest`: 4 states + malformed input + the Friday/no-classes case. *(7 cases)*

**Phase Definition of Done (DoD):**
- [ ] Widget renders correctly with the app never having been opened after a boot (state read from the store). *(code path verified; `provideGlance` reads the store and boot re-arms 7701 — needs a launcher/on-device render check)*
- [x] No hardcoded color literals in `widget/`. *(grep for `Color(0x` returns none)*
- [x] Receiver exported flags match the manifest table: only launcher, widget provider and boot receivers exported. *(checked in the merged debug manifest)*

**Phase Verification Command:**
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.widget.*"
```

---

### Phase 6: Repositories, Boot Shell, Navigation & Deep-Link Intake

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.deeplink.*" --tests "com.example.jadwal.boot.*"` — 14 tests green; full suite 115; `assembleDebug` builds; one manual item open: on-device cold-start StrictMode check)
**Prerequisites:** Phases 3, 4, 5
**Assigned Subagents:** `miglate-domain`, `miglate-scaffold`, `miglate-verify`
**Phase Notes:**
- The nav **graph** is assembled where real screens exist: 6.7 freezes `Routes` and result contracts, 7.0 builds Home/Setup, 8.0 adds the remaining four destinations. Phase 6 does not compile placeholder screens.
- Phase 5 already owns midnight arming; 6.4 calls the existing `WidgetRefreshScheduler` and never duplicates alarm logic.
**Target Files:**
- `app/src/main/java/com/example/jadwal/boot/{JadwalApplication,AppContainer,BootState,BootViewModel}.kt`
- `app/src/main/java/com/example/jadwal/MainActivity.kt`
- `app/src/main/java/com/example/jadwal/deeplink/{DeeplinkBus,DeeplinkParser,Inbound}.kt`
- `app/src/main/java/com/example/jadwal/ui/nav/Routes.kt`
- `app/src/main/java/com/example/jadwal/data/{TimetableRepository,SettingsRepository,WidgetRefresher,ShareService,FileIntake}.kt`
- `app/src/test/java/com/example/jadwal/deeplink/{DeeplinkParserTest,MainActivityIntakeTest}.kt`
- `app/src/test/java/com/example/jadwal/boot/BootViewModelTest.kt`

#### Multi-Subagent Execution Contract:
- **Topology**: `miglate-domain` (Repository & Intake Contract Producer) → `miglate-scaffold` (Shell Implementer) → `miglate-verify` (Gatekeeper)
- **Agent Handoffs & Scopes**:
  - `miglate-domain` (Producer): Authors `TimetableRepository`, `SettingsRepository`, `WidgetRefresher`, `ShareService`, `FileIntake`, `DeeplinkParser`, `Inbound`, and `Routes`. Outputs: public mutator signatures, `StateFlow` types, route constants, and the parser contract.
  - `miglate-scaffold` (Implementer): Consumes those symbols. Authors `JadwalApplication`, `AppContainer`, `BootState`, `BootViewModel`, `MainActivity`, and the post-`Ready` effect runner. Outputs: process-wide wiring and consume-once intake.
  - `miglate-verify` (Gatekeeper): Runs the deeplink + boot tests, then the full unit suite. Verifies no disk I/O before first frame and zero stubs.
- **Inter-Agent Considerations & Boundaries**:
  - *What Downstream CAN Assume*: `TimetableStore`, `SettingsStore`, `NotificationScheduler.get(context)`, and `WidgetRefreshScheduler` expose their Phase 3–5 suspend APIs verbatim; `DeeplinkBus` is consume-once and survives rotation.
  - *What Downstream CANNOT Assume*: Screens from Phases 7–8 exist. Publish `Routes` and result contracts only; do not invent placeholder destinations or temporary routes.
  - *Circuit Breaker*: If a mutator needs a store transaction Phase 3 does not expose, halt `BLOCKED: store_transaction_missing` and extend the store first. Never write DataStore from a repository or ViewModel directly.
  - *Verification Barrier*: No `- [x]` until `miglate-verify` returns exit code 0 with raw logs and the anti-slop grep is clean.

#### Tasks:
- [x] 6.1 `JadwalApplication` builds `AppContainer` + app scope; zero I/O, zero permission prompts, zero alarm work (§4.5-1).
- [x] 6.2 `AppContainer` manual constructor injection: stores, scheduler, widget refresher, share service, deep-link bus. No DI framework. (Update checker deferred to Phase 9, which owns `UpdateChecker`/`Semver`/`ApkDownloader`.)
- [x] 6.3 `BootViewModel` → `StateFlow<BootState>` (`Loading`/`Ready(settings, startOnHome)`/`Failed`), parallel reads on IO; `SplashScreen.setKeepOnScreenCondition` holds until `Ready`, so no `runBlocking` on main.
- [x] 6.4 Post-`Ready` work on the app scope: ensure channel, `reconcile` when a timetable exists, widget refresh + midnight alarm through `WidgetRefresher`, each individually `runCatching`; failures logged. Legacy migration runs before the first read so upgraded users start on Home; the 24 h update check lands in Phase 9.
- [x] 6.5 `TimetableRepository` holds `StateFlow<Timetable?>` + period count + overrides; every mutator writes the store in one `edit {}` then triggers scheduler + widget refresh outside the transaction (§4.5-12).
- [x] 6.6 `SettingsRepository` for theme/accent/period count; `JadwalTheme` collects it at the root.
- [x] 6.7 Publish `Routes` for the six real destinations and the result contracts: `Home`→`Setup` uses `popUpTo<Setup>{inclusive=true}` on commit; `Edit` returns `edit_saved` via `previousBackStackEntry.savedStateHandle`; screens without results observe the repository instead of returning booleans. The `JadwalNavHost` graph itself lands in 7.0/8.0. (The plan's "7" counted a modal, not a destination.)
- [x] 6.8 `MainActivity`: `enableEdgeToEdge()`, `singleTop`, `onCreate` + `onNewIntent` → `DeeplinkParser` on IO → `DeeplinkBus.offer`, `Channel(BUFFERED)` consumed once (D4). Intake order preserved: `intent.data` → extras `data`/`payload`/`profile` → `ACTION_SEND` text → stream → `EXTRA_STREAM`. A recreated Activity does not re-queue its launch intent.
- [x] 6.9 `DeeplinkParser` handles all six forms including the `/p#payload` fragment that Nav cannot match; `DeeplinkParserTest` covers each form, junk, and a duplicate deliverable.
- [x] 6.10 `BootViewModelTest`: `Loading` → `Ready` with no main-thread store read, plus a `Failed` path when a store throws.
- [x] 6.11 `MainActivityIntakeTest` (Robolectric): `onNewIntent` delivers once, a recreate does not re-deliver, and `singleTop` re-delivery is ignored while the sheet is open.

#### Phase Definition of Done (DoD):
- [ ] Cold start paints a themed first frame without disk I/O on the main thread. *(static audit clean: `Application.onCreate` only builds the container, stores read on IO behind the splash; not yet observed under StrictMode on a device/emulator)*
- [x] No screen returns a boolean to reload; all 5 data-dependent screens react to the repository.
- [x] Deep-link test proves consume-once across rotation and `singleTop` re-delivery.

#### Phase Verification Command:
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.deeplink.*" --tests "com.example.jadwal.boot.*" && ./gradlew testDebugUnitTest
```

---

### Phase 7: Screens Group A — Home & Setup

**Phase Status:** Completed (verified: `./gradlew testDebugUnitTest --tests "com.example.jadwal.ui.home.*" --tests "com.example.jadwal.ui.setup.*"` — 21 tests green; full suite 136; `assembleDebug` builds both ABIs)
**Prerequisites:** Phase 6
**Assigned Subagents:** `miglate-ui`, `miglate-verify`
**Phase Notes:**
- `miglate-verify` returned VERIFIED: zero stubs, zero hardcoded `Color(0x…)`/`.sp` outside `ui/theme`, and 8 overflow tests covering welcome + all three steps.
- Deferred blueprint-only divergences, none of which a Phase 7 task or downstream contract depends on: swipeable 7-day Home pager / 250 ms page motion, Setup→Home 350 ms transition and scroll-to-step-2 animation, `ProfileImportDialog` slot-preview list, and the Home Edit/Misc/Theme/Update destinations (Phase 8/9).
- `HomePhase.Error`/`loadError` remain unreachable because Phase 6 repositories expose no load-failure channel; the `"N periods today"` fallback is retained for source parity but is unreachable by construction.
**Target Files:**
- `app/src/main/java/com/example/jadwal/ui/nav/JadwalNavHost.kt`
- `app/src/main/java/com/example/jadwal/ui/home/{HomeScreen,HomeViewModel,HomeUiState,WeekStrip,DayChip,PeriodCard,BreakIndicator,WavyProgressBar,HomeAppBar}.kt`
- `app/src/main/java/com/example/jadwal/ui/setup/{SetupScreen,SetupViewModel,SetupWelcome,SetupSteps,TrustPill,BrandIcon,AssistantChip,ParsedPreviewCard,RawTextPanel,PermissionStep,PhotoAlignmentSheet,ClipboardImportSheet,TimetableFileImportSheet,ProfileImportDialog}.kt`
- `app/src/main/java/com/example/jadwal/ui/components/{AppSheet,AppDialog,AppFeedback,StatCell}.kt`
- `app/src/test/java/com/example/jadwal/ui/home/{HomeStatusTest,DayChipSemanticsTest}.kt`, `app/src/test/java/com/example/jadwal/ui/setup/SetupOverflowTest.kt`

#### Multi-Subagent Execution Contract:
- **Topology**: `miglate-ui` (State & Component Contract Producer) → `miglate-ui` (Screen Implementer) → `miglate-verify` (Gatekeeper)
- **Agent Handoffs & Scopes**:
  - `miglate-ui` (Producer): Authors `HomeUiState`/`HomeUiEvent`/`HomeEffect`, `SetupUiState`/`SetupUiEvent`, the ViewModel signatures, the public component APIs (`WeekStrip`, `DayChip`, `PeriodCard`, `WavyProgressBar`, `BreakIndicator`, `AppFeedback`), and the Home/Setup graph. Outputs: typed state holders, pure status tests, and 7.0's NavHost.
  - `miglate-ui` (Implementer): Authors the screens, sheets, dialogs, permission flow, and previews/test tags. Consumes Phase 1 tokens and Phase 6 repositories only. Outputs: rendered Home/Setup plus overflow and semantics tests.
  - `miglate-verify` (Gatekeeper): Runs the Home/Setup tests, the full unit suite, and the 320 dp overflow assertions. Audits token usage and zero stubs.
- **Inter-Agent Considerations & Boundaries**:
  - *What Downstream CAN Assume*: Phase 6 repository `StateFlow`s and mutators are frozen; `DeeplinkBus` is consume-once; `WidgetState.from` is the single Now/Next computation; Phase 1 tokens are the only color/type source.
  - *What Downstream CANNOT Assume*: Phase 8 components (`PeriodEditSheet`, `EditGrid`, `DiscardDialog`) or Phase 8 routes exist. Do not add unreachable destinations, fake previews, or direct DataStore access.
  - *Circuit Breaker*: If a screen needs data or a mutator the repositories do not expose, halt `BLOCKED: missing_repository_contract` and extend Phase 6 before writing UI. If a visual measurement is absent from `sketch.md`, halt `BLOCKED: visual_spec_conflict`; never invent a dimension.
  - *Verification Barrier*: No `- [x]` until `miglate-verify` returns exit code 0 with raw logs, the overflow suite passes, and no hardcoded `Color(0x…)`/`sp`/`dp` literals exist outside `ui/theme`.

#### Tasks:
- [x] 7.0 `JadwalNavHost` assembles Home + Setup from Phase 6 `Routes` inside the root `Scaffold(contentWindowInsets = WindowInsets.safeDrawing)`; `imePadding()` on form surfaces; `Home`→`Setup` commit uses `popUpTo<Setup>{inclusive=true}`. No placeholder destinations.
- [x] 7.1 `HomeViewModel` state: `phase`, `teacher`, `selectedDayKey`, `dayPeriods`, `statusText`, `notifMissing`, `exactAlarmMissing`, `overrides`, `update`, `clipboardOffer`; effects for edit/misc/theme/update/replace-confirm.
- [x] 7.2 Home status copy parity: `"Rest Day"`, `"Period N of M • SUBJECT"`, `"Next: SUBJ in 1h 5m"`, `"N periods today"`, `"All done for today!"`; 15 s ticker as a `LaunchedEffect` + `delay`, cancelled on stop.
- [x] 7.3 `WeekStrip` + `DayChip`: 5 columns, 4 under 320dp or `fontScale > 1.2`; Friday disabled with `rest day` semantics; 200 ms bg/border animation honoring reduced motion.
- [x] 7.4 `PeriodCard` with the three visual states, 2px active border, `_EdgeLight` sheen elsewhere expressed as an `animateFloat`-driven gradient overlay, 100 ms press scale, `"N left"` badge, semantics label `"Period N, SUBJECT, CLASSROOM, start to end"`.
- [x] 7.5 `WavyProgressBar` on `Canvas` with the exact geometry from §2.5 (1 px sampling, 12 px smoothstep envelope, amplitude 2.8, wavelength 26, stroke 2.2), 600 ms value tween, 2 s phase loop, static under reduced motion.
- [x] 7.6 `BreakIndicator` with the lunch/recess/break label rules and `"NOW • "` prefix; `AppFeedback` snackbar helper matching the source colors and 3 s/4 s durations.
- [x] 7.7 `SetupViewModel`: welcome/steps mode, 3-step flow, parsed preview, raw-text editor, assistant chips (clipboard + package launch with web fallback), permission steps; `import` runs the validator and surfaces typed errors in a live region.
- [x] 7.8 `PhotoAlignmentSheet`: 90 % height, `InteractiveViewer` 0.6–4.0 with 40 px boundary margin, rotate/grid/reset pill at ≥44 dp, 4 share tiles, image rotated and saved before launch (viewport zoom discarded, exactly as source).
- [x] 7.9 Overflow tests: Setup welcome + steps at 320×640 @1.4× and 320×800 @1.2× must report zero horizontal overflow; every long label `maxLines = 1` + ellipsis.
- [x] 7.10 `DayChipSemanticsTest`: 7 chips at 280 dp / 2× font scale, Friday `rest day`, `today`/`selected` semantics.

#### Phase Definition of Done (DoD):
- [x] The single primary action is visible without scrolling at 320×640.
- [x] Reduced motion removes sheen, breathing dot, and page-scroll animations but keeps state changes.
- [x] Zero overflow assertions pass.

#### Phase Verification Command:
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.ui.home.*" --tests "com.example.jadwal.ui.setup.*"
```

---

### Phase 8: Screens Group B — Edit Grid, Timings, Library, Settings

**Phase Status:** Completed (verified: phase test command green; full suite 169 tests, 0 failures; `assembleDebug` green; 320 dp / 15-column overflow test green)
**Prerequisites:** Phase 7
**Assigned Subagents:** `miglate-ui`, `miglate-verify`
**Target Files:**
- `app/src/main/java/com/example/jadwal/ui/nav/JadwalNavHost.kt`
- `app/src/main/java/com/example/jadwal/ui/edit/{EditTimetableScreen,EditTimetableViewModel,EditGrid,GridCell,DashedBorder,PeriodEditSheet,ReorderSheet,DiscardDialog}.kt`
- `app/src/main/java/com/example/jadwal/ui/timings/{PeriodTimingsScreen,PeriodTimingsViewModel,ProfileChipRow,SlotsList,PeriodSlotCard,ExportSheet}.kt`
- `app/src/main/java/com/example/jadwal/ui/library/{SavedTimetablesScreen,SavedTimetablesViewModel,ScheduleCard}.kt`
- `app/src/main/java/com/example/jadwal/ui/misc/{MiscScreen,MiscViewModel,SettingsRow,PeriodsStepperSheet,ThemeBottomSheet}.kt`
- `app/src/test/java/com/example/jadwal/ui/edit/EditUndoRedoTest.kt`, `.../ui/timings/TimingsContractTest.kt`, `.../ui/library/LibraryCrudTest.kt`

#### Multi-Subagent Execution Contract:
- **Topology**: `miglate-ui` (Editing & State Contract Producer) → `miglate-ui` (Screen Implementer) → `miglate-verify` (Gatekeeper)
- **Agent Handoffs & Scopes**:
  - `miglate-ui` (Producer): Authors the immutable `Snapshot`/undo model, `ReorderOutcome`, the `EditTimetable`/`PeriodTimings`/`SavedTimetables`/`Misc` UI states and events, ViewModel mutator signatures, and 8.0's NavHost extension. Outputs: typed contracts plus pure cap/guard/undo tests.
  - `miglate-ui` (Implementer): Authors the grid, sheets, timings, library, and settings screens. Consumes Phase 7 components and Phase 6 repositories only. Outputs: rendered screens with destructive-action confirmations and overflow tests.
  - `miglate-verify` (Gatekeeper): Runs the edit/timings/library tests, the full unit suite, and the 320 dp / 15-column overflow check. Audits token usage and zero stubs.
- **Inter-Agent Considerations & Boundaries**:
  - *What Downstream CAN Assume*: Phase 7 component APIs (`AppSheet`, `AppDialog`, `AppFeedback`, `BreakIndicator`, `WeekStrip`) are frozen; Phase 6 repositories own every write; `TimetableStore.save` already patches the active library row in one transaction.
  - *What Downstream CANNOT Assume*: Direct DataStore access, direct `NotificationScheduler.memo` edits, boolean navigation results, or that a profile apply can be done with one store call per period.
  - *Circuit Breaker*: If an operation spans timetable + profiles + library without an existing atomic writer, halt `BLOCKED: cross_store_transaction` and add the writer before UI wiring. If a mutation cannot produce a snapshot, halt `BLOCKED: undo_contract_drift`; never sequence partial writes and roll back in the UI.
  - *Verification Barrier*: No `- [x]` until `miglate-verify` returns exit code 0 with raw logs, the 320 dp grid test passes, and no hardcoded color/type literals exist outside `ui/theme`.

#### Tasks:
- [x] 8.0 Extend `JadwalNavHost` with `Edit`, `Misc`, `Timings`, `Library` from Phase 6 `Routes`; wire `edit_saved` through `previousBackStackEntry.savedStateHandle`. Every destination is a real screen.
- [x] 8.1 `EditTimetableViewModel`: immutable snapshot list, `ArrayDeque<Snapshot>` undo/redo capped at 50, `hasChanges = current != saved` for **both** directions (§4.1 bug 3); period count drafted and persisted on save (D5).
- [x] 8.2 Column ops: `addColumn` caps at 15, `removeColumn` refuses at 1 and renumbers 1..N atomically; both push exactly one snapshot.
- [x] 8.3 `reorder` validates occupancy on the current snapshot **before** any stack write and returns `ReorderOutcome` (§4.1 bug 2).
- [x] 8.4 `EditGrid`: 44 dp day gutter, 70 dp period columns, 70×52 cells, `+` tile while `periodCount < 15`, header long-press deletes a column, `DashedBorder` (dash 4, space 3, stroke 1, radius 8), horizontal + vertical scroll.
- [x] 8.5 `PeriodEditSheet`: subject, class dropdown (CL 1–CL 10), start/end time chips, `start < end` validation, subject saved `.trim().uppercase()`; `DiscardDialog` on back when `hasChanges`.
- [x] 8.6 `PeriodTimingsViewModel`: 1–15 periods, `BreakIndicator` gap rules, add/remove, rename/duplicate/delete (last profile protected), import from the four wrapper forms, Apply rewrites every matching period Sat–Thu in one store transaction.
- [x] 8.7 `SavedTimetablesViewModel`: import file, snapshot current, activate/rename/duplicate/delete/export; active entry undeletable while others exist; filename sanitization `[^a-zA-Z0-9_-] → _`; import strips extension and underscores.
- [x] 8.8 `ShareService`: share text, share file, save to Downloads — the five channel capabilities from §8.1/§8.2 expressed as suspending functions over `FileProvider`/`MediaStore`.
- [x] 8.9 `MiscScreen`: five rows with badges, tri-state alerts repair flow (notifications → exact alarms → battery optimization), test notification, periods stepper, `ThemeBottomSheet` writing the settings repository.
- [x] 8.10 Tests: undo/redo parity including the three fixed bugs; timings contract (15 max, last-profile guard, apply rewrites); library CRUD and active-deletion guard.

#### Phase Definition of Done (DoD):
- [x] Every editing mutation is undoable and `hasChanges` is symmetric.
- [x] The edit grid shows zero overflow at 320 dp wide with 15 columns.
- [x] All destructive actions confirm before writing.

#### Phase Verification Command:
```bash
./gradlew testDebugUnitTest --tests "com.example.jadwal.ui.edit.*" --tests "com.example.jadwal.ui.timings.*" --tests "com.example.jadwal.ui.library.*"
```

---

### Phase 9: Self-Update, Release Packaging & End-to-End Verification

**Phase Status:** In Progress (automated gates green; manual device pass pending)
**Prerequisites:** Phase 8
**Assigned Subagents:** `miglate-domain`, `miglate-ui`, `miglate-verify`
**Phase Notes:**
- Carries the two manual checks left open in Phase 5: the launcher render after a boot and the one-time widget re-add after the provider component move.
- Signing stays on the debug key this cycle (D2); “fixing” it breaks `assetlinks.json` and the self-update path.
**Target Files:**
- `app/src/main/java/com/example/jadwal/update/{UpdateChecker,ReleaseParser,SemVer,ApkDownloader,ApkInstaller}.kt`
- `app/src/main/java/com/example/jadwal/ui/update/UpdateDialog.kt`
- `app/proguard-rules.pro`, `app/build.gradle.kts` (signing + splits)
- `app/src/test/java/com/example/jadwal/update/{SemVerTest,ReleaseParserTest,ArchAssetMapTest}.kt`

#### Multi-Subagent Execution Contract:
- **Topology**: `miglate-domain` (Update Contract Producer) → `miglate-ui` (Dialog/Progress Implementer) + `miglate-domain` (Release Implementer) → `miglate-verify` (Gatekeeper)
- **Agent Handoffs & Scopes**:
  - `miglate-domain` (Producer): Authors `SemVer`, `ReleaseParser`, `UpdateChecker`, `ApkDownloader`, and `ApkInstaller` signatures. Outputs: pure parser/comparison contracts and fixture-driven tests.
  - `miglate-ui` (Implementer): Authors `UpdateDialog`, progress, permission banner, and backend wiring over the producer's callbacks. Consumes Phase 1 tokens only.
  - `miglate-domain` (Release Implementer): Configures R8 keep rules, signing, and ABI splits; verifies `assetlinks.json` against the certificate in use.
  - `miglate-verify` (Gatekeeper): Runs update tests, `lintRelease`, `assembleRelease`, asserts exactly two APKs with one versionCode, and executes the manual checklist.
- **Inter-Agent Considerations & Boundaries**:
  - *What Downstream CAN Assume*: `applicationId`, versionCode 67, the debug signing identity, FileProvider authority, and the §8.1 asset naming table are frozen (D2).
  - *What Downstream CANNOT Assume*: Network access in tests (use fixture JSON), a runtime download receiver, a universal APK fallback, or that build files may be edited between ABI builds.
  - *Circuit Breaker*: Halt `BLOCKED: signing_identity_drift` if the signing SHA-256 no longer matches `assetlinks.json`; `BLOCKED: asset_naming_drift` if an asset is neither `arm64` nor `arm32`. Never disable R8 to make a release build pass — fix the keep rule.
  - *Verification Barrier*: No `- [x]` until the release variant produces exactly two APKs, the manual checklist is observed, and Phase 5's widget render is recorded once.

#### Tasks:
- [x] 9.1 `UpdateChecker`: `GET https://api.github.com/repos/leyolsy/Jadwal/releases/latest`, headers `User-Agent: Jadwal-Android-App` + `Accept: application/vnd.github+json`, 5 s/6 s timeouts, 24 h cooldown written only after a 200.
- [x] 9.2 `ReleaseParser`: changelog bullet extraction (skip headings/tables/fences/`---`/the two excluded phrases, strip `**`/`*`/`` ` ``, max 5, canned fallback) and `SemVer` numeric comparison padded to 3 fields.
- [x] 9.3 Asset selection by `Build.SUPPORTED_ABIS` → `arm64`/`arm32`/fallback; `ArchAssetMapTest` asserts every filename shape in §8.1.
- [x] 9.4 `ApkDownloader`: `DownloadManager` with `VISIBILITY_VISIBLE_NOTIFY_COMPLETED`, or direct download into `getExternalFilesDir(DIRECTORY_DOWNLOADS)`; resolve completion via `getUriForDownloadedFile(id)` on next launch, no runtime receiver (§9-12).
- [x] 9.5 `ApkInstaller`: `FILE_PROVIDER` content URI, pre-granted read to every resolved handler, `REQUEST_INSTALL_PACKAGES` + `canRequestPackageInstalls()` gate with the settings path.
- [x] 9.6 `UpdateDialog`: r24, max 480 dp, changelog box ≤200 dp, three action modes, permission banner, reuse of the theme tokens; `JetBrainsMono` for the download percentage.
- [x] 9.7 Release config: R8 full mode verified on the release variant, both ABIs built by one command with identical versionCode, and a check that `assetlinks.json` still matches the signing certificate in use.
- [x] 9.8 Port the remaining source test suites as Kotlin equivalents: `image_alignment_service_test` → Robolectric rotation test; `update_dialog_test` → split logic/dialog; `notification_service_test` → occurrence math (already in 4.9); `saved_timetable_test` → model + store.
- [ ] 9.9 Accessibility + craft pass: contrast ≥ 4.5:1 text / 3:1 components in all 10 schemes, content descriptions on every icon-only control, 48 dp touch targets, zero overflow at 320 dp and `fontScale 2.0`, dark/light parity on every screen. — *Text contrast 4.5:1, descriptions, touch targets, 320 dp/fontScale 2.0, and light/dark parity pass; component-boundary 3:1 remains 2.57:1 on light gold (`#D4930D` on `#FFFCF5`), a documented source gap that the frozen palette does not fix.*
- [ ] 9.10 Full verification: `./gradlew testDebugUnitTest`, `./gradlew lintRelease`, `./gradlew assembleRelease` producing exactly two APKs, plus a manual pass of: first run → import → alarms → widget (including re-add after the provider move) → edit → library → timing profile → share → update check. — *Automated gates pass (224 tests, `lintRelease` 0 errors, two APKs); the manual pass is unobserved because no adb device/emulator is attached.*

#### Phase Definition of Done (DoD):
- [x] All 10 source test suites have a Kotlin counterpart, plus the new native-layer tests (receivers, widget state, migration, scheduler diff).
- [x] `assembleRelease` emits `app-arm64-v8a-release.apk` and `app-armeabi-v7a-release.apk` with one versionCode and no build-file mutation between builds.
- [x] A share link generated by the old app decodes byte-identically in the new one.
- [ ] The Phase 5 widget render is observed on a launcher after a reboot, before the app is opened. — *Unobserved: no adb device/emulator attached.*

#### Phase Verification Command:
```bash
./gradlew testDebugUnitTest && ./gradlew lintRelease && ./gradlew assembleRelease && ls -1 app/build/outputs/apk/release/
```

---

## 3. Risk Carry-Forward Map

| Source risk | Phase that closes it | Acceptance |
|---|---|---|
| §9-1 / §9-2 exact alarms + boot restore | 4 | denial → `Denied`, boot re-arms from store |
| §9-3 5-minute widget tick | 5 | tick removed, midnight + period-boundary refresh |
| §9-4 Dart widget snapshot | 5 | widget state computed in Kotlin from the store |
| §9-5 legacy prefs + §9-6 backup rules | 3 | Robolectric migration of a real XML fixture |
| §9-7…§9-9 channel/ID/category | 4 | channel + id contract tests |
| §9-10 / §9-11 FileProvider + App Links | 1, 9 | authority unchanged, `assetlinks` verified |
| §9-12 download receiver | 9 | `getUriForDownloadedFile` on next launch |
| §9-13..§9-15 queries/exported/deep links | 1, 6 | manifest assertions |
| §9-16..§9-17 fonts + 10 schemes | 1 | token grep + contrast test |
| §9-18..§9-20 R8 / ABI / pins | 1, 9 | two APKs, one versionCode |
| §9-21 native layer untested | 3, 4, 5 | Robolectric receivers + widget + migration tests |
| §7.8-1…§7.8-18 data risks | 2, 3 | validator/codec/store test suites |
| §4.5-1…§4.5-12 async risks | 4, 6 | no main-thread I/O, no cancel-all, mutexed scheduler |

---

## 4. Deliberately Out of Scope

- iOS (unconfigured in the source; Android-only).
- Any backend, account, sync, telemetry or analytics.
- Multi-module Gradle split (one `:app` module until build time demands otherwise).
- Instrumented device tests in CI (Robolectric + Compose rules cover the plan's acceptance).
- Redesign or visual restyling: this is a fidelity migration, not a refresh. The only visual changes are the accessibility contrast fixes (D9) and the dropped unbundled font.

---

## 5. Build & Verify Commands (target workspace)

```bash
cd "/home/node/Documents/Lark/Jadwal Kotlin"
./gradlew testDebugUnitTest          # unit + Robolectric + Compose tests
./gradlew assembleDebug              # single debug APK
./gradlew assembleRelease            # two release APKs, both ABIs, same versionCode
./gradlew installDebug               # connected device/emulator
```
