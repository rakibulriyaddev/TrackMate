import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';
import 'package:flutter_native_splash/flutter_native_splash.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';
import 'core/services/app_version_service.dart';
import 'core/services/update_checker.dart';
import 'location_gate.dart';
import 'splash_screen.dart';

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

  @override
  void initState() {
    super.initState();
    SchedulerBinding.instance.addPostFrameCallback((_) {
      FlutterNativeSplash.remove();
    });
  }

  Future<void> _checkForUpdate() async {
    final service = AppVersionService();
    final current = await service.getFrontendVersion();
    final latest = await service.getBackendVersion();
    if (latest == null) return;
    updateSeverityNotifier.value =
        compareVersions(currentVersion: current, latestVersion: latest);
  }

  @override
  Widget build(BuildContext context) {
    if (_showSplash) {
      return MaterialApp(
        debugShowCheckedModeBanner: false,
        home: SplashScreen(
          onComplete: () {
            setState(() => _showSplash = false);
            _checkForUpdate();
          },
        ),
      );
    }

    // After splash: LocationGate wraps App.
    // If permission is granted → App() loads normally.
    // If denied / service off → blocking screen is shown instead.
    return const LocationGate(
      child: App(),
    );
  }
}