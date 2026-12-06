<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset=".github/assets/banner-light.svg">
  <img alt="Jadwal — The Quiet Companion" src=".github/assets/banner-dark.svg" width="100%">
</picture>

**An offline, glanceable timetable companion for teachers.**

[![Latest Release](https://img.shields.io/github/v/release/leyolsy/Jadwal?style=flat-square&color=D4930D&labelColor=1A1612&label=release)](https://github.com/leyolsy/Jadwal/releases/latest)
[![Live Web App](https://img.shields.io/badge/web_companion-getjadwal.surge.sh-D4930D?style=flat-square&labelColor=1A1612)](https://getjadwal.surge.sh)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-D4930D?style=flat-square&labelColor=1A1612)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/platform-Android_7.0+-D4930D?style=flat-square&labelColor=1A1612)](https://github.com/leyolsy/Jadwal/releases)
[![Tech: Kotlin + Compose](https://img.shields.io/badge/stack-Kotlin_%2B_Jetpack_Compose-D4930D?style=flat-square&labelColor=1A1612)](https://developer.android.com/compose)

[Live Web Companion](https://getjadwal.surge.sh) &ensp;·&ensp; [Download APK](#download--installation) &ensp;·&ensp; [The Quiet Companion](#the-quiet-companion) &ensp;·&ensp; [Architecture](#architecture--design-system) &ensp;·&ensp; [Development](#development)

</div>

---

## Download & Installation

Pre-compiled, signed release APK binaries are published on the [Releases page](https://github.com/leyolsy/Jadwal/releases/latest) for both `arm64-v8a` (64-bit, recommended for modern Android devices) and `armeabi-v7a` (32-bit, legacy devices).

> [!TIP]
> Installing a newer release over an existing `com.example.jadwal` Flutter installation automatically migrates your timetable, saved library, timing profiles, theme, and overrides via `LegacyMigration`.
>
> Want to preview or share timing profiles directly in a browser? Open [**getjadwal.surge.sh**](https://getjadwal.surge.sh).

---

## The Quiet Companion

Teachers should not have to decode a dense paper timetable between bells. Jadwal sits in a teacher's pocket and answers three questions at a glance: **what is happening now, what comes next, and when it is time to move.**

### Core Capabilities

1. **One Glance Is Enough**: Active class card with live wavy progress indicator, remaining time, classroom badge, and next-period countdown.
2. **Offline-First & Private**: Timetable data, profiles, and saved schedules live locally in Preferences DataStore on the device (the only outbound network call is the optional GitHub Releases update check).
3. **Exact Bell Reminders & Glance Widget**: Exact-alarm period notifications, duty/day-off overrides, and a native Jetpack Glance home-screen widget.
4. **Two-Step AI Extraction Setup**: Copy the built-in prompt, send a photo of your paper timetable to Gemini, ChatGPT, or Claude, and import the JSON or `.jadwal` file.
5. **Shareable Timing Profiles & Schedules**: Deep links (`jadwal://profile?...`, `/p#...`), `.jadwal` exports, and clipboard detection.

---

## Architecture & Design System

```text
app/src/main/java/com/example/jadwal/
├── boot/            # Application container, boot snapshot & splash orchestration
├── data/            # DataStore stores, repositories, FileIntake, ShareService & LegacyMigration
├── deeplink/        # Inbound URL, file & text parsing + DeeplinkBus
├── domain/          # Timetable, Period, TimingProfile, DutySchedule, validators & codecs
├── notifications/   # Exact alarm scheduler, channels, boot & time-change receivers
├── ui/
│   ├── home/        # WeekStrip, DayChip, PeriodCard, WavyProgressBar & BreakIndicator
│   ├── edit/        # Weekly grid timetable editor & reorder sheets
│   ├── library/     # Saved timetables switcher
│   ├── setup/       # AI-assisted timetable onboarding & photo alignment
│   ├── timings/     # Bell-schedule profiles & link sharing
│   ├── misc/        # Settings, theme sheet & preferences
│   ├── theme/       # Two-tier token system (Primitives, ColorSchemes, JadwalColors, Type, Dimens)
│   └── update/      # In-app GitHub release checker & APK installer
├── update/          # ReleaseParser, SemVer, ApkDownloader & ApkInstaller
└── widget/          # Jetpack Glance home-screen widget & midnight refresh
```

- **Five Curated Accents (Light & Dark)**: Gold (default), Navy, Copper, Sage, and Slate across 10 precomputed Material 3 `ColorScheme`s.
- **Typography**: `Alata` for numerals and course headlines, `Instrument Sans` for schedule metadata and UI chrome, and `Source Code Pro` for tabular countdowns.

---

## Development

### Prerequisites

- JDK 17
- Android SDK Platform 36 & Build Tools 36.0.0 (`minSdk 24`, `targetSdk 36`)

### Quickstart

```bash
# Verify SDK, JDK & cache state
./scripts/apk-env.sh

# Run unit & Compose tests
./gradlew testDebugUnitTest

# Build signed release APKs (arm64-v8a + armeabi-v7a) and collect to APK-Releases/
./scripts/build-apk.sh release
```

See [apk.md](apk.md) for the complete build, caching, signing, and collection guide.

---

## License

Jadwal is free and open-source software licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE).
