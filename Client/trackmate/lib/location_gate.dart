// location_gate.dart
import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';

class LocationGate extends StatefulWidget {
  final Widget child;
  const LocationGate({super.key, required this.child});

  @override
  State<LocationGate> createState() => _LocationGateState();
}

class _LocationGateState extends State<LocationGate>
    with TickerProviderStateMixin {
  _PermissionStatus _status = _PermissionStatus.checking;

  late AnimationController _iconController;
  late AnimationController _contentController;
  late Animation<double> _iconScale;
  late Animation<double> _iconOpacity;
  late Animation<double> _contentOpacity;
  late Animation<Offset> _contentSlide;

  @override
  void initState() {
    super.initState();

    _iconController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 700),
    );
    _contentController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 600),
    );

    _iconScale = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(parent: _iconController, curve: Curves.elasticOut),
    );
    _iconOpacity = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _iconController,
        curve: const Interval(0.0, 0.4, curve: Curves.easeIn),
      ),
    );
    _contentOpacity = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _contentController,
        curve: Curves.easeIn,
      ),
    );
    _contentSlide =
        Tween<Offset>(begin: const Offset(0, 0.3), end: Offset.zero).animate(
      CurvedAnimation(parent: _contentController, curve: Curves.easeOut),
    );

    _checkPermission();
  }

  @override
  void dispose() {
    _iconController.dispose();
    _contentController.dispose();
    super.dispose();
  }

  Future<void> _checkPermission() async {
    setState(() => _status = _PermissionStatus.checking);

    // 1. Check if location services are enabled on device
    final serviceEnabled = await Geolocator.isLocationServiceEnabled();
    if (!serviceEnabled) {
      _showDenied(_PermissionStatus.serviceDisabled);
      return;
    }

    // 2. Check / request permission
    LocationPermission permission = await Geolocator.checkPermission();

    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
    }

    if (permission == LocationPermission.denied) {
      _showDenied(_PermissionStatus.denied);
      return;
    }

    if (permission == LocationPermission.deniedForever) {
      _showDenied(_PermissionStatus.deniedForever);
      return;
    }

    // Granted
    setState(() => _status = _PermissionStatus.granted);
  }

  void _showDenied(_PermissionStatus s) {
    setState(() => _status = s);
    _iconController.forward(from: 0);
    Future.delayed(const Duration(milliseconds: 300), () {
      if (mounted) _contentController.forward(from: 0);
    });
  }

  Future<void> _openSettings() async {
    await Geolocator.openAppSettings();
    // Re-check after user returns from settings
    await Future.delayed(const Duration(milliseconds: 800));
    _iconController.reset();
    _contentController.reset();
    _checkPermission();
  }

  Future<void> _openLocationSettings() async {
    await Geolocator.openLocationSettings();
    await Future.delayed(const Duration(milliseconds: 800));
    _iconController.reset();
    _contentController.reset();
    _checkPermission();
  }

  @override
  Widget build(BuildContext context) {
    if (_status == _PermissionStatus.granted) return widget.child;
    if (_status == _PermissionStatus.checking) {
      return const MaterialApp(
        debugShowCheckedModeBanner: false,
        home: Scaffold(
          backgroundColor: Color(0xFF0A1628),
          body: Center(
            child: CircularProgressIndicator(
              color: Color(0xFF00C2FF),
              strokeWidth: 2,
            ),
          ),
        ),
      );
    }

    final isForever = _status == _PermissionStatus.deniedForever;
    final isService = _status == _PermissionStatus.serviceDisabled;

    return MaterialApp(
      debugShowCheckedModeBanner: false,
      home: Scaffold(
        body: Container(
          decoration: const BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [Color(0xFF0A1628), Color(0xFF0D2137), Color(0xFF0A1628)],
              stops: [0.0, 0.5, 1.0],
            ),
          ),
          child: SafeArea(
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: 32),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  // Icon
                  AnimatedBuilder(
                    animation: _iconController,
                    builder: (_, __) => Transform.scale(
                      scale: _iconScale.value,
                      child: Opacity(
                        opacity: _iconOpacity.value,
                        child: Container(
                          width: 88,
                          height: 88,
                          decoration: BoxDecoration(
                            shape: BoxShape.circle,
                            gradient: LinearGradient(
                              begin: Alignment.topLeft,
                              end: Alignment.bottomRight,
                              colors: isService
                                  ? [
                                      const Color(0xFFFF9800),
                                      const Color(0xFFFF5722),
                                    ]
                                  : [
                                      const Color(0xFFEF5350),
                                      const Color(0xFFB71C1C),
                                    ],
                            ),
                            boxShadow: [
                              BoxShadow(
                                color: (isService
                                        ? const Color(0xFFFF9800)
                                        : const Color(0xFFEF5350))
                                    .withOpacity(0.4),
                                blurRadius: 24,
                                spreadRadius: 2,
                              ),
                            ],
                          ),
                          child: Icon(
                            isService
                                ? Icons.location_disabled_rounded
                                : Icons.location_off_rounded,
                            color: Colors.white,
                            size: 42,
                          ),
                        ),
                      ),
                    ),
                  ),

                  const SizedBox(height: 36),

                  // Text + buttons
                  AnimatedBuilder(
                    animation: _contentController,
                    builder: (_, __) => SlideTransition(
                      position: _contentSlide,
                      child: FadeTransition(
                        opacity: _contentOpacity,
                        child: Column(
                          children: [
                            Text(
                              isService
                                  ? 'Location Services Off'
                                  : 'Location Required',
                              textAlign: TextAlign.center,
                              style: const TextStyle(
                                fontSize: 26,
                                fontWeight: FontWeight.w700,
                                color: Colors.white,
                                letterSpacing: -0.5,
                              ),
                            ),
                            const SizedBox(height: 14),
                            Text(
                              isService
                                  ? 'Please enable Location Services in your device settings so TrackMate can show you on the map.'
                                  : isForever
                                      ? 'Location permission was permanently denied. Please open Settings and allow location access for TrackMate.'
                                      : 'TrackMate needs your location to share it with your group and show everyone on the map.',
                              textAlign: TextAlign.center,
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w400,
                                color: Colors.white.withOpacity(0.55),
                                height: 1.55,
                                letterSpacing: 0.1,
                              ),
                            ),
                            const SizedBox(height: 40),

                            // Primary button
                            SizedBox(
                              width: double.infinity,
                              child: GestureDetector(
                                onTap: isService
                                    ? _openLocationSettings
                                    : isForever
                                        ? _openSettings
                                        : _checkPermission,
                                child: Container(
                                  padding: const EdgeInsets.symmetric(
                                      vertical: 16),
                                  decoration: BoxDecoration(
                                    gradient: const LinearGradient(
                                      colors: [
                                        Color(0xFF00C2FF),
                                        Color(0xFF0077FF),
                                      ],
                                    ),
                                    borderRadius: BorderRadius.circular(14),
                                    boxShadow: [
                                      BoxShadow(
                                        color: const Color(0xFF00C2FF)
                                            .withOpacity(0.35),
                                        blurRadius: 16,
                                        offset: const Offset(0, 4),
                                      ),
                                    ],
                                  ),
                                  child: Row(
                                    mainAxisAlignment: MainAxisAlignment.center,
                                    children: [
                                      Icon(
                                        isService || isForever
                                            ? Icons.settings_rounded
                                            : Icons.location_on_rounded,
                                        color: Colors.white,
                                        size: 18,
                                      ),
                                      const SizedBox(width: 8),
                                      Text(
                                        isService
                                            ? 'Open Location Settings'
                                            : isForever
                                                ? 'Open Settings'
                                                : 'Allow Location Access',
                                        style: const TextStyle(
                                          fontSize: 15,
                                          fontWeight: FontWeight.w600,
                                          color: Colors.white,
                                          letterSpacing: 0.2,
                                        ),
                                      ),
                                    ],
                                  ),
                                ),
                              ),
                            ),

                            // Secondary retry button (not shown for forever-denied)
                            if (!isForever) ...[
                              const SizedBox(height: 14),
                              SizedBox(
                                width: double.infinity,
                                child: GestureDetector(
                                  onTap: () {
                                    _iconController.reset();
                                    _contentController.reset();
                                    _checkPermission();
                                  },
                                  child: Container(
                                    padding: const EdgeInsets.symmetric(
                                        vertical: 15),
                                    decoration: BoxDecoration(
                                      color:
                                          Colors.white.withOpacity(0.07),
                                      borderRadius:
                                          BorderRadius.circular(14),
                                      border: Border.all(
                                        color:
                                            Colors.white.withOpacity(0.12),
                                        width: 1,
                                      ),
                                    ),
                                    child: const Row(
                                      mainAxisAlignment:
                                          MainAxisAlignment.center,
                                      children: [
                                        Icon(
                                          Icons.refresh_rounded,
                                          color: Colors.white70,
                                          size: 17,
                                        ),
                                        SizedBox(width: 7),
                                        Text(
                                          'Try Again',
                                          style: TextStyle(
                                            fontSize: 14,
                                            fontWeight: FontWeight.w500,
                                            color: Colors.white70,
                                          ),
                                        ),
                                      ],
                                    ),
                                  ),
                                ),
                              ),
                            ],
                          ],
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

enum _PermissionStatus {
  checking,
  granted,
  denied,
  deniedForever,
  serviceDisabled,
}