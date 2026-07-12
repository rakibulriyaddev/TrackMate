// startup_gate.dart
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/router/app_router.dart';
import 'features/auth/auth_routes.dart';

/// Waits on the startup info fetch kicked off by [RootApp] at boot (version +
/// server-confirmed auth status), then sets the router's initial destination
/// — so `App()` mounts already routed to home or login with no flash.
/// The update-severity overlay itself is set by [RootApp], independent of
/// this gate, so it can appear as early as the splash screen.
class StartupGate extends ConsumerStatefulWidget {
  final Widget child;
  final Future<({String version, bool isAuthenticated})> startupInfoFuture;

  const StartupGate({
    super.key,
    required this.child,
    required this.startupInfoFuture,
  });

  @override
  ConsumerState<StartupGate> createState() => _StartupGateState();
}

class _StartupGateState extends ConsumerState<StartupGate> {
  bool _ready = false;

  @override
  void initState() {
    super.initState();
    _waitForStartupInfo();
  }

  Future<void> _waitForStartupInfo() async {
    final info = await widget.startupInfoFuture;
    ref.read(initialRouteProvider.notifier).state =
        info.isAuthenticated ? AuthRoutes.home : AuthRoutes.login;

    if (mounted) setState(() => _ready = true);
  }

  @override
  Widget build(BuildContext context) {
    if (!_ready) {
      return const Scaffold(
        backgroundColor: Color(0xFF0A1628),
        body: Center(
          child: CircularProgressIndicator(
            color: Color(0xFF00C2FF),
            strokeWidth: 2,
          ),
        ),
      );
    }
    return widget.child;
  }
}
