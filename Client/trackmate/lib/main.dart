import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';
import 'package:flutter_native_splash/flutter_native_splash.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';
import 'core/services/app_version_service.dart';
import 'core/services/update_checker.dart';
import 'core/theme/app_theme.dart';
import 'core/widgets/update_dialog.dart';
import 'location_gate.dart';
import 'splash_screen.dart';
import 'startup_gate.dart';

void main() {
  WidgetsBinding widgetsBinding = WidgetsFlutterBinding.ensureInitialized();
  FlutterNativeSplash.preserve(widgetsBinding: widgetsBinding);

  runApp(
    const ProviderScope(
      child: RootApp(),
    ),
  );
}

class RootApp extends StatefulWidget {
  const RootApp({super.key});

  @override
  State<RootApp> createState() => _RootAppState();
}

class _RootAppState extends State<RootApp> {
  bool _showSplash = true;

  /// Kicked off immediately at boot — in parallel with the splash animation
  /// and the location gate, not after them — so the update dialog (driven by
  /// [updateSeverityNotifier] below) can appear on the very first screen the
  /// user sees rather than waiting until routing to home/login.
  late final Future<({String version, bool isAuthenticated})>
      _startupInfoFuture = _fetchStartupInfo();

  Future<({String version, bool isAuthenticated})> _fetchStartupInfo() async {
    final service = AppVersionService();
    final current = await service.getFrontendVersion();
    final info = await service.fetchStartupInfo();
    updateSeverityNotifier.value = compareVersions(
      currentVersion: current,
      latestVersion: info.version,
    );
    return info;
  }

  @override
  void initState() {
    super.initState();
    SchedulerBinding.instance.addPostFrameCallback((_) {
      FlutterNativeSplash.remove();
    });
  }

  @override
  Widget build(BuildContext context) {
    // A single persistent MaterialApp hosts every phase (splash, location
    // gate, startup gate, routed app) plus the update overlay as a Stack
    // sibling — so the overlay can render over any of them, including the
    // splash screen itself, not just the final routed screen.
    return MaterialApp(
      debugShowCheckedModeBanner: false,
      theme: AppTheme.lightTheme,
      home: Stack(
        children: [
          _phaseContent(),
          const UpdateOverlay(),
        ],
      ),
    );
  }

  Widget _phaseContent() {
    if (_showSplash) {
      return SplashScreen(
        onComplete: () => setState(() => _showSplash = false),
      );
    }

    // After splash: LocationGate (device location enabled?) wraps
    // StartupGate (awaits the startup info fetch to set the initial route)
    // wraps the real App.
    return LocationGate(
      child: StartupGate(
        startupInfoFuture: _startupInfoFuture,
        child: const App(),
      ),
    );
  }
}
