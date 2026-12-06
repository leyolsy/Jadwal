# APK Build Guide — Jadwal (Kotlin + Jetpack Compose)

Last verified: **2026-11-24** on this machine.
Everything below was discovered from the project and the environment, then tested with real builds.
Re-check the facts any time with `./scripts/apk-env.sh --verbose`.

Machine-specific absolute paths are observations, not requirements. The scripts discover the
project root, SDK, build-tools, modules and versions at run time.

---

## TL;DR

```bash
./scripts/apk-env.sh                  # verify tools + show cache state (read-only)
./scripts/collect-apk.sh              # copy existing APKs only; never builds
./scripts/collect-apk.sh --abi arm64  # collect only the ARM64 copies
./scripts/build-apk.sh                # incremental debug build (both ABIs) + collect
./scripts/build-apk.sh --abi arm64    # ARM64-only debug build + collect
./scripts/build-apk.sh --abi arm32    # ARM32-only debug build + collect
./scripts/build-apk.sh --test         # unit tests, debug build, collect
./scripts/build-apk.sh release        # signed release build (both ABIs) + collect
./scripts/apk-path.sh release         # list built source APKs
```

* Never `clean` for a normal build. `--clean` is an explicit, occasional operation.
* Incremental debug build (nothing changed): **~1–2 s**, configuration cache reused.
* Debug rebuild after a real source change: **~36 s** on this 4-CPU machine.
* First release build was **3m 18s** (R8 + `lintVitalRelease`); repeat release is **~2–4 s**.
* Source outputs: `app/build/outputs/apk/<variant>/`.
* Collected copies: `APK-Releases/arm64/`, `APK-Releases/arm32/` (or `universal/`) at the project root (gitignored).
* Normal builds never clean, never refresh dependencies, and never change versions.

---

## Environment (verified, machine-specific observations)

| Tool | Path | Version |
|---|---|---|
| `java` / Gradle launcher | `/usr/bin/java` | OpenJDK **21.0.13.1** |
| Build JDK (toolchain) | `~/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2` | **JDK 17** (auto-provisioned) |
| Android SDK | `/usr/lib/android-sdk` | `ANDROID_HOME` and `ANDROID_SDK_ROOT` point here |
| SDK platform | `/usr/lib/android-sdk/platforms/android-36` | API **36** (= `compileSdk`/`targetSdk`) |
| Build tools | `/usr/lib/android-sdk/build-tools/36.0.0` | **36.0.0** |
| `aapt2` | same | 2.20-13193326 |
| `apksigner` | same | 0.9 |
| `zipalign`, `d8` | same | present |
| Platform tools (`adb`) | `/usr/lib/android-sdk/platform-tools/adb` | 1.0.41 / 37.0.0 |
| Gradle wrapper | `./gradlew` | **8.14.2** |
| Gradle distribution | `~/.gradle/wrapper/dists/gradle-8.14.2-all/…` | reused from cache (no download) |
| Gradle user home | `~/.gradle` | `GRADLE_USER_HOME` unset |
| NDK | `/usr/lib/android-sdk/ndk/{26.1.10909125,26.3.11579264,27.1.12297006,28.2.13676358}` | **not used** — pure Kotlin, no `ndkVersion`/`externalNativeBuild` |
| CMake / Ninja | `/usr/bin/cmake`, `/usr/bin/ninja` | present, **not used** |
| Python (collector) | `/usr/bin/python3` | 3.12.3 |
| `local.properties` | `sdk.dir=/usr/lib/android-sdk` | gitignored, machine-specific |

Relevant env vars: `ANDROID_HOME=/usr/lib/android-sdk`,
`ANDROID_SDK_ROOT=/usr/lib/android-sdk`, `JAVA_HOME` unset (Gradle launches with `java` from
`PATH`; the app compiles with the JDK 17 toolchain).

The scripts resolve the SDK in this order: `local.properties` → `ANDROID_HOME` →
`ANDROID_SDK_ROOT`. A fresh clone without `local.properties` still works when `ANDROID_HOME` is
set.

---

## Build architecture

* Single Gradle module `:app`, Kotlin DSL, dependencies in `gradle/libs.versions.toml`.
* `namespace`: `com.example.jadwal` (Kotlin package, unchanged). `applicationId`:
  **`com.jadwal.kotlin`** (changed 2026-11-24 on request). Because the id changed, existing
  installs cannot update in place and the published `assetlinks.json` (old id + debug SHA-256)
  no longer verifies `/p` and `/profile` App Links until it is republished for the new id.
* Versions: `versionCode 67`, `versionName "2.10.8"` in `app/build.gradle.kts`.
* SDK: `minSdk 24`, `compileSdk 36`, `targetSdk 36`.
* Variants: `debug` and `release`; no flavors.
* ABIs: `splits.abi` for `arm64-v8a` and `armeabi-v7a`, **one shared versionCode**, no universal
  APK. Every split is a separate APK and must be collected.
* One-off ABI narrowing: `-Pjadwal.abi=arm64-v8a` or `-Pjadwal.abi=armeabi-v7a` makes the splits
  block include only that ABI for that invocation. Unset keeps both shipping ABIs; the project
  default is never changed. `scripts/build-apk.sh --abi arm64|arm32` wraps this.

### Architecture modes

| Request | Command | Result |
|---|---|---|
| ARM64 only | `./scripts/build-apk.sh debug --abi arm64` | only `app-arm64-v8a-debug.apk`; copied to `APK-Releases/arm64/` |
| ARM32 only | `./scripts/build-apk.sh debug --abi arm32` | only `app-armeabi-v7a-debug.apk`; copied to `APK-Releases/arm32/` |
| Both | `./scripts/build-apk.sh debug` | both splits; each copied to its own folder |
| Collect only | `./scripts/collect-apk.sh --abi arm64` | no build; copies verified existing ARM64 APKs |
| Release | `./scripts/build-apk.sh release [--abi …]` | same modes for the signed release variant |

There is **no universal APK** in this project (`isUniversalApk = false`). If one is ever added,
collection puts it in `APK-Releases/universal/`; it is never reported as an ABI-specific build.
* Toolchain: Kotlin **2.3.21**, AGP **8.13.2**, Compose BOM **2026.06.01** (Compose UI 1.11.4,
  Material3 1.4.0), core-library desugaring on.

### Signing

* **Debug**: auto-signed with `~/.android/debug.keystore`.
* **Release**: deliberately uses the same debug `signingConfig` this cycle (plan D2), so the
  signing certificate stays pinned. Release APKs are **not Play Store ready**, but they are
  signed and installable.
* `assembleRelease` depends on `:app:verifyReleaseSigning`, which fails unless the release
  certificate SHA-256 matches the pinned value:
  `028c293e945e861c0425c07febb95c1defb09428661a15acb642a0ecf371f923`.
* The certificate pin still passes. Note that `assetlinks.json` is keyed by the **old**
  `com.example.jadwal` application id; with `applicationId = com.jadwal.kotlin` it must be
  republished before App Links verify again.
* No keystore, password or key material is stored in this repo or in the scripts.

### Dependency pins (important)

The newest AndroidX lines require **AGP 9.1 + compileSdk 37**, which this SDK does not have. These
are the newest lines that work with AGP 8.13 / compileSdk 36:

| Artifact | Pin | Why |
|---|---|---|
| Compose BOM | `2026.06.01` | BOM 2026.08+ maps Compose UI 1.12, which requires compileSdk 37 |
| `core-ktx` | `1.18.0` | 1.19.1 requires compileSdk 37 |
| `activity-compose` | `1.13.0` | minCompileSdk 36 |
| `lifecycle-*-compose` | `2.10.0` | 2.11.0 requires AGP 9.1 |
| `navigation-compose` | `2.9.5` | 2.10.2 requires compileSdk 37 |
| `glance-appwidget` | `1.2.0` | stable, minCompileSdk 35 |
| `datastore-preferences` | `1.3.0` | minCompileSdk 34 |
| `core-splashscreen` | `1.2.0` | minCompileSdk 35 |

Check any new AAR before bumping:

```bash
unzip -p /path/to/library.aar META-INF/com/android/build/gradle/aar-metadata.properties
```

Both `minCompileSdk` and `minAndroidGradlePluginVersion` must be ≤ 36 and ≤ 8.13.2.

### Outputs

Source (Gradle) outputs:

```
app/build/outputs/apk/debug/app-arm64-v8a-debug.apk               (~23 MB)
app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk             (~23 MB)
app/build/outputs/apk/release/app-arm64-v8a-release.apk           (~3.2 MB)
app/build/outputs/apk/release/app-armeabi-v7a-release.apk         (~3.2 MB)
```

Collected layout:

```text
APK-Releases/
├── arm64/
│   ├── app-arm64-v8a-debug.apk
│   └── app-arm64-v8a-release.apk
└── arm32/
    ├── app-armeabi-v7a-debug.apk
    └── app-armeabi-v7a-release.apk
```

The per-variant `output-metadata.json` is the authoritative list of APKs, ABI filters,
`versionCode`, `versionName` and `applicationId`. The collection script reads it instead of
guessing filenames. Flat files collected before the architecture split were removed on 2026-11-24
on request; only the `arm64/` and `arm32/` copies remain.

Debug APKs are large because they include `material-icons-extended` and no shrinking. Release
size reflects R8 + resource shrinking.

---

## APK collection (`APK-Releases/`)

`scripts/collect-apk.sh` is a **collect-only** operation. It never runs Gradle, never cleans,
never signs, never installs and never deletes source APKs.

```bash
./scripts/collect-apk.sh                  # all modules, debug + release, all ABIs
./scripts/collect-apk.sh debug            # one variant
./scripts/collect-apk.sh release --module :app
./scripts/collect-apk.sh --abi arm64      # ARM64-specific APKs only
./scripts/collect-apk.sh --abi arm32      # ARM32-specific APKs only
./scripts/collect-apk.sh --dry-run        # show the plan, change nothing
```

Source discovery:

* Reads `build/outputs/apk/**/output-metadata.json` in modules declared by the Gradle settings, including flavored variants.
* Includes every APK element listed there, so split APKs are all collected.
* Uses each element’s `ABI` filter to choose `APK-Releases/arm64/` (`arm64-v8a`),
  `APK-Releases/arm32/` (`armeabi-v7a`) or `APK-Releases/universal/` (no ABI filter). `--abi`
  filters before copying; it never relies on filenames.
* Excludes test variant outputs, intermediates, external dependency trees, and missing files from stale metadata. An application filename may contain `test`.
* The folder itself is never treated as a source, so collected copies are not re-collected.

Copy rules:

* Keep the original filename when the name is free.
* If an identical file is already in the destination folder, it is reused; nothing is copied.
* If the name exists with different bytes, the new copy is written as
  `<stem>-<module>-<variant>-v<versionName>-<versionCode>.apk`.
* If even that name exists with different bytes, a short content hash is appended:
  `<stem>-<module>-<variant>-v<versionName>-<versionCode>-<sha256:8>.apk`.
* Existing differing files are never overwritten or deleted.
* Copies are written to a temporary file, compared byte for byte with the source, then atomically
  renamed. The final copy is verified again.
* `APK-Releases/` and its architecture folders are created only when an eligible APK actually
  needs copying. If no eligible APK exists, the script reports that and changes nothing.
* Debug APK bytes can differ between rebuilds because of zip timestamps/signing, so two builds of
  the same version can legitimately produce a bare-name copy and a version-qualified copy.
* Older copies are never pruned. Use mtime (`ls -lt APK-Releases/arm64`) or
  `aapt dump badging <apk>` when you need to identify the newest build.

Build and collect in one step:

```bash
./scripts/build-apk.sh debug                 # both ABIs, then collect debug only
./scripts/build-apk.sh release --module :app
./scripts/build-apk.sh debug --abi arm64     # ARM64-only build + ARM64 collection
./scripts/build-apk.sh debug --abi arm32     # ARM32-only build + ARM32 collection
./scripts/build-apk.sh debug --no-collect    # build only
```

The build script collects only the module, variant and ABI it just built. Up-to-date and
build-cache-restored outputs are still valid APKs and are collected. A single-ABI build rewrites
the variant’s `output-metadata.json` to that one split, so the other ABI’s source APK disappears
from the source folder until the next dual-ABI build; its collected copy in `APK-Releases/` is
untouched.

---

## Cache strategy

| Cache / state | Location | Keep? |
|---|---|---|
| Gradle dependency cache | `~/.gradle/caches/modules-2` | **Always** — deleting re-downloads everything |
| Gradle build cache | `~/.gradle/caches/build-cache-1` | **Yes** — reusable across clean builds |
| Gradle wrapper dists | `~/.gradle/wrapper/dists` | **Yes** — avoids re-downloading Gradle |
| JDK toolchains | `~/.gradle/jdks` | **Yes** |
| Daemon registry | `~/.gradle/daemon` | Yes |
| Kotlin incremental state | `app/build/kotlin` | Yes |
| Project configuration cache | `.gradle/configuration-cache` | Yes |
| APK intermediates | `app/build` | Yes, except when diagnosing |

Observed sizes on 2026-11-23: Gradle caches 5.3 GB, build cache 280 MB, wrapper dists 1.6 GB,
toolchains 503 MB, project `.gradle` 26 MB, `app/build` 330 MB.

* `./gradlew clean` deletes only `app/build` and project caches — **never** `~/.gradle`.
* `--rerun-tasks`, `--refresh-dependencies`, AGP/Kotlin upgrades, `gradle.properties` edits,
  dependency changes and version bumps invalidate parts of the cache. That is normal and cheap.
* The shared Gradle cache is large and reused by other projects. Do not clear it to “fix” a build
  without a specific reason.

---

## Optimizations actually applied

1. **Reused the preinstalled SDK/JDK.** No downloads of SDK platforms or build-tools.
2. **Wrapper points at the already-cached `gradle-8.14.2-all` distribution**, so `./gradlew` starts
   immediately instead of downloading a distribution.
3. **Configuration cache** (`org.gradle.configuration-cache=true`). Repeat builds report
   `Configuration cache entry reused`.
4. **Build cache** (`org.gradle.caching=true`) and **parallel execution**.
5. **Daemon kept alive**; project uses a 4 GB heap and 4 workers (4 CPUs).
6. **Kotlin incremental compilation** (default).
7. **No clean by default.** `scripts/build-apk.sh` never cleans unless `--clean` is passed.
8. **No NDK, no native builds, no extra ABIs** beyond the two shipping targets.
9. **Pinned dependencies** so Gradle does not resolve APIs that require AGP 9.1 / compileSdk 37.
10. **Collection reads output metadata**, not the whole disk, and skips unchanged copies.

Not applied on purpose: configuration-cache parallelism (single module), KSP/Room (plan D1),
universal APK, product flavors, emulator images.

Compatibility notes:

* Gradle 8.14.2 is required by AGP 8.13.2. The build prints a “incompatible with Gradle 9.0”
  deprecation warning; do not move to Gradle 9 until AGP 9.1 + platform 37 are adopted.
* If configuration cache ever fails, run once with `--no-configuration-cache`, inspect
  `build/reports/problems/problems-report.html`, then fix the build logic.

---

## Scripts

All scripts are idempotent and safe to re-run. They discover paths from the repo.

| Script | Purpose | Mutates | Cleans |
|---|---|---|---|
| `scripts/apk-env.sh [--verbose]` | Verify JDK/SDK/build-tools/Gradle, print cache sizes and diagnostics | No | No |
| `scripts/build-apk.sh [debug\|release] [--module :app] [--abi arm64\|arm32\|both] [--test] [--clean] [--no-collect]` | Build one module/variant/ABI set incrementally, then collect it | `app/build`, `.gradle`, `APK-Releases` | Only with `--clean` |
| `scripts/collect-apk.sh [debug\|release\|all] [--module :app] [--abi arm64\|arm32\|all] [--dry-run]` | Copy finished APKs into `APK-Releases/<arch>/`; **never builds** | `APK-Releases` only | No |
| `scripts/bump-version.sh <patch\|minor\|major\|X.Y.Z> [--code N] [--dry-run]` | Update `versionName`, increment/set `versionCode` | `app/build.gradle.kts` (unless `--dry-run`) | No |
| `scripts/apk-path.sh [debug\|release] [:module]` | List built APKs, newest first, with sizes | No | No |
| `scripts/lib.sh` | Shared SDK/wrapper discovery (sourced, not run directly) | No | No |

Examples:

```bash
./scripts/build-apk.sh                       # fastest loop, both ABIs, debug + collect
./scripts/build-apk.sh --test                # before ticking a phase task
./scripts/build-apk.sh --abi arm64           # ARM64-only debug + collect
./scripts/build-apk.sh --abi arm32           # ARM32-only debug + collect
./scripts/build-apk.sh release               # signed release + collect
./scripts/build-apk.sh release --no-collect  # build only
./scripts/collect-apk.sh                     # collect whatever is already built
./scripts/collect-apk.sh --abi arm64         # only ARM64 copies
./scripts/collect-apk.sh debug --dry-run     # inspect the copy plan
./scripts/bump-version.sh patch --dry-run    # 2.10.8+67 -> 2.10.9+68, no write
./scripts/bump-version.sh 2.10.9 --code 70
```

A version bump or a change of `--abi` changes the configuration-cache key; the next build
reconfigures once, then is fast again.

---

## Versioning

Versioning lives in **`app/build.gradle.kts` only**:

```kotlin
versionCode = 67
versionName = "2.10.8"
```

`scripts/bump-version.sh` edits exactly those two lines, validates the semver shape, and writes
atomically. It refuses non-`X.Y.Z` current values rather than guessing. `versionCode` always
increases by 1 unless `--code` is given. `--dry-run` prints the proposed values and makes **no**
file change.

The source Flutter app used `version: 2.10.8+67`; the target is in sync. After shipping, this file
is the source of truth.

There is no CI, tag-driven or external versioning workflow in this repository. If one is added,
document it here and make it the authority so local bumps cannot race it.

---

## Standard workflows

**Iterate on code**
```bash
./scripts/build-apk.sh
```

**Verify a phase**
```bash
./scripts/build-apk.sh --test
```

**Build one architecture only**
```bash
./scripts/build-apk.sh debug --abi arm64   # -> APK-Releases/arm64/
./scripts/build-apk.sh debug --abi arm32   # -> APK-Releases/arm32/
./scripts/build-apk.sh debug               # both, the project default
```

**Cut a version**
```bash
./scripts/bump-version.sh patch --dry-run
./scripts/bump-version.sh patch
./scripts/build-apk.sh release
./scripts/apk-path.sh release
```

**Collect finished APKs without building**
```bash
./scripts/collect-apk.sh
find APK-Releases -name '*.apk' | sort
```

**Diagnose the environment**
```bash
./scripts/apk-env.sh --verbose
```

**Clean rebuild (only when justified)**
```bash
./scripts/build-apk.sh --clean
```

---

## Diagnostics & recovery

| Symptom | Likely cause | Fix |
|---|---|---|
| `SDK location not found` | no `local.properties`, no `ANDROID_HOME` | create `sdk.dir=…` or export `ANDROID_HOME` |
| `compileSdk 36 not installed` | SDK missing platform | install platform 36 or align `compileSdk` |
| `Dependency … requires compileSdk 37 / AGP 9.1` | a dependency was bumped too far | pin back per the table above |
| Wrapper download hangs | network / distribution URL | reuse the cached `-all` dist or set `distributionUrl` to an available version |
| Configuration-cache failure | incompatible build logic | `./gradlew --no-configuration-cache <tasks>`, inspect problems report |
| Out of memory / slow builds | daemon heap, too many workers | tune `org.gradle.jvmargs` / `org.gradle.workers.max` |
| `verifyReleaseSigning` fails | keystore/cert changed | restore the D2 key; do not bypass the pin |
| `No eligible application APKs found` | variant not built, or only test APKs exist | build the variant first, then collect |
| `No eligible ... abi=arm64` after an arm32 build | single-ABI build rewrote output metadata | rebuild that ABI, or use the existing copy in `APK-Releases/arm64/` |
| APK collected under a qualified name | filename collision with different bytes | expected; older copies are preserved on purpose |
| APK missing from source outputs | build did not run or output dir wrong | `./scripts/apk-path.sh <variant> :<module>` |
| Collection copied nothing | byte-identical copies already present | no action needed; repeat collection is idempotent |
| App Links open the old app / fail to verify | `assetlinks.json` still targets `com.example.jadwal` | republish `assetlinks.json` for `com.jadwal.kotlin` + the pinned SHA-256 |

**When a clean is actually appropriate:** after AGP/Kotlin/SDK upgrades, after changing manifest
merge inputs, when R8/resource outputs are demonstrably stale, or when a corrupt cache is proven.
Not for ordinary code changes, not for repeat collection, and not for a version bump.

**Stop the daemon** (rarely needed): `./gradlew --stop`.

---

## Verified results (2026-11-24)

* `./scripts/apk-env.sh --verbose` → **Environment OK**; SDK 36, build-tools 36.0.0, Gradle
  8.14.2, AGP 8.13.2, Kotlin 2.3.21, JDK 21 launcher / JDK 17 toolchain, no NDK required.
  NDK 26–28, CMake and Ninja exist but are unused.
* Debug build after the `applicationId` change (`./scripts/build-apk.sh debug`) → 1m 52s
  (21 executed, 19 up-to-date); both split APKs collected to `APK-Releases/arm64/` and
  `APK-Releases/arm32/`, each `cmp`-identical to its source.
* Repeat debug build → **1 s**, 40 tasks up-to-date, configuration cache reused; collection
  reused both copies (0 new files).
* `./scripts/build-apk.sh debug --abi arm64` → 4 s (6 executed, 34 up-to-date), only
  `app-arm64-v8a-debug.apk` built and collected; arm32 copy untouched.
* `./scripts/build-apk.sh debug --abi arm32` → 3 s, only `app-armeabi-v7a-debug.apk` built and
  collected; arm64 copy untouched. Restoring the dual-ABI default took 5 s.
* `./scripts/build-apk.sh release` → 3m 35s (29 executed, 4 from cache, 24 up-to-date);
  `:app:verifyReleaseSigning` passed (SHA-256 matches the pin); both signed release APKs
  collected. Repeat release → **2 s**, 3 executed / 54 up-to-date, copies reused.
* `aapt dump badging` on all four APKs → `package: name='com.jadwal.kotlin'`,
  versionCode 67, versionName 2.10.8, minSdk 24, targetSdk 36; `native-code` is `arm64-v8a`
  for the arm64 splits and `armeabi-v7a` for the arm32 splits. Debug SHA-256:
  arm64 `23bb217f55f8ee20db5bf6cc4e4e7eca24e143d5e0c1fcbea153bee6654b76e0`,
  arm32 `90ee713a398cf337e69e1804035786923f9999fe8f909caf01eb81d8f91e6800`.
* Two consecutive `./scripts/collect-apk.sh` runs → 0 copied, 4 reused each time; no files
  under `app/build` were modified (marker check), proving collect-only does not build.
  `--abi arm64` and `--abi arm32` each listed only their own two copies.
* Isolated collision test in `/tmp/opencode/jadwal-collision`: modules with the same
  `app-arm64-v8a-debug.apk` name produced a bare copy plus module/variant/version-qualified
  copies in `arm64/`; a no-filter APK went to `universal/`; arm32 stayed in `arm32/`; repeat
  runs reused every file with no duplicates. The test root had no `gradlew`.
* `./scripts/bump-version.sh patch --dry-run` → `2.10.8+67 → 2.10.9+68`; `app/build.gradle.kts`
  hash unchanged.
* Legacy flat copies from 2026-11-23 were removed on request; the four architecture-folder
  APKs listed above are the only files left in `APK-Releases/`.

Known gaps: no emulator/device install was performed; `assetlinks.json` still targets the old
`com.example.jadwal` id, so `/p` and `/profile` App Links need republishing before they verify;
release APKs are intentionally debug-signed for the D2 cycle, not for Play Store distribution.
