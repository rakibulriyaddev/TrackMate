import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/material.dart';
import 'package:flutter/scheduler.dart';
import 'package:flutter_native_splash/flutter_native_splash.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';
import 'core/services/location_status_service.dart';
import 'core/services/push_notification_service.dart';
import 'core/theme/app_theme.dart';
import 'core/widgets/update_dialog.dart';
import 'splash_screen.dart';

Future<void> main() async {
  WidgetsBinding widgetsBinding = WidgetsFlutterBinding.ensureInitialized();
  FlutterNativeSplash.preserve(widgetsBinding: widgetsBinding);

  await Firebase.initializeApp();
  // Must be registered before runApp — Android can deliver a message while
  // the app is fully backgrounded/terminated, invoking this in its own
  // isolate.
  FirebaseMessaging.onBackgroundMessage(firebaseMessagingBackgroundHandler);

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

class _RootAppState extends State<RootApp> with WidgetsBindingObserver {
  bool _showSplash = true;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    SchedulerBinding.instance.addPostFrameCallback((_) {
      FlutterNativeSplash.remove();
    });
    // Runtime location awareness (separate from splash's own one-time gate)
    // — the user can turn location off at any point after reaching home, so
    // this stays live for the rest of the app's lifetime.
    locationStatusMonitor.start();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    locationStatusMonitor.dispose();
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    super.didChangeAppLifecycleState(state);
    if (state == AppLifecycleState.resumed) {
      _recheckLocation();
    }
  }

  // recheck() itself only re-prompts the native service-off dialog (see
  // LocationStatusMonitor) — permission-denied has no status stream to key
  // off, so cover it here: still unavailable after a recheck means either
  // permission or service is off, and attemptEnableLocation surfaces
  // whichever native prompt actually applies.
  Future<void> _recheckLocation() async {
    await locationStatusMonitor.recheck();
    if (!locationAvailableNotifier.value) {
      await attemptEnableLocation(mounted ? context : null);
    }
  }

  @override
  Widget build(BuildContext context) {
    // A single persistent MaterialApp hosts every phase (splash, routed app)
    // plus the update overlay as a Stack sibling — so the overlay can render
    // over any of them, including the splash screen itself, not just the
    // final routed screen.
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
      // Splash itself gates on location first, then awaits the startup
      // fetch, sets the initial route on success, and surfaces retry UI in
      // place on failure — it only hands off to App once a real answer is
      // in for both.
      return SplashScreen(
        onComplete: () => setState(() => _showSplash = false),
      );
    }

    return const App();
  }
}
