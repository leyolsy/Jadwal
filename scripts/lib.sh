#!/usr/bin/env bash
# Shared discovery helpers for the APK scripts. No project-specific values here.

set -euo pipefail

project_root() {
    cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd
}

read_property() {
    local file="$1" key="$2"
    [ -f "$file" ] || return 0
    sed -n "s|^${key}=||p" "$file" | head -n 1
}

catalog_value() {
    local file="$1" key="$2"
    [ -f "$file" ] || return 0
    sed -n "s|^${key} = \"\\(.*\\)\"|\\1|p" "$file" | head -n 1
}

find_sdk() {
    local root="$1" sdk
    local configured
    configured="$(read_property "$root/local.properties" 'sdk\.dir')"
    for sdk in "$configured" "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}"; do
        if [ -n "$sdk" ] && [ -d "$sdk" ]; then
            printf '%s\n' "$sdk"
            return 0
        fi
    done
    return 1
}

latest_build_tools() {
    local sdk="$1"
    find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -V | tail -n 1
}

die() {
    printf 'error: %s\n' "$*" >&2
    exit 1
}

format_size() {
    local path="$1"
    if [ -e "$path" ]; then
        du -sh "$path" 2>/dev/null | cut -f 1
    else
        printf 'absent'
    fi
}
