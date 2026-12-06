#!/usr/bin/env bash
# Print built APKs, newest first.
# Usage: scripts/apk-path.sh [debug|release] [:module]

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib.sh
. "$SCRIPT_DIR/lib.sh"

ROOT="$(project_root)"
VARIANT="${1:-debug}"
MODULE="${2:-:app}"
MODULE_DIR="$(printf '%s' "${MODULE#:}" | tr ':' '/')"
DIR="$ROOT/$MODULE_DIR/build/outputs/apk/$VARIANT"

[ -d "$DIR" ] || die "no $VARIANT APKs for :$MODULE_DIR yet; run scripts/build-apk.sh $VARIANT --module :$MODULE_DIR"

FOUND=0
while IFS=$'\t' read -r _ apk; do
    FOUND=1
    printf '  %s (%s)\n' "$apk" "$(du -h "$apk" | cut -f 1)"
done < <(
    for apk in "$DIR"/*.apk; do
        [ -e "$apk" ] || continue
        mtime="$(stat -c %Y "$apk" 2>/dev/null || stat -f %m "$apk")"
        printf '%s\t%s\n' "$mtime" "$apk"
    done | sort -rn
)

[ "$FOUND" -eq 1 ] || die "no $VARIANT APK files in $DIR"
