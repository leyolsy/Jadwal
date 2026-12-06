#!/usr/bin/env python3
"""Create or update a GitHub Release on leyolsy/Jadwal with signed release split APKs."""

import argparse
import hashlib
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path


ROOT = Path(__file__).resolve().parent.parent
GRADLE_FILE = ROOT / "app" / "build.gradle.kts"
RELEASE_DIR = ROOT / "app" / "build" / "outputs" / "apk" / "release"
METADATA_FILE = RELEASE_DIR / "output-metadata.json"


def read_version() -> tuple[str, int]:
    text = GRADLE_FILE.read_text(encoding="utf-8")
    code_match = re.search(r"versionCode\s*=\s*(\d+)", text)
    name_match = re.search(r'versionName\s*=\s*"([^"]+)"', text)
    if not code_match or not name_match:
        sys.exit(f"error: could not parse versionCode/versionName in {GRADLE_FILE}")
    return name_match.group(1), int(code_match.group(1))


def find_release_apks() -> list[tuple[str, Path]]:
    """Locate arm64-v8a and armeabi-v7a signed release APKs (never debug APKs)."""
    by_abi: dict[str, Path] = {}
    if METADATA_FILE.is_file():
        meta = json.loads(METADATA_FILE.read_text(encoding="utf-8"))
        if meta.get("variantName") != "release":
            sys.exit(f"error: {METADATA_FILE} variantName is not 'release'")
        for element in meta.get("elements", []):
            output_file = element.get("outputFile") or ""
            if "debug" in output_file.lower() or not output_file.endswith(".apk"):
                continue
            apk_path = RELEASE_DIR / output_file
            abis = [f.get("value") for f in element.get("filters", []) if f.get("filterType") == "ABI"]
            abi = abis[0] if abis else None
            if abi in {"arm64-v8a", "armeabi-v7a"} and apk_path.is_file():
                by_abi[abi] = apk_path

    if "arm64-v8a" not in by_abi:
        candidate = RELEASE_DIR / "app-arm64-v8a-release.apk"
        if candidate.is_file():
            by_abi["arm64-v8a"] = candidate
    if "armeabi-v7a" not in by_abi:
        candidate = RELEASE_DIR / "app-armeabi-v7a-release.apk"
        if candidate.is_file():
            by_abi["armeabi-v7a"] = candidate

    missing = [abi for abi in ("arm64-v8a", "armeabi-v7a") if abi not in by_abi]
    if missing:
        sys.exit(
            f"error: missing release APK(s) for {', '.join(missing)} in {RELEASE_DIR}. "
            "Run ./scripts/build-apk.sh release first."
        )

    return [("arm64", by_abi["arm64-v8a"]), ("arm32", by_abi["armeabi-v7a"])]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def get_token() -> str:
    for var in ("GITHUB_TOKEN", "GH_TOKEN"):
        val = os.environ.get(var, "").strip()
        if val:
            return val
    res = subprocess.run(
        ["git", "-C", str(ROOT), "remote", "get-url", "origin"],
        capture_output=True,
        text=True,
        check=False,
    )
    url = res.stdout.strip()
    if "@" in url and "://" in url:
        creds = url.split("://", 1)[1].split("@", 1)[0]
        return creds.split(":", 1)[1] if ":" in creds else creds
    fallback = os.environ.get("GITHUB_PERSONAL_ACCESS_TOKEN", "").strip()
    if fallback:
        return fallback
    sys.exit("error: set GITHUB_TOKEN, GH_TOKEN, or configure git remote origin credentials")


def build_downloads_section(assets: list[tuple[str, str, Path, str]]) -> str:
    rows = []
    for arch, asset_name, path, digest in assets:
        size_mb = path.stat().st_size / (1024 * 1024)
        if arch == "arm64":
            abi_label = "**arm64-v8a** (64-bit)"
            target = "Modern Android phones & tablets *(Recommended)*"
        else:
            abi_label = "**armeabi-v7a** (32-bit)"
            target = "Older 32-bit Android devices"
        rows.append(f"| `{asset_name}` | {abi_label} | {target} | {size_mb:.2f} MB | `{digest}` |")
    return (
        "\n\n---\n\n"
        "### Downloads & Architecture\n\n"
        "| File | Architecture | Target Devices | Size | SHA-256 |\n"
        "|---|---|---|---|---|\n"
        + "\n".join(rows)
        + "\n"
    )


def api_json(url: str, token: str, method: str = "GET", payload: dict | None = None) -> dict:
    headers = {
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "Jadwal-Kotlin-Release-Script",
    }
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    with urllib.request.urlopen(req) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main() -> None:
    version_name, version_code = read_version()

    parser = argparse.ArgumentParser(description="Publish signed release APKs to GitHub Releases.")
    parser.add_argument("--repo", default="leyolsy/Jadwal", help="GitHub owner/repo (default: leyolsy/Jadwal)")
    parser.add_argument("--tag", default=f"v{version_name}", help=f"Release tag (default: v{version_name})")
    parser.add_argument("--title", default=f"v{version_name} — Jadwal", help="Release title")
    parser.add_argument("--notes", default="", help="Release notes markdown body")
    parser.add_argument("--notes-file", type=Path, help="Read release notes from a markdown file")
    parser.add_argument("--draft", action="store_true", help="Create release as draft")
    parser.add_argument("--dry-run", action="store_true", help="Print planned release & asset hashes without network calls")
    args = parser.parse_args()

    apks = find_release_apks()
    prepared: list[tuple[str, str, Path, str]] = []
    for arch, path in apks:
        asset_name = f"jadwal-v{version_name}-{version_code}-{arch}-release.apk"
        prepared.append((arch, asset_name, path, sha256_file(path)))

    notes = args.notes_file.read_text(encoding="utf-8").strip() if args.notes_file else args.notes.strip()
    if not notes:
        notes = f"## What's new in {args.tag}\n\n- Native Kotlin + Jetpack Compose release (`{version_name}+{version_code}`)."
    body = notes + build_downloads_section(prepared)

    if args.dry_run:
        print(f"dry-run: repo={args.repo} tag={args.tag} title={args.title!r} draft={args.draft}")
        for _, asset_name, path, digest in prepared:
            print(f"dry-run: asset={asset_name} <- {path} ({path.stat().st_size} bytes, sha256={digest})")
        print("\n--- Release Body ---\n" + body)
        return

    token = get_token()
    releases_url = f"https://api.github.com/repos/{args.repo}/releases"
    payload = {
        "tag_name": args.tag,
        "name": args.title,
        "body": body,
        "draft": args.draft,
        "prerelease": False,
    }

    try:
        release = api_json(releases_url, token, method="POST", payload=payload)
        print(f"Created release {args.tag} (id={release['id']})")
    except urllib.error.HTTPError as err:
        if err.code != 422:
            raise
        release = api_json(f"{releases_url}/tags/{args.tag}", token)
        release = api_json(f"{releases_url}/{release['id']}", token, method="PATCH", payload=payload)
        print(f"Updated existing release {args.tag} (id={release['id']})")

    release_id = release["id"]
    existing_assets = {a["name"]: a for a in release.get("assets", [])}

    for _, asset_name, path, digest in prepared:
        file_bytes = path.read_bytes()
        file_size = len(file_bytes)
        existing = existing_assets.get(asset_name)
        if existing:
            existing_digest = (existing.get("digest") or "").lower()
            if existing.get("size") == file_size and existing_digest.endswith(digest):
                print(f"Skipping {asset_name} (already uploaded with matching SHA-256)")
                continue
            sys.exit(f"error: asset {asset_name} already exists on {args.tag} with different bytes/hash")

        upload_url = f"https://uploads.github.com/repos/{args.repo}/releases/{release_id}/assets?name={asset_name}"
        headers = {
            "Authorization": f"Bearer {token}",
            "Content-Type": "application/vnd.android.package-archive",
            "Content-Length": str(file_size),
            "User-Agent": "Jadwal-Kotlin-Release-Script",
        }
        req = urllib.request.Request(upload_url, data=file_bytes, headers=headers, method="POST")
        with urllib.request.urlopen(req) as resp:
            uploaded = json.loads(resp.read().decode("utf-8"))
        print(f"Uploaded {asset_name} -> {uploaded.get('browser_download_url')}")

    print("Release published successfully.")


if __name__ == "__main__":
    main()
