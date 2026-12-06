#!/usr/bin/env python3
"""Generate ColorSchemes.kt from the schemes dumped out of the Flutter theme.

Input: tools/schemes.json, produced by tools/dump_schemes.dart run against
../Jadwal/lib/theme/relational_theme.dart with the same Flutter 3.44.2 toolchain.

The three pinned content slots are overridden with the corrected accessibility
tables from analyzed_plan.md (D9); every other slot keeps the Material Color
Utilities value the Flutter app shipped.
"""

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SCHEMES = ROOT / "schemes.json"
OUT = ROOT.parent / "app/src/main/java/com/example/jadwal/ui/theme/ColorSchemes.kt"

TEXT_PRIMARY = "#1A1612"
WHITE = "#FFFFFF"

# onAction: first candidate that clears 4.5:1 against action.
ON_ACTION = {
    ("default", "light"): TEXT_PRIMARY, ("default", "dark"): TEXT_PRIMARY,
    ("navy", "light"): WHITE, ("navy", "dark"): TEXT_PRIMARY,
    ("copper", "light"): TEXT_PRIMARY, ("copper", "dark"): TEXT_PRIMARY,
    ("sage", "light"): WHITE, ("sage", "dark"): TEXT_PRIMARY,
    ("slate", "light"): WHITE, ("slate", "dark"): TEXT_PRIMARY,
}

# onPrimaryContainer: primary text on the light tint, the light tint itself on
# the dark tint. Both tables clear 4.5:1 against primaryContainer.
LIGHT_TINT = {
    "default": "#FFF3D6", "navy": "#E8EFF7", "copper": "#FAEDE3",
    "sage": "#EAF2EB", "slate": "#F1F3F5",
}
ON_PRIMARY_CONTAINER = {
    (accent, "light"): TEXT_PRIMARY for accent in LIGHT_TINT
} | {
    (accent, "dark"): tint for accent, tint in LIGHT_TINT.items()
}

# onError: white fails on the dark coral (#F28B82 is 2.39:1).
ON_ERROR = {"light": WHITE, "dark": TEXT_PRIMARY}

KEY_NAMES = {
    "default": "default", "navy": "navy", "copper": "copper",
    "sage": "sage", "slate": "slate",
}

ROLE_MAP = [
    ("primary", "primary"),
    ("onPrimary", "onPrimary"),
    ("primaryContainer", "primaryContainer"),
    ("onPrimaryContainer", "onPrimaryContainer"),
    ("inversePrimary", "inversePrimary"),
    ("secondary", "secondary"),
    ("onSecondary", "onSecondary"),
    ("secondaryContainer", "secondaryContainer"),
    ("onSecondaryContainer", "onSecondaryContainer"),
    ("tertiary", "tertiary"),
    ("onTertiary", "onTertiary"),
    ("tertiaryContainer", "tertiaryContainer"),
    ("onTertiaryContainer", "onTertiaryContainer"),
    ("background", "background"),
    ("onBackground", "onBackground"),
    ("surface", "surface"),
    ("onSurface", "onSurface"),
    ("surfaceVariant", "surfaceVariant"),
    ("onSurfaceVariant", "onSurfaceVariant"),
    ("surfaceTint", "surfaceTint"),
    ("inverseSurface", "inverseSurface"),
    ("onInverseSurface", "inverseOnSurface"),
    ("error", "error"),
    ("onError", "onError"),
    ("errorContainer", "errorContainer"),
    ("onErrorContainer", "onErrorContainer"),
    ("outline", "outline"),
    ("outlineVariant", "outlineVariant"),
    ("scrim", "scrim"),
    ("surfaceBright", "surfaceBright"),
    ("surfaceContainer", "surfaceContainer"),
    ("surfaceContainerHigh", "surfaceContainerHigh"),
    ("surfaceContainerHighest", "surfaceContainerHighest"),
    ("surfaceContainerLow", "surfaceContainerLow"),
    ("surfaceContainerLowest", "surfaceContainerLowest"),
    ("surfaceDim", "surfaceDim"),
    ("primaryFixed", "primaryFixed"),
    ("primaryFixedDim", "primaryFixedDim"),
    ("onPrimaryFixed", "onPrimaryFixed"),
    ("onPrimaryFixedVariant", "onPrimaryFixedVariant"),
    ("secondaryFixed", "secondaryFixed"),
    ("secondaryFixedDim", "secondaryFixedDim"),
    ("onSecondaryFixed", "onSecondaryFixed"),
    ("onSecondaryFixedVariant", "onSecondaryFixedVariant"),
    ("tertiaryFixed", "tertiaryFixed"),
    ("tertiaryFixedDim", "tertiaryFixedDim"),
    ("onTertiaryFixed", "onTertiaryFixed"),
    ("onTertiaryFixedVariant", "onTertiaryFixedVariant"),
]

FACTORY = {"light": "lightColorScheme", "dark": "darkColorScheme"}
PROP = re.compile(r"val ([a-zA-Z]+):")


def main() -> None:
    schemes = json.loads(SCHEMES.read_text())
    blocks, entries = [], []
    for accent in ("default", "navy", "copper", "sage", "slate"):
        for mode in ("light", "dark"):
            data = dict(schemes[f"{accent}-{mode}"])
            data["onPrimary"] = ON_ACTION[(accent, mode)]
            data["onPrimaryContainer"] = ON_PRIMARY_CONTAINER[(accent, mode)]
            data["onError"] = ON_ERROR[mode]
            name = f"{accent}{mode.capitalize()}"
            entries.append((f"{accent}-{mode}", name))
            lines = [f"    val {name}: ColorScheme = {FACTORY[mode]}("]
            for flutter_name, kotlin_name in ROLE_MAP:
                hex_value = data[flutter_name]
                lines.append(f"        {kotlin_name} = Color(0xFF{hex_value[1:]}),")
            lines.append("    )")
            blocks.append("\n".join(lines))

    body = "\n\n".join(blocks)
    all_entries = ",\n".join(f'        "{key}" to {name}' for key, name in entries)
    arms = "\n".join(
        f"        Accent.{accent.upper()} -> if (dark) {accent}Dark else {accent}Light"
        for accent in KEY_NAMES
    )
    text = f'''package com.example.jadwal.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * The ten shipped Flutter color schemes (5 accents x 2 modes) as checked-in literals.
 * Generated by tools/gen_schemes.py from tools/schemes.json; do not edit by hand.
 * Slots the source theme did not pin keep their Material Color Utilities values.
 * [onPrimary], [onPrimaryContainer] and [onError] carry the D9 accessibility corrections.
 */
object ColorSchemes {{

{body}

    /** Keyed for the contract test: exactly five accents x two modes. */
    val all: List<Pair<String, ColorScheme>> = listOf(
{all_entries},
    )

    fun of(accent: Accent, dark: Boolean): ColorScheme = when (accent) {{
{arms}
    }}
}}
'''
    OUT.write_text(text)
    print(f"wrote {OUT.relative_to(OUT.parents[5])}")


if __name__ == "__main__":
    main()
