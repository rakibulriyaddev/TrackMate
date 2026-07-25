import 'package:flutter/foundation.dart';

/// Compares app version against the backend-reported version, at
/// major.minor granularity only — patch/build bumps never trigger an update.
enum UpdateSeverity { none, minor, major }

/// Holds the current update prompt state. Set from the startup version
/// check; read by an overlay rendered in MaterialApp.router's `builder` so
/// it survives GoRouter's declarative page-stack reconciliation (a route
/// pushed via showDialog/Navigator.push gets popped the moment GoRouter's
/// auth redirect fires, before the user ever sees it).
final updateSeverityNotifier = ValueNotifier<UpdateSeverity?>(null);

/// The backend-reported version that triggered [updateSeverityNotifier] —
/// needed by the downloader to build the per-version download URL.
final updateLatestVersionNotifier = ValueNotifier<String?>(null);

UpdateSeverity compareVersions({
  required String currentVersion,
  required String latestVersion,
}) {
  final current = _majorMinor(currentVersion);
  final latest = _majorMinor(latestVersion);

  if (latest.$1 > current.$1) return UpdateSeverity.major;
  if (latest.$1 == current.$1 && latest.$2 > current.$2) {
    return UpdateSeverity.minor;
  }
  return UpdateSeverity.none;
}

(int, int) _majorMinor(String version) {
  final parts = version.split('.');
  final major = int.tryParse(parts.isNotEmpty ? parts[0] : '') ?? 0;
  final minor = int.tryParse(parts.length > 1 ? parts[1] : '') ?? 0;
  return (major, minor);
}
