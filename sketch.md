# Application Blueprint: Jadwal

## Executive Plain-English Summary

Jadwal is an offline-only Android timetable tracker for teachers. The user feeds it a timetable — by photographing a paper schedule and having an AI transcribe it, by pasting JSON, by picking a `.jadwal`/`.json` file, or by loading a demo — and the app then shows "what period is it now, what's next, what's finished" with a weekly local notification 5 minutes before each period. There is no account, no server, no sync, and no analytics; the only outbound request is a daily GitHub Releases version check.

Technically it is a Flutter app (50 Dart files, 15,047 lines) on top of a hand-written Kotlin layer (6 files, 1,023 lines) that owns exact alarms, a Glance home-screen widget, file sharing, and APK self-update. State is deliberately library-free: `ValueNotifier` for theme/accent, `ChangeNotifier` for the edit screen, `setState` everywhere else. All user data is a handful of JSON blobs in `SharedPreferences` under `flutter.*` keys.

The migration target is a native Kotlin + Jetpack Compose app. The hard parts are not the screens — they are (a) the notification scheduler, (b) the widget data contract, (c) migrating `FlutterSharedPreferences`, and (d) keeping the published timing-profile share format byte-compatible.

---

## 1. Architecture & Framework Overview

- **Source Language & Framework**: Flutter 3.44.2 stable / Dart SDK `>=3.0.0 <4.0.0`, Material 3 (`useMaterial3` default), Android-first (minSdk 24, target/compile 36). iOS is declared but unconfigured.
- **App Version**: `2.10.8` build `67` — duplicated in `pubspec.yaml` and `lib/constants/app_version.dart`.
- **Architectural Style**: Flat feature-by-type layering, no clean-architecture ceremony.
  ```
  lib/main.dart            app shell (theme notifiers, boot sequence)
  lib/screens/      (6)   full-page StatefulWidgets; own their own state
  lib/widgets/     (21)   presentational components; stateless where possible
  lib/controllers/  (1)   ChangeNotifier + undo/redo for timetable editing
  lib/services/     (8)   static-singleton utilities (storage, notifications, update, deeplink, widget, image, codec, applier)
  lib/models/       (3)   plain data classes with manual fromJson/toJson
  lib/constants/    (6)   bell schedule, weekday map, AI prompt, spacing, visuals, version
  lib/theme/        (3)   two-tier token system (primitives → relational colors → theme)
  ```
- **Primary Concurrency & Async Model**: `async`/`await` throughout; `Timer.periodic(15s)` on Home for live period status; a chained-`Future` mutex (`_scheduleQueue`) serialises notification scheduling; `unawaited(...)` fire-and-forget for widget refresh. No isolates.
- **Dependency Injection**: none. Services are static classes; storage is `SharedPreferences.getInstance()` per call; screens construct their own controllers.
- **Global State**: two top-level `ValueNotifier`s in `main.dart`:
  - `themeNotifier: ValueNotifier<ThemeMode>` (default `system`)
  - `accentNotifier: ValueNotifier<String>` (default `'default'`)
  - Both merged via `ListenableBuilder` around `MaterialApp`.
- **Navigation**: Navigator 1.0 only. No named routes, no router package, no `onGenerateRoute`. All navigation is imperative `Navigator.push`/`pushReplacement` with `MaterialPageRoute`, except the Setup→Home handoff which uses a custom `PageRouteBuilder` fade+scale.
- **Native Layer** (already partly Compose): `android/app/src/main/kotlin/com/example/jadwal/`
  | File | Lines | Role |
  |---|---|---|
  | `MainActivity.kt` | 608 | `FlutterActivity`; one `MethodChannel("com.jadwal/exact_alarm")` carrying **19 methods**; deep-link intake; APK install; DownloadManager; MediaStore saves |
  | `JadwalGlanceWidget.kt` | 234 | Glance (Compose) home-screen widget |
  | `JadwalWidgetReceiver.kt` | 8 | `GlanceAppWidgetReceiver` |
  | `MidnightReceiver.kt` | 94 | daily 00:00 widget refresh (request code 7701) |
  | `PeriodicRefreshReceiver.kt` | 60 | 5-minute inexact widget tick (request code 7702) |
  | `WidgetData.kt` | 19 | sealed widget-state model |
- **Boot Sequence** (`main.dart`, all before `runApp` — blocking first frame):
  1. `WidgetsFlutterBinding.ensureInitialized()`
  2. `DeepLinkService.init()` (fire-and-forget `checkInitialLink()`)
  3. `await NotificationService.init()` — timezone init, plugin init, **requests POST_NOTIFICATIONS immediately**
  4. `await WidgetDataService.updateWidget()` — writes widget JSON **and** arms midnight + periodic alarms
  5. `await Future.wait([loadThemeMode(), loadTimetable(), loadAccent()])`
  6. if a timetable exists: `await NotificationService.scheduleAll(...)` (cancel-all then N × `zonedSchedule`)
  7. set notifiers, `runApp(JadwalApp(startOnHome: timetableData != null))`
  - Every step is individually try/catch'd; failures are `debugPrint`-only.
- **Target Stack**: Kotlin + Jetpack Compose (Android). Recommended structural mapping is defined in `analyzed_plan.md` (next stage).

---

## 2. Design System & UI Tokens

### 2.1 Color Palette

Two-tier token system: `primitives.dart` (raw ARGB, widget-inaccessible) → `relational_colors.dart` (semantic aliases) → `relational_theme.dart` (assembles `ThemeData`). **Dart is authoritative**; `assets/tokens/relational.tokens.json` is stale (see §2.6).

Base (accent-independent) tokens — light / dark:

| Token | Light | Dark | Semantic usage |
|---|---|---|---|
| `surface` | `#FFFCF5` | `#1A1612` | Scaffold, cards, dialogs, sheets |
| `surfaceContainer` | `#F7F2E9` | `#231F1A` | Input fills, pills, secondary panels |
| `surfaceContainerHighest` | `#EDE7DC` | `#2D2822` | Finished cards, unselected chips, dividers |
| `textPrimary` | `#1A1612` | `#F5F2EB` | Headings and body |
| `textSecondary` | `#5C5347` | `#B8B2A6` | Supporting text |
| `borderSubtle` | `#D6CFC5` | `#403A33` | Resting borders, soft dividers |
| `borderMuted` | `#8A7E72` | `#665F56` | Outline, disabled, finished content |
| `danger` | `#B3261E` | `#F28B82` | Destructive actions, invalid states |
| `dangerSubtle` | `#F9DEDC` | `#410E0B` | Error container |
| `activeGlow` | = `action` | = `action` | Glow source; alpha applied at call site (0.35) |

Accent presets — five user-selectable, each with a light/dark pair **and** a tinted container:

| Preset key | Light `action` | Light `actionSubtle` | Dark `action` | Dark `actionSubtle` |
|---|---|---|---|---|
| `default` (Gold) | `#D4930D` | `#FFF3D6` | `#F0A830` | `#3D3015` |
| `navy` | `#1E3A5F` | `#E8EFF7` | `#5A89C7` | `#122238` |
| `copper` | `#C77D38` | `#FAEDE3` | `#E29A57` | `#3A2312` |
| `sage` | `#4A6B53` | `#EAF2EB` | `#7CA886` | `#1E2B21` |
| `slate` | `#4B5563` | `#F1F3F5` | `#9CA3AF` | `#252930` |

Derived values:
- `onAction` = `#1A1612` if `action.computeLuminance() > 0.4` else `#FFFFFF`. Result: gold-light → white, gold-dark → `#1A1612`, all other accents → white in both modes.
  - **Accessibility defect to fix in the port**: white on light gold is **2.63:1** (fails 4.5:1). Same for copper-light (3.27:1), copper-dark (2.33:1), sage-dark (2.69:1), slate-dark (2.54:1). Recommended: hard-code `onAction` per accent, preferring `#1A1612` where contrast allows.
- `ColorScheme` is `fromSeed(seedColor: action, dynamicSchemeVariant: fidelity).copyWith(...)` with these slots pinned: `primary=action`, `primaryContainer=actionSubtle`, `onPrimary=onAction`, `onPrimaryContainer=action`, `surface`, `onSurface=textPrimary`, `onSurfaceVariant=textSecondary`, `surfaceContainerHighest`, `outline=borderMuted`, `outlineVariant=borderSubtle`, `error=danger`, `errorContainer=dangerSubtle`, `onError`.
- Everything else (`secondary`, `tertiary`, `surfaceTint`, `inverse*`, `surfaceContainerLow/High/…`) is **generated** by Material Color Utilities fidelity variant and is not pinned. For pixel parity the port must either recompute with the same algorithm or hard-code the 10 resolved schemes (5 accents × 2 modes).

### 2.2 Typography

No explicit `TextTheme` is defined — the app sets `ThemeData.fontFamily = 'Geist'` and lets Material 3 2021 metrics apply over Geist glyphs. Bundled families:

| Family | Files | Weights | Applied |
|---|---|---|---|
| **Geist** | `assets/fonts/Geist/Geist-{Regular,Medium,SemiBold,Bold}.ttf` | 400/500/600/700 | global `fontFamily` + re-declared in ~60 explicit `TextStyle`s |
| **JetBrainsMono** | `JetBrainsMono-Regular.ttf` | 400 only | one site (update download %), requested at w600 → synthesized bold |
| `Newsreader` | **not bundled** | — | one site (`clipboard_import_sheet.dart:126`, 22sp w600) → falls back to platform default. **Bug.** |

Two inherited M3 styles are used implicitly: `labelSmall` (11sp / w500 / ls +0.5 / h1.45) and `titleMedium` (16sp / w500 / ls +0.15 / h1.5).

Explicit recipes actually in use (size in logical px, family Geist unless noted):

| Role | Size | Weight | Tracking | Height | Usage |
|---|---|---|---|---|---|
| micro caps badge | 9.5 | 700 | 0.5 | — | "UPDATE AVAILABLE", "ACTIVE", "DONE" |
| caps section header | 10.5–11 | 700 | 0.3–0.8 | — | "PROFILES", "WHAT'S NEW", "MODE", "ACCENT" |
| pill / badge text | 11 | 600 | 0–0.2 | 1.3 | countdown, "now", "N left", duration badge |
| meta | 11 | 500 | 0.2 | — | classroom chip, trust pill, break label |
| mono metric | 12 | 600 | — | — | download % (JetBrainsMono) |
| body small | 12–12.5 | 400/500 | — | 1.3–1.35 | dialog body, changelog, subtitles |
| body | 13 | 400/500 | — | — | profile meta, snackbar 13.5/w500 |
| tabular meta | 13 | 500 | — | — | `"8:05 AM – 8:50 AM"` with `FontFeature.tabularFigures()` |
| field value | 14.5–15 | 400 | — | — | time buttons, text fields |
| button label | 13.5–15 | 600 | — | — | primary CTAs |
| card title | 16–17 | 600/700 | — | — | sheet headers, card names |
| dialog title | 18 | 700 | — | — | "Jadwal v2.10.8", "Add Timing Profile?" |
| **card headline** | **20** | 600/700 | — | — | PeriodCard subject (the "Glance Rule" element) |
| editorial title | 22 | 600 | — | — | ClipboardImportSheet (Newsreader — broken) |

Icon sizes in use: 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 22, 24.

### 2.3 Spacing, Shapes & Elevation

Spacing tokens (`AppSpacing`): `xs 4`, `sm 8`, `md 12`, `base 16`, `lg 20`, `xl 24`. Hardcoded raw values also common: 2, 3, 5, 6, 10, 14, 18, 22, 32, 40, 44. `assets/tokens/relational.tokens.json` additionally defines `xxl 32`, `xxxl 48` which do **not** exist in Dart.

Corner radii:

| Radius | Usage |
|---|---|
| 2 | drag handles (36×4 / 40×4 pills) |
| 4 | download `LinearProgressIndicator` clip |
| 6 | "UPDATE AVAILABLE" chip, classroom chip |
| 8 | guidance chip, duration badge, period badge, time chip |
| **10** | period numeral box (always 10), inputs, dropdowns, time buttons, mode chip, small buttons |
| 12 | PeriodCard, snackbar, most buttons, download panels |
| 14 | WeekStrip container, changelog box, sheet tiles |
| 16 | sheet top corners, dialogs, preview card, viewfinder |
| 18 | `AlertDialog` (ProfileImport) |
| 20 | pill badges, photo control pill |
| 24 | UpdateDialog shell |

Stroke widths in use: 0.5, 0.8, 1, 1.2, 1.5, 2, 2.2, 2.5.

Elevation (only four places — "No-Shadow Rule"):

| Element | Spec |
|---|---|
| `CardTheme` | elevation 0, radius 12, 1px `borderSubtle`, color `surface` |
| `AppBarTheme` | elevation 0, `scrolledUnderElevation` 0, `centerTitle` false |
| `SnackBar` | elevation 4, floating, radius 12, 1px border |
| Active-card sheen / breathing dot / accent swatch | box shadow only, never offset |

Responsive rules:
- `WeekStrip`: 4 columns if `maxWidth < 320` **or** `textScaler > 1.2`; else 5. Chip width = `(maxWidth - 4*(cols-1))/cols`.
- `PhotoAlignmentSheet`: sheet height ≤ 90% screen; viewfinder height = `screenHeight*0.33` clamped **180–270**.
- `UpdateDialog`: `ConstrainedBox(maxWidth: 480)`, inset h20/v24, changelog box `maxHeight: 200`.
- `ProfileImportDialog`: content `maxWidth 400`, slot preview `maxHeight 180`.
- Global: every long label is `maxLines: 1` + ellipsis, often wrapped in `FittedBox(scaleDown)`. **Zero horizontal overflow permitted.**

### 2.4 Motion

| Element | Duration | Curve | Property |
|---|---|---|---|
| PeriodCard press | 100 ms | `easeOutCubic` | scale 1.0 → 0.98 |
| DayChip selected/border | 200 ms | `easeInOut` | bg + border lerp |
| ModeChip toggle | 150 ms | linear | bg + border |
| WavyProgressBar fill | 600 ms | `easeInOutCubic` | value tween |
| WavyProgressBar phase | 2000 ms loop | linear | phase 0→2π |
| Active card `_EdgeLight` | 4000 ms loop | linear | gradient sweep x: −0.3 → 1.3 |
| Ongoing `_BreathingDot` | 3000 ms ping-pong | — | blur 2 → 6 |
| Setup → Home transition | 350 ms (0 if reduced motion) | `easeOut` | fade + scale 0.98→1.0 |
| Setup scroll-to-step-2 | 400 ms (`jumpTo` if reduced motion) | `easeOutCubic` | scroll offset |
| Home day paging | 250 ms (`jumpToPage` if reduced motion or Δ>1) | `easeInOut` | page index |
| Home status repaint | 15 000 ms timer | — | `setState` |

Reduced motion is honoured via `MediaQuery.disableAnimationsOf` in PeriodCard, DayChip, SetupScreen, and HomeScreen. Haptics: `lightImpact` (period toggle, AI launch, share, rotate), `selectionClick` (grid toggle), `mediumImpact` (sample load, activate, apply profile).

### 2.5 Custom Painting (must be reimplemented in Compose `Canvas`)

**`_WavyProgressPainter`** — one polyline sampled every **1 px** from `startX` to `endX`:
```
centerY  = height/2
envelope = min(clamp((x-start)/12,0,1), clamp((end-x)/12,0,1))
smooth   = envelope²(3-2·envelope)                    // smoothstep, flattens ends over 12px
y        = centerY + amplitude·smooth·sin(2π·x/wavelength − phase)
```
Draw full path in `trackColor`; then `save → clipRect(0,0,width*value,height) → draw same path in activeColor → restore`. Defaults: `height 6`, `amplitude 2.8` (call site 2.5), `wavelength 26`, `strokeWidth 2.2`, `StrokeCap.round`, `StrokeJoin.round`.

**`_AlignmentOverlayPainter`** — `pad 16`, `tickLen 22`, `stroke 2.5`, 4 corner brackets; when grid on, 2 vertical + 2 horizontal lines at thirds, `action @ 0.22`, stroke 1.

**`_EdgeLight`** — `Positioned(top, left, right, height: 2)`; child `FractionallySizedBox(widthFactor: 0.3, alignment: Alignment(x, 0))` where `x = -0.3 + t·1.6`; fill `LinearGradient([c@0, c@0.5, c@0])`. Skipped entirely under reduced motion.

**`_BreathingDot`** — 6×6 circle, `BoxShadow(color: action@0.4, blurRadius: 2 + t·4)`.

### 2.6 Token Fidelity Defects (do not blindly copy)

1. `assets/tokens/relational.tokens.json` says `Inter`; Dart ships **Geist**. `google_fonts` is not a dependency; `AGENTS.md` is obsolete on this point.
2. JSON `actionSubtle` light `oklch(0.96 0.04 76.69)` ≈ `#FFEFD5` vs Dart `#FFF3D6`.
3. JSON `danger` `#C21725` vs Dart `#B3261E`; JSON `dangerSubtle` `#FFDFDA` vs `#F9DEDC`.
4. JSON declares `actionHover` and `success` colors that **do not exist in Dart**. `DESIGN.md` also lists success/successSubtle — unused.
5. JSON has only 3 accents; Dart ships 5, plus dark variants.
6. `PeriodVisuals` documents "odd = circle, even = rounded square" but returns `BorderRadius.circular(10)` unconditionally; the `period` argument is dead.
7. `DESIGN.md` says "three seed colors" in one place and "five accents" in another; the code is authoritative (five).

---

## 3. Screen & Component Inventory

### 3.1 SetupScreen — `lib/screens/setup_screen.dart` (2317 lines)
- **Purpose**: First-run funnel. Get a timetable in, validate it, save it, then walk the user through notification + exact-alarm permissions.
- **Layout**: `Scaffold` (no AppBar) → `SafeArea` → `SingleChildScrollView(padding h16/v20)` → `Column(start)`. Two mutually exclusive bodies: the *welcome guide* and the *step flow*.
- **Welcome guide**: brand row (48×48 r14 tile, "Jadwal" 24/w700, "Offline timetable tracker" 13) → "How Jadwal Works" card (r16, 3 numbered steps) → trust strip (`TrustPill` ×3: "100% Offline", "Instant alerts", "No sign-up") → `FilledButton` "Start with Schedule Photo" → `OutlinedButton` "Try Demo Schedule" → quiet `TextButton` "Step-by-step setup or manual import →".
- **Step flow**: compact brand row + "Guide" button → progress row (3 circles ⌀22, 2px connectors, "Step N of 3") → **Step 1 "Choose Assistant"** (photo-alignment promo, two quick tiles "Upload File"/"Try Sample", 3 assistant chips Gemini/ChatGPT/Claude, "Copy prompt", "Continue →") → **Step 2 "Review & Import"** (parsed preview card with teacher + "VERIFIED" chip + two `StatCell`s, or "Waiting for timetable data…"; import button; toggle "Paste raw text or upload file" → 6-line TextField + upload/clear) → **Step 3 "Class Reminders"** (Enable Notifications, Enable Alarms, "Start using Jadwal →").
- **State owned**: `_jsonController`, `_scrollController`, `_parsedTimetable`, `_lastCheckedClipboard`, `_hasPastedContent`, `_promptCopied`, `_recentlyLaunchedAi`, `_stepOneComplete`, `_showStepTwo`, `_stepOneExpanded`, `_showStepThree`, `_showWelcomeGuide`, `_isProcessing`, `_showManualJsonEditor`, `_errorMessage`, `_notificationsEnabled`, `_alarmsEnabled`, `_geminiInstalled`, `_chatGptInstalled`, `_claudeInstalled`.
- **Interactions**: photo pick (`ImagePicker`, max 2048², q90) → `PhotoAlignmentSheet.show` → auto-clipboard pickup on resume → import → save → advance. AI chips copy `kTimetablePrompt` and launch `com.google.android.apps.bard` / `com.openai.chatgpt` / `com.anthropic.claude` (fallback URLs `https://gemini.google.com/`, `https://chatgpt.com/`, `https://claude.ai/`).
- **Edge cases**: static listening dot (no looping animation), `FittedBox` + ellipsis everywhere, `Semantics(button:)` on every chip/tile, `liveRegion` on the error box, permission checks wrapped so plugin failure still advances, reduced-motion aware scroll + transition.
- **Key numbers**: page padding 16/20; step card r16 padding 16; step-number chip 26×26 r8; assistant icon well 36×36 r10; quick tile icon well 32×32 r8; preview card r12 with 1.5px action border; error box r10.

### 3.2 HomeScreen — `lib/screens/home_screen.dart` (1076 lines)
- **Purpose**: The day view and entry hub. Teacher name + live status subtitle, week strip, swipeable 7-day `PageView` of period cards with break connectors, manual "finished" overrides, overflow menu.
- **Layout**: 3 branches — loading spinner / error + Retry / main `Scaffold(appBar, body: SafeArea > Column[WeekStrip, 8, Expanded(PageView)])`. Each page is either a centered empty state or `ListView.builder(padding 16/12/16/24)` of `PeriodCard` + connector (`BreakIndicator` or a 0.5px divider with 24px insets).
- **AppBar**: 8×8 action dot + teacher name 17/w700; subtitle 13/w500 (`ValueKey(_appBarSubtitle)`); actions: optional red `notifications_off_rounded` warning + `more_vert`.
- **State owned**: `_teacherName`, `_timetable`, `_selectedDayPeriods`, `_selectedDayKey`, `_loading`, `_loadError`, `_refreshTimer` (15 s), `_deepLinkSub`, `_timetableDeepLinkSub`, `_timezoneRetryTimer`, `_previousActiveStatus`, `_pageController`, `_permissionsMissing`, `_exactAlarmMissing`, `_showFinishedOverride`, `_finishedOverridesByDay`, `_lastCheckedClipboard`.
- **Menu actions**: `edit` → `EditTimetableScreen`; `replace` → confirm → `StorageService.clear()` + `NotificationService.cancelAll()` + widget refresh → `pushReplacement(SetupScreen)`; `misc` → `MiscScreen`; `theme` → `ThemeBottomSheet`; `update` → `_checkManualUpdate()`.
- **Status copy**: `"Rest Day"` on Friday; `"Period N of M • SUBJECT"`; `"Next: SUBJ in 1h 5m"`; `"N periods today"`; `"All done for today!"`.
- **Clipboard ingestion**: on first frame + every resume, parse clipboard as timing profile → `ClipboardImportSheet` "Timing Profile Detected"; else as timetable → "Timetable Detected"; confirm → insert into library, activate, reschedule, refresh widget.
- **Edge cases**: Friday rest state, empty day state, all-finished full-page state (`_showFinishedOverride` is one-way per session), permission warning as a non-blocking icon, timezone retry capped at 5 (3/6/9/12/15 s), reduced-motion page jumps.

### 3.3 PeriodTimingsScreen — `lib/screens/period_timings_screen.dart` (948 lines)
- **Purpose**: Manage named timing profiles (1–15 periods), edit slot times, bulk-apply a profile onto the active timetable.
- **Layout**: `PopScope > Scaffold > Column[profile selector (horizontal `ChoiceChip` row), actions bar (status pill + share/rename/duplicate/delete), Expanded(SlotsList), bottom bar (Save Profile / Apply to Timetable)]`.
- **State**: `_loading`, `_profiles`, `_selectedProfileIndex`, `_periodCount` (default 9), `_activeAppliedProfileId`, `_timetableModified`, `_hasUnsavedProfileChanges`, `_deepLinkSub`.
- **Rules**: min 1 / max 15 periods; cannot delete the last profile; "Apply" rewrites start/end for every matching period across Sat–Thu; import accepts `jadwal://`, `JADWAL_PROFILE:`, `http(s)://`, or raw JSON.
- **Copy**: `"Period Timings"`, `"PROFILES"`, `"✓ In use in timetable"`, `"Saved profile"`, `"Apply Now"`, `"Maximum 15 periods supported."`, `"Cannot delete the only profile."`

### 3.4 SavedTimetablesScreen — `lib/screens/saved_timetables_screen.dart` (841 lines)
- **Purpose**: Schedule library — import files, snapshot current, activate/rename/duplicate/delete/export.
- **Layout**: `PopScope > Scaffold > ListView(padding 16)`: toolbar (`FilledButton.tonal` "Import File" + `OutlinedButton` "Save Current") → `"SCHEDULE LIBRARY (N)"` → pinned ACTIVE card + inactive cards → empty state ("No saved timetables yet.").
- **Card anatomy**: 36×36 r10 icon tile, name 15/w700 + "ACTIVE" badge (9.5/w800), "Teacher: …", share icon, overflow (activate / export / rename / duplicate / delete); metadata bar `"N classes • M days (Sat, Sun)"` + time span; inactive cards get "Activate This Schedule".
- **Export sheet**: `ExpandedTile` "Share File…" / "Save to Downloads Folder".
- **Rules**: active timetable cannot be deleted while others exist; file name sanitized `[^a-zA-Z0-9_-] → _`, empty → `Jadwal`; import strips extension and replaces `_` with spaces.
- **Copy**: `"Saved Timetables"`, `"ACTIVE"`, `"Import File"`, `"Save Current"`, `"Invalid Timetable File"`, `"Cannot delete the active timetable. Activate another first."`

### 3.5 EditTimetableScreen — `lib/screens/edit_timetable_screen.dart` (554 lines)
- **Purpose**: Direct grid editing — one column per period (max 15), one row per teaching day, with undo/redo.
- **Layout**: `PopScope(canPop: !hasChanges) > Scaffold > Column[Expanded(horizontal+vertical SingleChildScrollView > hand-built table), bottom Save bar]`.
- **Grid**: 44pt day gutter; 70pt period columns with `"P$p"` headers (long-press deletes column); 32×28 "+" tile while `periodCount < 15`; 44pt day labels; 70pt cells.
- **Cell states**: empty = dashed border r8 with centered "+"; filled = `"P$n"` 10/w700, subject 12/w700, classroom 10.5/w500; min height 52; border 1 empty / 1.5 filled.
- **Interactions**: tap → `PeriodEditSheet`; long-press filled → reorder sheet (`AppSheet`, `maxHeightFactor 0.7`, occupied targets disabled); header long-press → delete-column confirm; back → "Unsaved Changes" dialog.
- **`DashedBorderPainter`**: dash 4.0, space 3.0, stroke 1, radius 8, `shouldRepaint => false`.

### 3.6 MiscScreen — `lib/screens/misc_screen.dart` (523 lines)
- **Purpose**: Settings index.
- **Layout**: `PopScope > Scaffold > ListView(padding 16)` with section labels `"TIMETABLE CUSTOMIZATION"` and `"NOTIFICATIONS & REMINDERS"`.
- **Rows**: Saved Timetables (badge "N saved"), Period Timings (badge = active profile), Periods per Day (badge "N periods", opens 1–15 stepper sheet), Class Alerts & Alarms (tri-state repair: notifications → exact alarms → battery optimization), Send Test Notification, plus "Universal Institution Support" note card.
- **Card anatomy**: 42×42 r10 icon tile `action@0.12`, title 15/w600, subtitle 12, trailing badge 12/w600 r8 + chevron 20; card r14 padding 14, `borderSubtle@0.5`.
- **Copy**: `"Class Alerts & Alarms"`, `"Notifications & exact alarms active"`, `"Notifications active · Alarms restricted"`, `"Notifications disabled in system settings"`, `"Healthy"`/`"Fix"`, `"Send Test Notification"`, `"Periods per Day"`.

### 3.7 Component Catalog

#### PeriodCard — `lib/widgets/period_card.dart` (544)
API: `PeriodCard({period, showStatus = true, isVeryNext = false, isManuallyFinished = false, onToggleFinished})`.
Anatomy: 36×36 r10 numeral box (`secondary@0.1`, 15/w700) → 14 gap → subject 20 (w700 when active) + classroom chip (location icon 11, r6, `secondary@0.08`, border `secondary@0.15@0.5`) + time range 13/w500 tabular with en-dash → optional badge → optional 36×36 toggle (24×24 inner circle, 1.2px ring, `check_rounded` 13).
States: upcoming (`surface` + 1px `borderSubtle`), **active** (`actionSubtle` + **2px `action`**, both texts `action`, wavy progress bar + `"N left"`, plus the 2px `_EdgeLight` sheen), finished (`surfaceContainerHighest`, no border, text `borderMuted`, strikethrough, "Done" chip), status-hidden. Padding h16/v14, r12. Press scale 0.98/100 ms.
Semantics label: `"Period N, SUBJECT, CLASSROOM, start to end"`; toggle role button with `"Mark as finished"` / `"Done. Tap to mark as unfinished"`.

#### UpdateDialog — `lib/widgets/update_dialog.dart` (923)
API: `UpdateDialog({release})` + static `show()`. Dialog r24, maxWidth 480, header ("UPDATE AVAILABLE" pill, `"Jadwal {tag}"` 18/w700), changelog box (maxHeight 200, bullets 12.5/h1.35), assurance box (arch + safety lines), optional permission banner (unknown sources), optional error box. Three action modes: idle (`"Download Update (64-bit APK)"`), downloading (% **JetBrainsMono** + `LinearProgressIndicator` + bytes + Background/Cancel), downloaded (`"Install Update Now"`).
Holds 11 fields incl. `_detectedArch`, `_downloadProgress`, `_downloadedFilePath`, `_canInstallUnknownApps`; re-checks install permission on resume.
Copy: `"Safe update: All saved timetables, widgets, and settings will remain untouched."`, `"Detecting device architecture…"`, `"Update downloaded and ready"`, `"Later"`.

#### PhotoAlignmentSheet — `lib/widgets/photo_alignment_sheet.dart` (823)
API: `PhotoAlignmentSheet({imageBytes, originalPath, geminiInstalled, chatGptInstalled, claudeInstalled, onShared})` + static `show()`.
Anatomy: sheet 90% height, top r16; header (38×38 r10 `actionSubtle`, title 16/w700); viewfinder (`InteractiveViewer` min 0.6 / max 4.0, boundaryMargin 40; `RotatedBox`; `_AlignmentOverlayPainter`; floating pill with Rotate / Grid / Reset buttons ≥44×44); 3 guidance chips ("Level & straight", "All days visible", "Clear lighting"); prompt notice (`actionSubtle`, `action@0.2` border); 4 share tiles (Gemini / ChatGPT / Claude / More, minHeight 64).
Behaviour: sharing writes `kTimetablePrompt` to clipboard, rotates+saves the image (`ImageAlignmentService`), fires the target package, calls `onShared(name)`. Zoom/pan is **viewport-only and discarded** — the shared image is only rotated.

#### PeriodEditSheet — `lib/widgets/period_edit_sheet.dart` (452)
Add/edit one period: subject field, class dropdown (`kClassOptions` CL 1–CL 10), start/end time buttons, validation (`^\d{1,2}:\d{2}\s(AM|PM)$`, start < end), subject saved `.trim().toUpperCase()`, defaults from `defaultTimingForPeriod`. Title `"Period N — {Day}"` 17/w700; Save button h48 r12.

#### TimetableFileImportSheet — `lib/widgets/timetable_file_import_sheet.dart` (302)
"File opened" summary: badge pill, name 20/w700, `"Teacher: X"`, summary card with 2 `StatCell`s + daily span, primary "Activate" / secondary "Save to Library" / "Dismiss". Returns `TimetableImportAction.{activate, saveOnly}` or null.

#### WavyProgressBar — `lib/widgets/wavy_progress_bar.dart` (288)
`{value, activeColor, trackColor, height 6, amplitude 2.8, wavelength 26, strokeWidth 2.2, animate true, valueCurve easeInOutCubic, valueDuration 600ms}`. Geometry in §2.5.

#### ThemeBottomSheet — `lib/widgets/theme_bottom_sheet.dart` (253)
"Mode" (2 `_ModeChip`s: Light/Dark, 150 ms animated) + "Accent" (5 swatches: 34×34 ring, 24×24 fill, check glyph, glow `activeGlow@0.35`). Writes `themeNotifier`/`accentNotifier` + `StorageService`.

#### ClipboardImportSheet — `lib/widgets/clipboard_import_sheet.dart` (240)
`{title, badge, name, details, confirmLabel, icon}` → returns `bool?`. Badge pill, title 22/w600 (**Newsreader — missing font**), preview card (44×44 r12 tile + name 15/w600 + details 12.5), confirm `FilledButton`, "Dismiss".

#### ProfileImportDialog — `lib/widgets/profile_import_dialog.dart` (237)
`AlertDialog` r18: title row (40×40 `action@0.12` + `schedule_rounded`), name card, `"SLOT PREVIEW"` list (maxHeight 180, 0.5px separators), note row. Actions: Cancel (text) / "Add to Profiles" (filled, minSize 120×44).

#### PeriodSlotCard — `lib/widgets/period_slot_card.dart` (179)
Row: 32×32 r8 `action@0.12` `"P$n"` badge → start `TimePickerChip` (Expanded 5) → `arrow_forward_rounded` → end chip (Expanded 5) → duration badge (minWidth 36, `"{d}m"` or red `"!"`). Invalid duration → `danger@0.5` border.

#### AppFeedback — `lib/widgets/app_feedback.dart` (133)
`showSuccess/showError/showInfo/show`. Clears snackbars; floating, elevation 4, r12, 1px border. Light bg `#1A1612` / fg `#F5F2EB` / border `#403A33`; dark bg `surfaceContainerHighest`. Icon 20 (success→action, error→danger), text 13.5/w500/h1.3. Durations 3 s (success/info), 4 s (error).

#### DayChip — `lib/widgets/day_chip.dart` (128)
`{dayKey, label, date, isSelected, isToday, isFriday, onTap, colors}`. `AnimatedContainer` 200 ms, minHeight 52, r12. Colors: bg = `(friday||selected) ? actionSubtle : today ? surface : surfaceContainerHighest`; border = `(selected||today) ? action @1.5 : friday ? borderMuted : borderSubtle @1`; text `borderMuted`… Friday is **disabled** (`onTap: null`, semantics `"rest day"`). Layout: label (`labelSmall`) / day number (`titleMedium` w700) / 8×8 dot when today.

#### SlotsList — `lib/widgets/period_timings/slots_list.dart` (110)
`ListView(padding 16)` of inline `BreakIndicator`s (gap ≥35 → `"Lunch • Nm"`, ≥15 → `"Recess • Nm"`, else `"Break • Nm"`) + `PeriodSlotCard`s + a `Wrap` with "Add Period N+1" / "Remove Period N".

#### BreakIndicator — `lib/widgets/break_indicator.dart` (99)
`Padding(v8)` → Row[1px line, pill (r20, padding h10/v4, 0.8px border, icon 12 — `restaurant_outlined` if label contains "lunch" else `coffee_rounded`, text 11 ls 0.2), 1px line]. `isNow` → `actionSubtle` + `action@0.35` border + `"NOW • "` prefix. Semantics: `"Currently on break: …"` / `"Scheduled break: …"`.

#### WeekStrip — `lib/widgets/home/week_strip.dart` (90)
Container margin h8, padding 8, r14, `borderSubtle@0.5`; week-range label (`labelSmall` w600, 2 lines); `Wrap(spacing 4, runSpacing 4)` of `DayChip`s sized by `LayoutBuilder` (5 across, or 4 when narrow/large text).

#### AppDialog — `lib/widgets/app_dialog.dart` (80)
`AppDialog.confirm({title, body, confirmLabel, cancelLabel = 'Cancel', danger = true})` → `AlertDialog` r16; cancel is a text button; confirm is `danger ? TextButton(foreground danger, w700) : FilledButton(w700)`.

#### AppSheet — `lib/widgets/app_sheet.dart` (76)
Canonical sheet chrome: `showModalBottomSheet(isScrollControlled, transparent)` → container 90% max height, `surface`, top r16, padding 16/12/16/24 → `SafeArea` → `SingleChildScrollView`. Exports `DragHandle` (36×4, r2).

#### StatCell — `lib/widgets/stat_cell.dart` (58)
Returns `Expanded` — must be inside a Row. `{label, value, colors, labelSize 11, labelWeight w600, uppercase true, maxLines 1}`. Label ls 0.5 `textSecondary`; value 13/w600 `textPrimary`.

#### time_picker_helper — `lib/widgets/time_picker_helper.dart` (58)
`parseHmmA`, `parseHmmATimeOfDay`, `formatHmmA`, `gapMinutesHmmA`, `pickHmmATime` (wraps `showTimePicker` with `alwaysUse24HourFormat: false`). Regex `^(\d{1,2}):(\d{2})\s(AM|PM)$`.

#### TrustPill — `lib/widgets/setup/trust_pill.dart` (36)
Icon 13 `action` + 4 gap + text 11/w500 `textSecondary`, 1 line ellipsis. No chrome.

#### BrandIcon — `lib/widgets/brand_icons.dart` (32)
Material-icon stand-ins: Gemini `auto_awesome` `#1A73E8`, ChatGPT `chat_bubble_outline` `#10A37F`, Claude `flare` `#D97757`.

---

## 4. State Management & Data Flow

### 4.1 State Holders

| Holder | Scope | Type | Responsibilities |
|---|---|---|---|
| `themeNotifier` | app-wide | `ValueNotifier<ThemeMode>` | light/dark/system |
| `accentNotifier` | app-wide | `ValueNotifier<String>` | accent preset key |
| `EditTimetableController` | per-edit-screen | `ChangeNotifier` | deep-copied timetable map, `periodCount`, undo/redo (cap 50), `hasChanges`, `save()` |
| Screen state | per-screen | `setState` in `StatefulWidget` | everything else |

**`EditTimetableController`** details:
- Fields: `_timetable` (deep copy, 1 level), `_periodCount` (floor 9, ceiling 15 enforced by callers), `_undoStack`, `_redoStack` (`_maxStackDepth = 50`), `_hasChanges`.
- Mutators push undo first: `createPeriod`, `editPeriod`, `deletePeriod`, `addPeriodColumn` (cap 15), `removePeriodColumn` (rejects at 1, renumbers subsequent periods down), `reorderPeriod`.
- `save()`: `{teacher:'', timetable}` → re-read live teacher → `saveTimetable` → `savePeriodCount` → `scheduleAll` → `updateWidget`; clears stacks; returns `false` on any exception.
- **Known bugs to fix, not port**: `setPeriodCount()` mutates without pushing undo or setting `_hasChanges` (never persisted); `reorderPeriod` pushes undo before validating and can create duplicate/missing period numbers; `undo()` recomputes `_hasChanges` from stack emptiness while `redo()` always sets `true`.

### 4.2 Data Flow

```
UI event
  └─ screen/service call
       ├─ StorageService (SharedPreferences JSON blobs)
       ├─ NotificationService (cancelAll → N × zonedSchedule, serialized via _scheduleQueue)
       └─ WidgetDataService (compute widget JSON → setString → HomeWidget.updateWidget → native alarms)
  └─ setState / notifyListeners → rebuild
```

No unidirectional loop, no repository layer, no observable streams except two `BroadcastStream`s in `DeepLinkService`.

### 4.3 Notification Engine (highest-risk subsystem)

- **Channel**: id `period_reminders`, name `Period Reminders`, description `Reminds you 5 minutes before each class period`, `Importance.high`, `Priority.high`, category `reminder`, colour `#D4930D`, `groupKey 'com.jadwal.period_reminders'`, `onlyAlertOnce`, `timeoutAfter 600000 ms`. No explicit sound/vibration → platform defaults. Created lazily by the plugin.
- **IDs**: `dayIndex * 100 + periodNumber`, where `dayIndex` is the index into `kDayKeys` (sat=0 … thu=5). Test notification id `9999`.
- **Lead time**: start − 5 minutes.
- **Scheduling**: `zonedSchedule(..., matchDateTimeComponents: DateTimeComponents.dayOfWeekAndTime, uiLocalNotificationDateInterpretation: absoluteTime)`. First occurrence computed with calendar arithmetic (`TZDateTime` + daysAhead), never in the past. A period at 00:00–00:04 shifts the reminder weekday backward.
- **Mode**: `exactAllowWhileIdle` if `AlarmManager.canScheduleExactAlarms()`, else `inexactAllowWhileIdle`. One retry with inexact on exception; a second failure sets `allSucceeded = false`.
- **Cancel**: every run starts with `plugin.cancelAll()` — wipes the test notification too. No diffing.
- **Reschedule triggers**: app start, Home load, edit save, import/activate, library activate, timing-profile apply, app resume **if tz offset/id changed**, and the plugin's own boot receiver.
- **Timezone**: `flutter_timezone` → IANA id, validated against `DateTime.now().timeZoneOffset`; 19 hard-coded aliases (e.g. `Asia/Calcutta→Asia/Kolkata`, `US/Eastern→America/New_York`); falls back to a 12-month offset-matching scan, then a synthetic fixed-offset `GMT±HH:MM` location.
- **Gap**: no `ACTION_TIMEZONE_CHANGED` / `ACTION_TIME_CHANGED` receiver. Weekly alarms are stale between a tz/DST change and the next app resume.
- **Permissions**: `POST_NOTIFICATIONS` is requested **on every cold start** inside `init()` (no rationale UI). `hasExactAlarmPermission()` returns `true` on non-Android and on channel exception, `false` on a `null` reply. `requestExactAlarmPermission()` launches `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` with `package:` and then returns **`false`** even on successful launch — callers must re-check on resume.
- **Test notification**: `show(9999, 'Notification Test', 'Class reminders are working properly.')`.

### 4.4 Persistence Keys (`SharedPreferences`)

| Key | Type | Content | Written by |
|---|---|---|---|
| `timetable_json` | String | live timetable `{teacher, timetable{6 days}}` | `saveTimetable` |
| `timetable_loaded` | bool | advisory flag | `saveTimetable` |
| `theme_mode` | String | `system`/`light`/`dark` | `saveThemeMode` |
| `accent_name` | String | accent key, default `default` | `saveAccent` |
| `period_count` | int | period columns, default 9 | `savePeriodCount` |
| `finished_overrides_<day>` | String (JSON int list) | manually-finished period numbers | `saveFinishedOverrides` |
| `timing_profiles` | String (JSON array) | `[{id,name,slots:{"1":["7:20 AM","8:05 AM"]}}]` | `saveTimingProfiles` |
| `active_timing_profile_id` | String | applied profile id | `saveActiveProfileId` |
| `saved_timetables_library` | String (JSON array) | `[{id,name,createdAt,updatedAt,data}]` | `saveSavedTimetables` |
| `active_saved_timetable_id` | String | active library entry | `saveActiveTimetableId` |
| `dismissed_clipboard_hashes` | `List<String>` | ≤50 decimal `String.hashCode` values | `markClipboardTextDismissed` |
| `widget_data` | String (JSON) | widget snapshot (read natively as `flutter.widget_data`) | `WidgetDataService` |
| `last_github_update_check_time` | int | epoch ms, 24 h cooldown | `UpdateService` |

- No schema version on any blob (only the `.jadwal` export carries `format_version: 1`, and nothing reads it).
- `clear()` removes **only** `timetable_json`, `timetable_loaded`, `active_saved_timetable_id`, and `finished_overrides_*`. The library, profiles, theme, accent, period count and clipboard hashes survive a "replace timetable".

### 4.5 Async Risk Summary for the Port

1. Boot is a serial blocking chain before first frame → move to `Application`/suspend init with a `StateFlow<BootState>`.
2. `if (_initialized) return` is not concurrency-safe → use a `Mutex` or `lazy` suspend init.
3. `_scheduleQueue` future-chaining is the only scheduler mutex → replace with `Mutex.withLock` / conflation actor.
4. `unawaited(...)` widget refreshes have no error surface → lifecycle-owned scope.
5. `scheduleAll` returns a bool every caller ignores → model a sealed `ScheduleResult` and persist last failure.
6. Exact-alarm permission is a snapshot → re-check before each schedule and on `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
7. `requestExactAlarmPermission()` returning `false` after a successful launch → use an `ActivityResult`-style flow instead of a boolean.
8. Notification permission requested on every cold start → one `RequestPermission` launcher with rationale.
9. No tz-change receiver → add one; `setRepeating` is not DST-safe, so re-arm on each fire.
10. `cancelAll`-then-recreate → diff desired vs scheduled by stable ID to avoid a zero-alarm window.
11. `_doScheduleAll`'s day loop is outside `try` → validate each day entry, continue per entry.
12. Edit `save()` spans four stores without a transaction → Room transaction for data, best-effort effects after.

---

## 5. Navigation & Route Mapping

Navigator 1.0, imperative only. There are no URLs, no guards, no auth.

| From | Action | To | Arguments | Result |
|---|---|---|---|---|
| `main.dart` | cold start | `HomeScreen` or `SetupScreen` | — | `startOnHome = timetable != null` |
| `SetupScreen` | import complete | `HomeScreen` | — | `pushReplacement` with fade+scale 350 ms |
| `HomeScreen` | overflow → edit | `EditTimetableScreen(timetable)` | full timetable map | `bool` → reload if true |
| `HomeScreen` | overflow → misc | `MiscScreen` | — | `bool` → always reload |
| `HomeScreen` | overflow → replace | `SetupScreen` | — | `pushReplacement` after `clear()` |
| `HomeScreen` | overflow → theme | `ThemeBottomSheet` (modal) | — | — |
| `HomeScreen` | permission icon | `AppDialog.confirm` → settings | — | — |
| `HomeScreen` | update available | `UpdateDialog.show` | `release` | — |
| `HomeScreen` | clipboard detected | `ClipboardImportSheet` → confirm | title/badge/name/details | `bool?` |
| `HomeScreen` | deep link profile | `ProfileImportDialog` | `profile` | `bool?` |
| `HomeScreen` | deep link file | `TimetableFileImportSheet` | data, name | `TimetableImportAction?` |
| `MiscScreen` | row tap | `SavedTimetablesScreen` | — | `bool` folded into `_timetableModified` |
| `MiscScreen` | row tap | `PeriodTimingsScreen` | — | `bool` folded |
| `MiscScreen` | periods/day | stepper bottom sheet | — | saves `period_count` |
| `EditTimetableScreen` | cell tap | `PeriodEditSheet` (modal) | dayKey, periodNumber, existing | save/delete callbacks |
| `PeriodTimingsScreen` | slot tap | `pickHmmATime` (time picker) | current, fallback | `String?` |
| `SavedTimetablesScreen` | export | export bottom sheet | — | — |

**Back handling**: `PopScope(canPop: false)` + explicit `Navigator.pop(bool)` on Misc, PeriodTimings, SavedTimetables. `PopScope(canPop: !hasChanges)` + discard dialog on EditTimetable.

### 5.1 Deep Links

| Form | Notes |
|---|---|
| `jadwal://profile?data=<payload>` | Custom scheme, any host. Canonical profile link. |
| `https://dariokisumo.github.io/p#<payload>` | App Link, `autoVerify=true`, pathPrefix `/p` |
| `https://dariokisumo.github.io/profile…` | App Link, pathPrefix `/profile` |
| `JADWAL_PROFILE:<payload>` | Bare text code (clipboard / chat) |
| Share-target `text/plain` | Any shared text is parsed as profile-then-timetable |
| File VIEW/SEND | `content:`/`file:` URIs with `.jadwal` / `.json` are read and parsed |

Native intake order (`MainActivity.handleDeepLink`): `intent.data` → extras `data`/`payload`/`profile` (bare values wrapped as `jadwal://profile?data=`) → `ACTION_SEND` text → `content`/`file` stream → `EXTRA_STREAM`. Delivered via `onDeepLink` method call **and** cached for `getInitialDeepLink` (consume-once).

---

## 6. Dependencies & Third-Party Libraries

| Source package | Constraint | Purpose | Used by | Target replacement |
|---|---|---|---|---|
| `flutter` | sdk | UI framework | everything | Jetpack Compose (`androidx.compose.material3`, `activity-compose`) |
| `file_picker` | `^8.0.0+1` | Import `.json`/`.jadwal` | setup, saved timetables | `ActivityResultContracts.OpenDocument` (SAF), no lib |
| `image_picker` | `^1.1.2` | Photo picker (API 33+ native) | setup | `ActivityResultContracts.PickVisualMedia` |
| `shared_preferences` | `^2.2.3` | All persistence (JSON blobs) | storage/update/widget | DataStore Preferences or Room + migration reader |
| `flutter_local_notifications` | `^17.2.2` | Weekly period reminders | notification service | `NotificationManagerCompat` + `AlarmManager.setExactAndAllowWhileIdle`, own boot receiver |
| `timezone` | `^0.9.4` | tz database for `zonedSchedule` | notification service | `java.time.ZoneId` / `ZonedDateTime` |
| `intl` | `^0.19.0` | Date/time formatting | time picker, edit sheet, widget data | `java.time.format.DateTimeFormatter` |
| `permission_handler` | `^11.3.1` | Notification + battery-optimization permissions | notification, home, misc | `RequestPermission` launchers + `PowerManager.isIgnoringBatteryOptimizations` |
| `flutter_timezone` | `^5.1.0` | Device IANA tz id | notification service | `ZoneId.systemDefault().id` |
| `android_intent_plus` | `^5.2.0` | Open system settings pages | update service | `Intent(ACTION_*)` + `startActivity` |
| `home_widget` | `^0.7.0` | Bridge to the Glance widget | widget data service | direct Glance `updateAll` |
| `flutter_test` (dev) | sdk | Test harness | 10 test files | JUnit5 + `kotlinx-coroutines-test` + Robolectric + Compose UI test |
| `flutter_lints` (dev) | `^4.0.0` | Lint preset | — | ktlint / detekt |
| `flutter_launcher_icons` (dev) | `^0.14.3` | Icon generation | — | one-off Image Asset |

**Android/Gradle**: AGP 8.7.0, Kotlin 2.1.0, Compose compiler plugin 2.1.0, `compileSdk`/`targetSdk` 36, `minSdk` 24, Java/Kotlin target 11, core library desugaring on. Global pins to remove after Flutter is gone: `androidx.core → 1.13.1`, `androidx.activity → 1.8.2`. Runtime deps already present: `glance-appwidget 1.1.1`, `glance-material3 1.1.1` (unused), `compose-bom 2024.12.01`.

**Fonts**: ship `Geist` (400/500/600/700) and `JetBrainsMono-Regular` into `res/font`. `Newsreader` is referenced but absent — either add it or drop to Geist.

---

## 7. Domain & Data Models

### 7.1 `Period` — `lib/models/period_model.dart`

| Field | Type | Nullable | JSON key | Notes |
|---|---|---|---|---|
| `periodNumber` | `int` | no | **`period`** | `int` or `int.tryParse(toString())`, else **`0`** (silent) |
| `subject` | `String` | no | `subject` | `toString() ?? ''` |
| `classroom` | `String` | no | `classroom` | same |
| `start` | `String` | no | `start` | canonical `h:mm AM/PM` |
| `end` | `String` | no | `end` | same |

No `copyWith`, no `==`/`hashCode`. `toJson` emits exactly the five keys in order `period, subject, classroom, start, end`.

Derived:
- `startTime`/`endTime` → today's `DateTime` from `TimingProfile.parseTimeToMinutes`, `null` if unparseable.
- `status` → `upcoming` if either time is null or `now < start`; `finished` if `now > end`; else `active`. Unparseable ⇒ **permanently upcoming**.
- `progress` → `null` unless active; `elapsed/total` clamped 0..1; `null` if zero-length.
- `minutesUntilStart` → truncated minutes, `null` if already started.
- `minutesRemaining` → only when active, **minimum 1**.
- `static gapInMinutes(a, b)` → may be negative.
- `static breakLabel(gap, prev)` → `"Lunch Break"` if gap ≥ 30 and previous ends 12:00–14:59; `"Recess"` if gap ≤ 25; else `"Break"`.
- `static formatMinutes(n)` → `"2h 5m"`, `"1h"`, `"45m"`.

### 7.2 `SavedTimetable` — `lib/models/saved_timetable.dart`

| Field | Type | Default on parse |
|---|---|---|
| `id` | `String` (final) | epoch-millis string |
| `name` | `String` (mutable) | `'Untitled Schedule'` |
| `createdAt` | `DateTime` (mutable) | `DateTime.now()` |
| `updatedAt` | `DateTime` (mutable) | `DateTime.now()` |
| `data` | `Map<String,dynamic>` (mutable) | synthesized `{teacher, timetable}` from flat shape |

Getters: `teacher` (trimmed, else `'Teacher'`), `totalClasses`, `activeDays` (`Sat, Sun, …` — **`substring(1,3)` throws on keys shorter than 3 chars`**), `timeSpan` (`"8:00 AM – 4:10 PM"`, **en dash U+2013**), `toFileContent()` → `.jadwal` envelope `{app:'jadwal', format_version:1, id, name, createdAt, updatedAt, teacher, timetable}`.

### 7.3 `TimingProfile` — `lib/models/timing_profile.dart`

| Field | Type | Notes |
|---|---|---|
| `id` | `String` | epoch millis |
| `name` | `String` | default `'Schedule'` |
| `slots` | `Map<int, List<String>>` | `[start, end]` canonical strings; int keys stringified on write |

Time grammar (canonical, app-wide):
- 12-hour: `^0?(\d{1,2}):(\d{2})\s*(AM|PM)$` (case-insensitive), hour 1–12.
- 24-hour: `^0?(\d{1,2}):(\d{2})$`, hour 0–23.
- `formatMinutesToTime` always emits `h:mm AM/PM` (`"12:00 AM"`, `"2:00 PM"`), wrapping ≥1440 modulo 24 h.
- `getTimingFor(n)` returns the **live internal list** for a valid slot, else `defaultTimingForPeriod(n)`.
- `defaultProfile(periodCount: 9, timetable)` seeds from the first occurrence of each period in the timetable, then fills 1..periodCount from the bell schedule.

### 7.4 Timetable JSON Schema (the app's interchange format)

```json
{
  "teacher": "TEACHER NAME",
  "timetable": {
    "saturday": [
      { "period": 7, "subject": "HAD", "classroom": "CL 6", "start": "2:00 PM", "end": "2:40 PM" }
    ],
    "sunday": [], "monday": [], "tuesday": [], "wednesday": [], "thursday": []
  }
}
```

- **Exactly six day keys**, lowercase, **no `friday`**. Days outside `kDayKeys` are silently dropped.
- Only occupied cells are emitted.
- Times must be `h:mm AM/PM`.

**Validator pipeline** (`json_validator.dart`):
1. `sanitizeJson` — strip markdown fences, take the outermost `{…}`.
2. `validate` — teacher resolution priority `teacher` → `teacher_name` → `teacherName` → `name`, then `.trim()`, empty → `'Teacher'`.
3. `timetable` must be a Map, else `Missing or invalid "timetable" field (expected an object).`
4. Day keys lowercased + trimmed; duplicates: last wins.
5. Missing days auto-heal to `[]`; non-list day → error.
6. Per entry: must be a Map; `period` must parse as int; `subject`/`classroom`/`start`/`end` must be non-empty after trim; times normalised via `parseTimeToMinutes` → `formatMinutesToTime` (`"14:00"` → `"2:00 PM"`, `"2:00PM"` → `"2:00 PM"`).
7. Output is exactly `{teacher, timetable}` — every other top-level key and unknown day is dropped. Extra keys **inside** a period object survive.
8. First error aborts the whole import.

Exact error strings: `The file does not contain a JSON object at the top level.` / `Missing or invalid "timetable" field (expected an object).` / `The value for "$day" must be a list of periods, but something else was found.` / `Entry #N in "$day" is not a valid object.` / `… is missing the "period" number.` / `… has a non-numeric "period" value.` / `… is missing a valid "$field" value.` / `… has an invalid "start" time format ("$raw"). Expected something like "2:00 PM" or "14:00".`

### 7.5 Timing-Profile Share Codec (`timing_profile_codec.dart`)

Primary wire format `JP\x01` (compact binary, big-endian):

| Offset | Bytes | Meaning |
|---|---|---|
| 0–2 | `4A 50 01` | magic `'JP'` + version 1 |
| 3 | 1 | name length (≤255 bytes, **may split UTF-8**) |
| 4.. | n | UTF-8 name |
| next | 1 | slot count (≤255) |
| next | 5 × count | `period u8`, `startMin u16`, `endMin u16` |

Encoded as `base64Url` **with `=` stripped**. Fallback (when not every slot has 2 parseable times): `base64Url(jsonEncode(profile.toJson()))` **with padding kept**.

Decode accepts: the compact form, the JSON form, zlib-inflated payloads, bare JSON, and any of four textual wrappers (`jadwal://profile?data=`, `JADWAL_PROFILE:`, `https://…/p#`, leading `p/`). Returns `null` on any failure with no message.

`formatShareText` emits a header, one `"• Period N: start – end"` line per slot, then both a link and an import code.

### 7.6 Bell Schedule (`period_schedule.dart`)

| Period | Start | End |
|---|---|---|
| 1 | 7:20 AM | 8:05 AM |
| 2 | 8:05 AM | 8:50 AM |
| 3 | 9:45 AM | 10:30 AM |
| 4 | 10:30 AM | 11:15 AM |
| 5 | 11:30 AM | 12:10 PM |
| 6 | 12:10 PM | 12:55 PM |
| 7 | 2:00 PM | 2:40 PM |
| 8 | 2:40 PM | 3:20 PM |
| 9 | 3:30 PM | 4:10 PM |

Periods > 9: `start = 970 + (n-10)*45` minutes, `end = start + 40`.

### 7.7 Weekday Map

`DateTime.weekday` 1=Mon … 7=Sun → `monday…sunday`. `friday` is produced but has no timetable column — every consumer must handle the empty case.

### 7.8 Data Risk Register (carry into the port)

1. `SavedTimetable.fromJson` casts `createdAt` to `String?` → a numeric timestamp throws → `loadSavedTimetables` returns `[]` → the next save **overwrites the intact library**. Coerce, never cast.
2. No schema version on any blob → sniff shape, don't look for a version.
3. `saveTimetable` writes 3 keys non-atomically, the third in a swallowing catch → live and library can diverge silently.
4. IDs are epoch-millis strings → same-millisecond collisions patch **every** matching library entry. Use UUIDs.
5. `clear()` deliberately/accidentally keeps library + profiles + theme. Decide and document.
6. Corrupt `timing_profiles` render as a default in memory, then get destroyed on the next write.
7. `loadTimingProfiles` **writes** on a read when the key is absent (side-effecting read).
8. `activeDays` throws `RangeError` on day keys shorter than 3 chars.
9. `Period.fromJson` silently coerces a bad `period` to `0` and bad times to `''` → permanently "upcoming" card, no error.
10. The validator silently deletes unknown days (e.g. a `friday` column) with a *successful* import.
11. Field-name whitespace and NBSP/smart quotes are not healed by the validator.
12. Compact codec truncates names at 255 **bytes** and can split a multi-byte char → whole profile fails to import, silently.
13. Codec padding is asymmetric between the two encode paths.
14. `getTimingFor` returns the live internal list — caller mutation corrupts the profile.
15. `loadPeriodCount` returns `max(stored, maxPeriodInTimetable)` — lowering the count is silently overridden.
16. `finished_overrides` decode is all-or-nothing (`e as int`), one double loses the whole day.
17. Clipboard dismissal hashes use Dart `String.hashCode` — unstable across versions and platforms.
18. Friday is a live semantic hole: produced by `kWeekdayMap`, absent from `kDayKeys`, dropped by the validator, labelled by `kDayLabels`.

---

## 8. API & Backend Integration

**There is no backend.** No accounts, no sync, no telemetry, no auth. The app is offline by design (PRODUCT.md principle 2).

### 8.1 GitHub Releases Update Check

- **Endpoint**: `GET https://api.github.com/repos/leyolsy/Jadwal/releases/latest`
- **Headers**: `User-Agent: Jadwal-Android-App`, `Accept: application/vnd.github+json`
- **Timeouts**: 5 s connect, 6 s response; any non-200 or exception → `null`.
- **Cooldown**: 24 h, persisted as `last_github_update_check_time` (epoch ms), written only after a 200.
- **Fields used**: `tag_name`, `name`, `body`, `html_url`, `assets[].name`, `assets[].browser_download_url`.
- **Asset selection**: filename lowercased, `.apk` only; contains `arm32`/`v7a`/`armeabi` → arm32; contains `arm64`/`v8a` → arm64; otherwise fills both `arm64Url` and `fallbackApkUrl`.
- **Version comparison**: strip leading `v`/`V`; cut remote at first `-`, local at first `+`; split on `.`; non-numeric → 0; pad to 3; compare major/minor/patch only.
- **Changelog parsing**: keep `-`, `*`, `1.` bullets; skip headings, tables, fences, `---`, and lines containing `downloads & architecture` or `verification & hashes`; strip `**`, `*`, `` ` ``; max 5 bullets; empty → canned text.
- **Download**: direct `HttpClient` (15 s connect, ≤5 redirects) to `getExternalFilesDir(DIRECTORY_DOWNLOADS)` as `jadwal-<tag>-<arch>.apk`, or `DownloadManager` with `VISIBILITY_VISIBLE_NOTIFY_COMPLETED` + auto-install on completion (runtime receiver, lost on process death).
- **Install**: `FileProvider` (`com.example.jadwal.fileprovider`) → `ACTION_VIEW` with `application/vnd.android.package-archive`, pre-granting URI read to every resolved handler. Requires `REQUEST_INSTALL_PACKAGES` + `canRequestPackageInstalls()`.

### 8.2 Platform Channel — `com.jadwal/exact_alarm` (19 methods)

Despite the name, this single channel carries every native capability.

| Method | Args | Returns |
|---|---|---|
| `canScheduleExactAlarms` | — | bool (`true` below API 31) |
| `requestExactAlarm` | — | bool (`true` only if already granted or below API 31) |
| `scheduleMidnightAlarm` | — | `true` |
| `schedulePeriodicRefresh` | — | `true` |
| `getDeviceArchitecture` | — | `"arm64"` \| `"arm32"` |
| `getAppVersion` | — | versionName |
| `getTimeZoneId` | — | IANA id |
| `getInitialDeepLink` | — | string \| null (consume-once) |
| `shareText` | `{text, title}` | bool |
| `getDownloadDirectory` | — | absolute path |
| `installApk` | `{filePath}` | bool |
| `canInstallUnknownApps` | — | bool |
| `openInstallUnknownAppsSettings` | — | bool |
| `downloadWithDownloadManager` | `{url, fileName, title}` | long download id |
| `shareFile` | `{content?, fileName, title, mimeType, text?, package?, filePath?}` | bool |
| `saveFileToDownloads` | `{fileName, content}` | `"Download/<name>"` \| null |
| `isAppInstalled` | `{package}` | bool |
| `launchAppOrUrl` | `{package?, url}` | bool |
| `openSystemSettings` | `{action}` | bool |

Plus an inbound `onDeepLink` method call fired natively when a URL resolves.

### 8.3 Home-Screen Widget Bridge

- Flutter writes `SharedPreferences` key `widget_data` (native sees `flutter.widget_data`) after every data change.
- Native reads `getSharedPreferences("FlutterSharedPreferences")` → `flutter.widget_data`, and sources from `flutter.timetable_json`.
- Schema:

| `type` | Keys | Rendering |
|---|---|---|
| `no_timetable` | — | "Jadwal" + "Tap to set up timetable" |
| `no_classes_today` | `dayName` | day name + "No classes today" |
| `today` | `dayName`, `periodCount`, `currentPeriod?`, `nextPeriod?`, `timeUntilNext?` | day name, "N periods", "Now: X", "Next: Y (Zm)" |
| `error` | `message` | "Jadwal" + error text |
| `loading` | — | parsed natively but **never written** by Dart (dead) |

- Widget is a **snapshot**: "Now:"/"Next:" are computed in Dart at write time; the 5-minute alarm only re-renders stale strings.
- Native alarms: `MidnightReceiver` (request 7701, `setExactAndAllowWhileIdle` when permitted, action `com.example.jadwal.MIDNIGHT_REFRESH`, `exported="true"` — **should be false**), `PeriodicRefreshReceiver` (request 7702, `setInexactRepeating` 5 min, `RTC`).
- Provider XML: `minWidth 110dp`, `minHeight 40dp`, `maxResize 400×180`, `resizeMode horizontal|vertical`, `updatePeriodMillis 0`, `targetCell 4×1`.

### 8.4 Manifest Surface

**Permissions**: `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM` (co-declared — pick one), `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `INTERNET`, `REQUEST_INSTALL_PACKAGES`.

**Queries** (keep — silent failure otherwise): `com.google.android.apps.bard`, `com.openai.chatgpt`, `com.anthropic.claude`, VIEW https, VIEW `application/vnd.android.package-archive`.

**Components**: `FileProvider` (`${applicationId}.fileprovider`, `grantUriPermissions`), Flutter's `ScheduledNotificationReceiver` + `ScheduledNotificationBootReceiver`, `JadwalWidgetReceiver` (exported), `MidnightReceiver` (exported — should be false), `PeriodicRefreshReceiver`, `MainActivity` (`singleTop`, `adjustResize`, `configChanges` covering rotation/locale/fontScale/uiMode).

**App Links**: `autoVerify="true"` on `dariokisumo.github.io` with `/p` and `/profile`, verified against a single SHA-256 that is the **debug keystore** (release builds are signed with `signingConfigs.debug`). Any new signing key or `applicationId` change breaks the link.

### 8.5 Release / ABI

Two APKs per version, same `versionName`/`versionCode`: `arm64-v8a` (default `abiFilters`) and `armeabi-v7a` (produced by `scripts/build-apk.sh` sed-swapping `build.gradle` in place with a trap to restore). Output `Apk files/jadwal-v<ver>-<build>.apk` and `Apk files/apk32/…`. Default flags `--release --no-shrink --no-pub --no-tree-shake-icons`. The update flow picks an asset via `getDeviceArchitecture()`.

A Compose rewrite must replace the sed-swap with Gradle product flavors or `splits.abi`, keeping one versionCode for both APKs.

---

## 9. Migration Risk Register (Android → Compose)

| # | Behaviour | Required action |
|---|---|---|
| 1 | Exact alarms are user-revocable and app-op based | Keep `canScheduleExactAlarms()` gate + `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` with `package:` URI + app-details fallback; add a `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` receiver |
| 2 | Boot restore is currently provided by the Flutter plugin | Own a `BOOT_COMPLETED` + `MY_PACKAGE_REPLACED` receiver that re-arms widget alarms **and** every period notification from persistent storage |
| 3 | 5-minute `setInexactRepeating` widget tick | Do not port. Compute widget status in Kotlin at render time; use `updatePeriodMillis` (30 min floor) or WorkManager (15 min floor), optionally exact alarms at period boundaries |
| 4 | Widget data is a Dart-written snapshot | Move computation into Kotlin; read Room/DataStore, or dual-write `flutter.widget_data` during a transition window |
| 5 | All data lives in `FlutterSharedPreferences` with a `flutter.` prefix | One-shot migration reader: read the XML, strip `flutter.`, write to the new store, then delete/rename. Also declare `dataExtractionRules` so an old backup cannot resurrect pre-migration keys |
| 6 | Backup is on by default with no rules | Declare `fullBackupContent` + `dataExtractionRules` and test a restore |
| 7 | Battery-optimization exemption | `PowerManager.isIgnoringBatteryOptimizations` + `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with `package:`; keep the OEM rationale |
| 8 | Notification channel identity | Keep id `period_reminders`, name, description, `IMPORTANCE_HIGH`; importance can never be raised after creation |
| 9 | Notification ID scheme | Keep `dayIndex*100 + periodNumber` so existing alarms can be reconciled |
| 10 | FileProvider authority + `external-path "."` | Keep authority or old shares break; narrow `filepaths.xml` to `external-files-path` only |
| 11 | App Links pinned to the debug keystore | Either keep debug signing or add the release SHA-256 to `assetlinks.json`; verify with `pm verify-app-links` |
| 12 | Runtime-registered download-complete receiver + `RECEIVER_EXPORTED` | Use `DownloadManager.getUriForDownloadedFile(id)` on next launch, or a manifest receiver with `RECEIVER_NOT_EXPORTED` |
| 13 | Package visibility `queries` | Port all five entries verbatim |
| 14 | Deep-link intake reads streams on the main thread and re-fires on recreation | Move to `Dispatchers.IO`, deduplicate, keep `singleTop` + `onNewIntent` |
| 15 | Exported midnight receiver | Set `exported="false"` |
| 16 | `Geist` vs `Inter` documentation drift | Bundle Geist + JetBrainsMono in `res/font`; build a Compose `Typography` from §2.2 |
| 17 | Five accents × two modes derived from seeds | Precompute 10 `ColorScheme`s in Kotlin; do not run OKLCH math at startup |
| 18 | R8 keep rules | Drop `-dontoptimize`; keep receiver/widget/Glance classes and `ic_notification` |
| 19 | ABI duality via sed | Replace with product flavors or `splits.abi`; keep one versionCode |
| 20 | Deprecated `androidx.core`/`activity` pins | Drop after Flutter removal; verify Glance resolution |
| 21 | Native layer is completely untested | Add Robolectric tests for both receivers, a unit test for `parseWidgetData` (5 states + malformed), and a golden test for the codec bytes |

---

## 10. Test Suite Map (10 files, 1,126 lines)

| Test | Proves | Portability |
|---|---|---|
| `json_validator_test.dart` (107) | Fence stripping, day auto-heal, 24h→12h and 12h normalization (`14:00→2:00 PM`, `2:00PM→2:00 PM`, `0:00→12:00 AM`), string `period` → int | **JUnit** — this is the trust boundary; port with these cases as the acceptance suite |
| `timing_profile_codec_test.dart` (67) | Compact encode/decode round-trip; all three share wrappers; junk → null | **JUnit, golden bytes** — highest-risk format, already circulating in links |
| `edit_timetable_controller_test.dart` (108) | CRUD, undo/redo, add/remove column, renumbering | **JUnit** — best straight port target (becomes a ViewModel) |
| `notification_service_test.dart` (228) | Weekly-occurrence math across 7 weekdays × hours 7–17; tz aliases; 12-month profile matching; title `"Period N · SUBJECT"`, body `"Starts at 8:00 AM in Room 4"` | **JUnit + java.time** (note: the test re-implements the algorithm rather than calling production code) |
| `saved_timetable_test.dart` (106) | Getters, `totalClasses`, `activeDays`, `timeSpan` en dash, `.jadwal` envelope, library auto-seed | Split: model = JUnit; storage = new persistence test |
| `update_dialog_test.dart` (104) | SemVer numeric comparison, changelog stripping, arch→asset mapping, dialog copy | Split: logic = JUnit; dialog = Compose test |
| `image_alignment_service_test.dart` (69) | Quarter-turn rotation (0/4 identity), original-path reuse | Robolectric/instrumented (Bitmap codecs) |
| `day_chip_test.dart` (136) | 7 chips at 280dp / 2× text scale, Friday disabled, semantics (`today`, `selected`, `rest day`) | Compose test + semantics |
| `setup_screen_test.dart` (185) | Welcome guide + step flow render, **zero overflow at 320×640 @1.4× and 320×800 @1.2×**, exact copy | Compose test; the overflow assertions are the valuable part |
| `photo_alignment_sheet_test.dart` (190) | Rotate cycle, grid toggle, share copies `kTimetablePrompt` and fires `onShared(target)` | Compose test |

**Not covered anywhere**: the widget, both receivers, alarms, FileProvider, and all 19 channel methods. Every failure mode in §9 is currently silent.

---

## 11. Product & Design Intent

**Promise**: turn a photo of a paper timetable into a live, time-aware tracker for fast glances between bells — current period, what's next, what's done, plus a local notification before each period. Fully offline, no account, no server.

**Principles** (PRODUCT.md): *One glance is enough* (current period visible without scrolling) · *Offline-first simplicity* · *Earned trust through reliability* ("a broken schedule tracker is worse than no tracker") · *Minimal cognitive load* · *Respect the school day*.

**Design rules** (DESIGN.md): the "Quiet Companion" north star · **Quiet Accent Rule** — `action` on ≤15% of any screen · **No-Shadow Rule** — depth via tonal surfaces and borders · **Warmth Rule** — every surface carries a saffron undertone, never cold gray · **Token Rule** — widgets consume `context.relColors.*`, never hardcoded ARGB (currently violated by `JadwalGlanceWidget.kt`, which hardcodes 8 colours) · **Glance Rule** — current subject at 20px/w700, no decoration · **Flat-By-Default**.

**Anti-references**: cluttered dashboard UIs, playful edu-tech aesthetics, corporate SaaS dashboards with gradients/glassmorphism/dense tables, anything requiring learning before use. Also: no shadows on cards/buttons, no gradients, no blur, no border-left accent stripes, no corners >14px, no invented accent names.

**Documented contradictions to resolve**: "three seed colors" vs five shipped; "reduced motion: not yet implemented" (PRODUCT) vs mandated (DESIGN) — Compose provides `LocalMotionDurationScale` for free; DESIGN's "Inter" vs the shipped Geist.
