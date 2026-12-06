// One-off generator input for tools/gen_schemes.py. Not part of the Android build.
//
// Copies the ten resolved `ColorScheme`s out of the shipped Flutter theme so the
// Kotlin literals cannot drift from what the old APK rendered. Uses the same
// Flutter 3.44.2 toolchain the source app was built with.
//
// Run from the source workspace:
//   cp "$TARGET/tools/dump_schemes.dart" test/dump_schemes.dart
//   flutter test test/dump_schemes.dart | sed -n '/SCHEMES_JSON_BEGIN/,/SCHEMES_JSON_END/p'
//   rm test/dump_schemes.dart
// Copy the JSON between the markers to "$TARGET/tools/schemes.json", then run
// tools/gen_schemes.py.
import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import '../lib/theme/relational_theme.dart';

Map<String, String> _roles(ColorScheme c) {
  String h(Color x) =>
      '#${x.toARGB32().toRadixString(16).padLeft(8, '0').substring(2).toUpperCase()}';
  return {
    'primary': h(c.primary),
    'onPrimary': h(c.onPrimary),
    'primaryContainer': h(c.primaryContainer),
    'onPrimaryContainer': h(c.onPrimaryContainer),
    'inversePrimary': h(c.inversePrimary),
    'secondary': h(c.secondary),
    'onSecondary': h(c.onSecondary),
    'secondaryContainer': h(c.secondaryContainer),
    'onSecondaryContainer': h(c.onSecondaryContainer),
    'tertiary': h(c.tertiary),
    'onTertiary': h(c.onTertiary),
    'tertiaryContainer': h(c.tertiaryContainer),
    'onTertiaryContainer': h(c.onTertiaryContainer),
    'background': h(c.background),
    'onBackground': h(c.onBackground),
    'surface': h(c.surface),
    'onSurface': h(c.onSurface),
    'surfaceVariant': h(c.surfaceVariant),
    'onSurfaceVariant': h(c.onSurfaceVariant),
    'surfaceTint': h(c.surfaceTint),
    'surfaceDim': h(c.surfaceDim),
    'surfaceBright': h(c.surfaceBright),
    'surfaceContainerLowest': h(c.surfaceContainerLowest),
    'surfaceContainerLow': h(c.surfaceContainerLow),
    'surfaceContainer': h(c.surfaceContainer),
    'surfaceContainerHigh': h(c.surfaceContainerHigh),
    'surfaceContainerHighest': h(c.surfaceContainerHighest),
    'inverseSurface': h(c.inverseSurface),
    'onInverseSurface': h(c.onInverseSurface),
    'primaryFixed': h(c.primaryFixed),
    'primaryFixedDim': h(c.primaryFixedDim),
    'onPrimaryFixed': h(c.onPrimaryFixed),
    'onPrimaryFixedVariant': h(c.onPrimaryFixedVariant),
    'secondaryFixed': h(c.secondaryFixed),
    'secondaryFixedDim': h(c.secondaryFixedDim),
    'onSecondaryFixed': h(c.onSecondaryFixed),
    'onSecondaryFixedVariant': h(c.onSecondaryFixedVariant),
    'tertiaryFixed': h(c.tertiaryFixed),
    'tertiaryFixedDim': h(c.tertiaryFixedDim),
    'onTertiaryFixed': h(c.onTertiaryFixed),
    'onTertiaryFixedVariant': h(c.onTertiaryFixedVariant),
    'shadow': h(c.shadow),
    'error': h(c.error),
    'onError': h(c.onError),
    'errorContainer': h(c.errorContainer),
    'onErrorContainer': h(c.onErrorContainer),
    'outline': h(c.outline),
    'outlineVariant': h(c.outlineVariant),
    'scrim': h(c.scrim),
  };
}

void main() {
  test('dump schemes', () {
    const accents = ['default', 'navy', 'copper', 'sage', 'slate'];
    final out = <String, Map<String, String>>{};
    for (final accent in accents) {
      for (final brightness in Brightness.values) {
        final theme = buildRelationalTheme(brightness, accent: accent);
        out['$accent-${brightness.name}'] = _roles(theme.colorScheme);
      }
    }
    print('SCHEMES_JSON_BEGIN');
    print(const JsonEncoder.withIndent('  ').convert(out));
    print('SCHEMES_JSON_END');
  });
}
