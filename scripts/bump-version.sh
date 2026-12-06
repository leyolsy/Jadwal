#!/usr/bin/env bash
# Bump versionName in app/build.gradle.kts and increment versionCode.
# Usage: scripts/bump-version.sh <patch|minor|major|X.Y.Z> [--code N] [--dry-run]

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib.sh
. "$SCRIPT_DIR/lib.sh"

ROOT="$(project_root)"
FILE="$ROOT/app/build.gradle.kts"
SPEC="${1:-}"
CODE=""
DRY_RUN=0

usage() {
    cat <<'EOF'
usage: scripts/bump-version.sh <patch|minor|major|X.Y.Z> [--code N] [--dry-run]

  patch   2.10.8 -> 2.10.9
  minor   2.10.8 -> 2.11.0
  major   2.10.8 -> 3.0.0
  X.Y.Z   set an explicit version
  --code  set versionCode explicitly (default: current + 1)
  --dry-run  print the change without editing any file
EOF
}

case "$SPEC" in
    "") usage; exit 2 ;;
    -h | --help) usage; exit 0 ;;
    -*) die "unknown option: $SPEC" ;;
esac
shift
while [ $# -gt 0 ]; do
    case "$1" in
        --code)
            [ $# -ge 2 ] || die "--code needs a value"
            [ -n "$2" ] || die "--code needs a positive integer"
            CODE="$2"
            shift 2
            ;;
        --dry-run) DRY_RUN=1; shift ;;
        -h | --help) usage; exit 0 ;;
        *) die "unknown option: $1" ;;
    esac
done

[ -f "$FILE" ] || die "missing $FILE"
command -v python3 >/dev/null 2>&1 || die "python3 is required"

python3 - "$FILE" "$SPEC" "$CODE" "$DRY_RUN" <<'PY'
import os
import re
import sys

path, spec, code_override, dry_run = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4] == "1"
text = open(path, encoding="utf-8").read()

code_match = re.search(r"(versionCode\s*=\s*)(\d+)", text)
name_match = re.search(r'(versionName\s*=\s*")([^"]+)(")', text)
if not code_match or not name_match:
    sys.exit(f"error: versionCode/versionName not found in {path}")

old_name = name_match.group(2)
old_code = int(code_match.group(2))

if spec in {"patch", "minor", "major"}:
    parts = old_name.split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        sys.exit(f"error: versionName '{old_name}' is not X.Y.Z; pass an explicit version")
    major, minor, patch = map(int, parts)
    if spec == "major":
        major, minor, patch = major + 1, 0, 0
    elif spec == "minor":
        minor, patch = minor + 1, 0
    else:
        patch += 1
    new_name = f"{major}.{minor}.{patch}"
elif re.fullmatch(r"\d+\.\d+\.\d+", spec):
    new_name = spec
else:
    sys.exit(f"error: '{spec}' is not patch|minor|major|X.Y.Z")

if code_override:
    if not code_override.isdigit():
        sys.exit("error: --code must be a positive integer")
    new_code = int(code_override)
else:
    new_code = old_code + 1

if not 1 <= new_code <= 2_100_000_000:
    sys.exit("error: versionCode must be between 1 and 2100000000")

text, code_count = re.subn(r"(versionCode\s*=\s*)\d+", rf"\g<1>{new_code}", text, count=1)
text, name_count = re.subn(r'(versionName\s*=\s*")[^"]+(")', rf"\g<1>{new_name}\g<2>", text, count=1)
if code_count != 1 or name_count != 1:
    sys.exit("error: expected exactly one versionCode and one versionName")

if dry_run:
    print(f"dry-run: versionName {old_name} -> {new_name}")
    print(f"dry-run: versionCode {old_code} -> {new_code}")
    sys.exit(0)

tmp = path + ".tmp"
with open(tmp, "w", encoding="utf-8") as handle:
    handle.write(text)
os.replace(tmp, path)
print(f"versionName {old_name} -> {new_name}")
print(f"versionCode {old_code} -> {new_code}")
PY
