#!/usr/bin/env bash
# Incremental APK build. Clean is opt-in; caches and daemon state are preserved.
# Usage: scripts/build-apk.sh [debug|release] [--module :app] [--abi arm64|arm32|both] [--test] [--clean] [--no-collect]

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib.sh
. "$SCRIPT_DIR/lib.sh"

ROOT="$(project_root)"
VARIANT=debug
MODULE=":app"
ABI=both
RUN_TESTS=0
DO_CLEAN=0
COLLECT=1

usage() {
    cat <<'EOF'
usage: scripts/build-apk.sh [debug|release] [--module :app] [--abi arm64|arm32|both] [--test] [--clean] [--no-collect]

  debug         assembleDebug (default), incremental
  release       assembleRelease (signed by the project's signingConfig)
  --module :app build this Gradle module
  --abi         arm64, arm32 or both (default: both, the project's normal splits)
  --test        run the variant's unit tests first
  --clean       delete build/ outputs first; caches stay intact
  --no-collect  do not copy outputs into APK-Releases/
EOF
}

while [ $# -gt 0 ]; do
    case "$1" in
        debug | release) VARIANT="$1" ;;
        --module)
            [ $# -ge 2 ] || die "--module needs a value"
            MODULE="$2"
            shift
            ;;
        --abi)
            [ $# -ge 2 ] || die "--abi needs a value"
            case "$2" in
                arm64 | arm32 | both) ABI="$2" ;;
                *) die "--abi must be arm64, arm32 or both" ;;
            esac
            shift
            ;;
        --test | --tests) RUN_TESTS=1 ;;
        --clean) DO_CLEAN=1 ;;
        --no-collect) COLLECT=0 ;;
        -h | --help) usage; exit 0 ;;
        *) die "unknown option: $1 (try --help)" ;;
    esac
    shift
done

MODULE="${MODULE#:}"
[ -n "$MODULE" ] || die "empty module name"

[ -x "$ROOT/gradlew" ] || die "missing Gradle wrapper at $ROOT/gradlew"

if [ "$VARIANT" = "release" ] && ! grep -q 'signingConfig' "$ROOT/${MODULE//:/\/}/build.gradle.kts"; then
    printf 'note: release signing is not configured; the APK will be unsigned.\n'
fi

TASKS=()
[ "$DO_CLEAN" -eq 1 ] && TASKS+=(clean)
if [ "$RUN_TESTS" -eq 1 ]; then
    TASKS+=(":$MODULE:testDebugUnitTest")
fi
TASKS+=(":$MODULE:assemble${VARIANT^}")

GRADLE_ARGS=()
COLLECT_ABI=all
case "$ABI" in
    arm64)
        GRADLE_ARGS+=("-Pjadwal.abi=arm64-v8a")
        COLLECT_ABI=arm64
        ;;
    arm32)
        GRADLE_ARGS+=("-Pjadwal.abi=armeabi-v7a")
        COLLECT_ABI=arm32
        ;;
esac

MODE="incremental"
[ "$DO_CLEAN" -eq 1 ] && MODE="clean"

cd "$ROOT"
START="$(date +%s)"
./gradlew "${TASKS[@]}" "${GRADLE_ARGS[@]}" --console=plain
ELAPSED="$(( $(date +%s) - START ))"

echo
echo "APKs ($VARIANT, $ABI, $MODE, ${ELAPSED}s):"
"$SCRIPT_DIR/apk-path.sh" "$VARIANT" "$MODULE"

if [ "$COLLECT" -eq 1 ]; then
    echo
    "$SCRIPT_DIR/collect-apk.sh" "$VARIANT" --module ":$MODULE" --abi "$COLLECT_ABI"
else
    echo
    echo "Collection skipped (--no-collect)."
fi
