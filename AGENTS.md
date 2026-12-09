# Jadwal (Kotlin + Jetpack Compose) — AGENTS.md

## Environment & Tooling

- **Language / UI:** Kotlin 2.3.21, Jetpack Compose (BOM `2026.06.01`, Material 3), Jetpack Glance (`1.2.0`), Preferences DataStore (`1.3.0`)
- **Application ID / Namespace:** `com.example.jadwal`
- **Build Guide:** Always consult [apk.md](apk.md) for SDK paths, ABI splits, dependency pins, signing, and caching rules.
- **Preinstalled Paths:**
  - **Build JDK:** `~/.gradle/jdks/eclipse_adoptium-17-amd64-linux.2` (JDK 17 toolchain)
  - **Android SDK:** `/usr/lib/android-sdk` (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)
  - **Build Tools:** `/usr/lib/android-sdk/build-tools/36.0.0`
  - **Gradle Cache:** `~/.gradle` (do **not** wipe)
  - **`local.properties`:** Points to `sdk.dir=/usr/lib/android-sdk` (gitignored)

## Commands

```bash
./gradlew testDebugUnitTest          # run unit & Compose tests
./scripts/apk-env.sh                 # verify tools & cache state
./scripts/build-apk.sh --test        # run unit tests + build debug APKs (both ABIs)
./scripts/build-apk.sh release       # build signed release APKs (both ABIs) + collect
./scripts/bump-version.sh patch      # bump versionName & versionCode in app/build.gradle.kts
```

## Build Policy (On-Demand Only)

- **Build APKs only when explicitly instructed** (e.g. "build apk"). Do not trigger APK builds automatically after code edits.
- **Check `apk.md` first** before running builds or bumping dependencies.
- **Never `clean` for normal builds** unless explicitly justified (`--clean`).
- **Always build both ABIs (`arm64-v8a` and `armeabi-v7a`)** unless a single ABI is explicitly requested.

## GitHub & Releases Policy ("Git it")

**CRITICAL RULE:** Do NOT commit, push to GitHub, or create/update GitHub releases automatically after code edits.
Only update GitHub and its releases section when the user explicitly gives the command: **"Git it"**.

When the user says **"Git it"**:
1. **Bump version** if cutting a new release (`./scripts/bump-version.sh <patch|minor|major|X.Y.Z>`). `AppContainer` reads `BuildConfig.VERSION_NAME` automatically for `UpdateChecker`.
2. **Verify & build release APKs** (always **release**, never debug APKs):
   ```bash
   ./scripts/build-apk.sh release --test
   ```
3. **Stage and commit** the changed code with a clear, descriptive commit message on `main`.
4. **Push commits and tags** to `origin` (`https://github.com/leyolsy/Jadwal.git`).
5. **Publish the GitHub Release** using `./scripts/publish-release.py`, attaching **both signed release APKs**:
   - `jadwal-v<versionName>-<versionCode>-arm64-release.apk` (`app-arm64-v8a-release.apk`)
   - `jadwal-v<versionName>-<versionCode>-arm32-release.apk` (`app-armeabi-v7a-release.apk`)
   *(Naming must keep `arm32` in the 32-bit filename and `arm64`—without `arm32`—in the 64-bit filename so both legacy Flutter updaters, Kotlin `ReleaseParser`, and the landing page detect both architectures cleanly.)*
6. **Sync & deploy the landing page** if release links or web files changed:
   - Keep `/home/node/Documents/Lark/dariokisumo.github.io/` (`index.html`, `200.html`, `404.html`, `p/index.html`) in sync.
   - Deploy Surge: `npx surge /home/node/Documents/Lark/dariokisumo.github.io getjadwal.surge.sh`.

## Website & Landing Page

- **Live URLs:** `https://leyolsy.github.io/` (GitHub Pages) and `https://getjadwal.surge.sh/` (Surge.sh)
- **GitHub Repository:** `leyolsy/leyolsy.github.io` (the old `Dariokisumo/dariokisumo.github.io` repo is pending deletion)
- **Local Clone Path:** `/home/node/Documents/Lark/dariokisumo.github.io/` (kept for history; remote is now `leyolsy/leyolsy.github.io`)
