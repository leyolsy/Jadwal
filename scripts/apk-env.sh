#!/usr/bin/env bash
# Verify every tool the APK build needs, then print cache state.
# Usage: scripts/apk-env.sh [--verbose]

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib.sh
. "$SCRIPT_DIR/lib.sh"

ROOT="$(project_root)"
VERBOSE=0
[ "${1:-}" = "--verbose" ] && VERBOSE=1

row() { printf '  %-26s %s\n' "$1" "$2"; }
required() { [ -n "$2" ] || die "missing: $1"; }

echo "Jadwal APK environment"

JAVA_BIN=""
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA_BIN="$JAVA_HOME/bin/java"
else
    JAVA_BIN="$(command -v java || true)"
fi
required "java" "$JAVA_BIN"
JAVA_VERSION="$("$JAVA_BIN" -version 2>&1 | head -n 1 | sed 's/.*version "\([^"]*\)".*/\1/')"
row "java" "$JAVA_BIN ($JAVA_VERSION)"
row "JAVA_HOME" "${JAVA_HOME:-(unset; using PATH)}"

SDK="$(find_sdk "$ROOT")" || die "Android SDK not found (local.properties sdk.dir, ANDROID_HOME or ANDROID_SDK_ROOT)"
row "Android SDK" "$SDK"

BUILD_TOOLS="$(latest_build_tools "$SDK")"
required "Android build-tools" "$BUILD_TOOLS"
for tool in aapt2 zipalign apksigner d8; do
    required "$tool" "$(command -v "$BUILD_TOOLS/$tool" || true)"
done
row "build-tools" "$BUILD_TOOLS"
row "aapt2" "$("$BUILD_TOOLS/aapt2" version 2>&1 | head -n 1)"
row "apksigner" "$("$BUILD_TOOLS/apksigner" --version 2>&1 | head -n 1)"
row "zipalign" "present"
row "d8" "present"

ADB="$SDK/platform-tools/adb"
row "adb" "$([ -x "$ADB" ] && "$ADB" version 2>&1 | head -n 1 || echo 'absent (not needed for APK builds)')"

COMPILE_SDK="$(sed -nE 's/^[[:space:]]*compileSdk[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' "$ROOT/app/build.gradle.kts" | head -n 1)"
PLATFORM="$SDK/platforms/android-$COMPILE_SDK"
[ -n "$COMPILE_SDK" ] && [ -d "$PLATFORM" ] || die "compileSdk $COMPILE_SDK not installed at $PLATFORM"
row "compile platform" "$PLATFORM"

GRADLE_VERSION="$(sed -nE 's/.*gradle-([0-9.]+)-(bin|all)\.zip/\1/p' "$ROOT/gradle/wrapper/gradle-wrapper.properties")"
required "Gradle wrapper" "$( [ -x "$ROOT/gradlew" ] && printf '%s\n' "$ROOT/gradlew" )"
row "Gradle wrapper" "$GRADLE_VERSION ($ROOT/gradlew)"
row "AGP" "$(catalog_value "$ROOT/gradle/libs.versions.toml" agp)"
row "Kotlin" "$(catalog_value "$ROOT/gradle/libs.versions.toml" kotlin)"
row "GRADLE_USER_HOME" "${GRADLE_USER_HOME:-$HOME/.gradle}"

NDK_DIR="$SDK/ndk"
if grep -qE 'ndkVersion|externalNativeBuild' "$ROOT/app/build.gradle.kts"; then
    row "NDK" "$( [ -d "$NDK_DIR" ] && ls "$NDK_DIR" | sort -V | tail -n 1 || echo 'REQUIRED BUT MISSING' )"
else
    row "NDK" "not used (pure Kotlin)"
fi

echo
echo "Caches"
row "Gradle caches" "$(format_size "${GRADLE_USER_HOME:-$HOME/.gradle}/caches")"
row "Build cache" "$(format_size "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/build-cache-1")"
row "Wrapper dists" "$(format_size "${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists")"
row "Toolchains" "$(format_size "${GRADLE_USER_HOME:-$HOME/.gradle}/jdks")"
row "Project .gradle" "$(format_size "$ROOT/.gradle")"
row "APK build dir" "$(format_size "$ROOT/app/build")"

if [ "$VERBOSE" -eq 1 ]; then
    echo
    echo "Diagnostics"
    row "ANDROID_HOME" "${ANDROID_HOME:-(unset)}"
    row "ANDROID_SDK_ROOT" "${ANDROID_SDK_ROOT:-(unset)}"
    row "local.properties" "$(read_property "$ROOT/local.properties" 'sdk\.dir')"
    row "CPUs" "$(nproc 2>/dev/null || echo '?')"
    row "Free disk" "$(df -h "$ROOT" | awk 'NR==2 {print $4 " of " $2}')"
    row "Daemon" "$("$ROOT/gradlew" --status 2>/dev/null | grep -c 'IDLE\|BUSY' || true) process(es)"
fi

echo
echo "Environment OK."
