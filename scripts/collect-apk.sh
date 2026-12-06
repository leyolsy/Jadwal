#!/usr/bin/env bash
# Copy finished application APKs into APK-Releases/<arch>/. Never invokes a build.
# Usage: scripts/collect-apk.sh [debug|release|all] [--module :app] [--abi arm64|arm32|all] [--dry-run]

set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=lib.sh
. "$SCRIPT_DIR/lib.sh"

ROOT="$(project_root)"
VARIANT=all
MODULE=""
ABI=all
DRY_RUN=0

usage() {
    cat <<'EOF'
usage: scripts/collect-apk.sh [debug|release|all] [--module :app] [--abi arm64|arm32|all] [--dry-run]

  debug|release|all  variant filter (default: all)
  --module :app      only collect this module's APKs
  --abi arm64|arm32  only collect that ABI (default: all)
  --dry-run          list what would be copied, change nothing

Reads variant metadata under each project module’s build/outputs/apk/. Test, intermediate and
third-party APKs are ignored. ABI-specific APKs go to APK-Releases/arm64/ or APK-Releases/arm32/;
universal APKs go to APK-Releases/universal/. Those folders are created only when an eligible
APK is actually copied.
EOF
}

while [ $# -gt 0 ]; do
    case "$1" in
        debug | release | all) VARIANT="$1" ;;
        --module)
            [ $# -ge 2 ] || die "--module needs a value"
            MODULE="$2"
            shift
            ;;
        --abi)
            [ $# -ge 2 ] || die "--abi needs a value"
            case "$2" in
                arm64 | arm32 | all) ABI="$2" ;;
                *) die "--abi must be arm64, arm32 or all" ;;
            esac
            shift
            ;;
        --dry-run) DRY_RUN=1 ;;
        -h | --help) usage; exit 0 ;;
        *) die "unknown option: $1 (try --help)" ;;
    esac
    shift
done

exec python3 - "$ROOT" "$VARIANT" "$MODULE" "$DRY_RUN" "$ABI" <<'PY'
import filecmp
import fcntl
import hashlib
import json
import os
import re
import shutil
import sys
from pathlib import Path

root = Path(sys.argv[1])
variant_filter = sys.argv[2]
module_filter = sys.argv[3].removeprefix(":").replace("/", ":")
if sys.argv[3] == ":":
    module_filter = ":"
dry_run = sys.argv[4] == "1"
abi_filter = sys.argv[5]
out_dir = root / "APK-Releases"


def declared_modules():
    """Read the literal module declarations used by this project's Gradle settings."""
    settings = next((p for p in (root / "settings.gradle.kts", root / "settings.gradle") if p.is_file()), None)
    if settings is None:
        sys.exit("error: Gradle settings file missing")
    contents = re.sub(r"/\*.*?\*/|(?m:^\s*//[^\n]*)", "", settings.read_text(), flags=re.S)
    modules = {":": root}
    for group in re.finditer(r"(?m)^\s*include\b\s*(?:\(([^)]*)\)|([^\n]+))", contents):
        for name in re.findall(r"""["']([:\w.-]+)["']""", (group.group(1) or group.group(2) or "").split("//", 1)[0]):
            path = name.strip(":")
            if path:
                modules[path] = root.joinpath(*path.split(":"))
    for name, directory in re.findall(
        r"""project\(\s*["']([^"']+)["']\s*\)\.projectDir\s*=\s*file\(\s*["']([^"']+)["']\s*\)""",
        contents,
    ):
        if name.strip(":") in modules:
            modules[name.strip(":")] = root / directory
    return modules


def module_slug(module):
    return module.replace("/", "-").replace(":", "-")


def same_bytes(left, right):
    return filecmp.cmp(left, right, shallow=False)


def sha256(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def element_abi(element):
    for entry in element.get("filters", []):
        if entry.get("filterType") == "ABI":
            return entry.get("value", "")
    return ""


def abi_folder(abi):
    if abi == "arm64-v8a":
        return "arm64"
    if abi == "armeabi-v7a":
        return "arm32"
    return abi or "universal"


candidates = []
seen = set()
outputs = []
for module, directory in declared_modules().items():
    if module_filter and module != module_filter:
        continue
    base = directory / "build/outputs/apk"
    if not base.resolve().is_relative_to(root):
        continue
    build_script = next((p for p in (directory / "build.gradle.kts", directory / "build.gradle") if p.exists()), None)
    if build_script and re.search(
        r"""(?:id\s*\(?\s*['"]com\.android\.test['"]|alias\(libs\.plugins\.android\.test\))""",
        build_script.read_text(),
    ):
        continue
    for metadata in base.rglob("output-metadata.json"):
        folders = metadata.parent.relative_to(base).parts
        if any(part.lower() in {"androidtest", "unittest", "testfixtures", "devicetest"} for part in folders):
            continue
        outputs.append((module, metadata))

for module, metadata in sorted(outputs):
    variant_dir = metadata.parent.name
    try:
        data = json.loads(metadata.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        print(f"warning: cannot read {metadata.relative_to(root)}: {error}", file=sys.stderr)
        continue

    if data.get("artifactType", {}).get("type") != "APK":
        continue

    variant = data.get("variantName") or variant_dir
    if variant_filter != "all" and variant_filter not in {variant, variant_dir}:
        continue

    if variant.endswith(("AndroidTest", "UnitTest", "TestFixtures", "DeviceTest")):
        continue

    for element in data.get("elements", []):
        output_file = element.get("outputFile", "")
        if not output_file or not output_file.endswith(".apk"):
            continue

        source = (metadata.parent / output_file).resolve()
        try:
            source.relative_to(metadata.parent.resolve())
        except ValueError:
            continue
        if not source.is_file() or source in seen:
            continue

        abi = element_abi(element)
        folder = abi_folder(abi)
        if abi_filter != "all" and folder != abi_filter:
            continue

        seen.add(source)
        candidates.append(
            {
                "source": source,
                "module": module,
                "variant": variant,
                "folder": folder,
                "version_code": str(element.get("versionCode", "0")),
                "version_name": str(element.get("versionName", "unknown")),
            }
        )

if not candidates:
    print(
        f"No eligible application APKs found for module={module_filter or 'all'} "
        f"variant={variant_filter} abi={abi_filter}."
    )
    print("Nothing to collect.")
    sys.exit(0)

# Serialize collectors so a second process cannot overwrite a destination chosen by the first.
if not dry_run:
    out_dir.mkdir(exist_ok=True)
    lock_fd = os.open(out_dir, os.O_RDONLY)
    fcntl.flock(lock_fd, fcntl.LOCK_EX)

def destination_names(source, item):
    yield source.name
    qualified = (
        f"{source.stem}-{module_slug(item['module'])}-{item['variant']}"
        f"-v{item['version_name']}-{item['version_code']}{source.suffix}"
    ).replace("/", "_").replace("\\", "_")
    yield qualified
    yield f"{Path(qualified).stem}-{sha256(source)[:8]}{source.suffix}"


copied = []
reused = []
planned = {}
for item in sorted(candidates, key=lambda c: (c["module"], c["variant"], c["folder"], c["source"].name)):
    source = item["source"]
    arch_dir = out_dir / item["folder"]
    for name in destination_names(source, item):
        target = arch_dir / name
        occupant = planned.get(target, target)
        if not occupant.exists():
            planned[target] = source
            copied.append((source, target))
            break
        if same_bytes(source, occupant):
            reused.append(target)
            break
    else:
        sys.exit(f"error: cannot uniquely name {source}; {target} differs")

for source, target in copied:
    if dry_run:
        print(f"would copy  {source.relative_to(root)} -> {target.relative_to(root)}")
        continue
    target.parent.mkdir(parents=True, exist_ok=True)
    temporary = target.with_name(f".{target.name}.{os.getpid()}.tmp")
    try:
        shutil.copy2(source, temporary)
        if not same_bytes(source, temporary):
            raise OSError("byte-for-byte verification failed")
        os.replace(temporary, target)
    finally:
        if temporary.exists():
            temporary.unlink()
    if not same_bytes(source, target):
        print(f"error: verification failed for {target}", file=sys.stderr)
        sys.exit(1)

    print(f"copied      {source.relative_to(root)} -> {target.relative_to(root)}")

for target in reused:
    print(f"reused      {target.relative_to(root)}")

verb = "would copy" if dry_run else "copied"
print()
print(f"APKs: {len(copied)} {verb}, {len(reused)} already present and identical.")
if not dry_run:
    print(f"Folder: {out_dir}")
PY
