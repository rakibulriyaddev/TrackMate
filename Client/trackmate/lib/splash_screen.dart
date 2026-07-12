import 'package:flutter/material.dart';

import 'core/services/app_version_service.dart';

class SplashScreen extends StatefulWidget {
  final VoidCallback onComplete;

  const SplashScreen({super.key, required this.onComplete});

  @override
  State<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends State<SplashScreen>
    with TickerProviderStateMixin {
  late AnimationController _pulseController;
  late AnimationController _rippleController;
  late AnimationController _logoController;
  late AnimationController _textController;
  late AnimationController _fadeOutController;

  late Animation<double> _pulseAnimation;
  late Animation<double> _ripple1Animation;
  late Animation<double> _ripple2Animation;
  late Animation<double> _ripple3Animation;
  late Animation<double> _logoScaleAnimation;
  late Animation<double> _logoOpacityAnimation;
  late Animation<Offset> _titleSlideAnimation;
  late Animation<double> _titleOpacityAnimation;
  late Animation<Offset> _subtitleSlideAnimation;
  late Animation<double> _subtitleOpacityAnimation;
  late Animation<double> _taglineOpacityAnimation;
  late Animation<double> _fadeOutAnimation;

  final _versionService = AppVersionService();
  String? _frontendVersion;

  String get _versionLabel => _frontendVersion == null ? '' : 'v$_frontendVersion';

  @override
  void initState() {
    super.initState();

    // Pulse (pin icon breathing)
    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 1500),
    )..repeat(reverse: true);

    _pulseAnimation = Tween<double>(begin: 1.0, end: 1.12).animate(
      CurvedAnimation(parent: _pulseController, curve: Curves.easeInOut),
    );

    // Ripple rings
    _rippleController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2400),
    )..repeat();

    _ripple1Animation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _rippleController,
        curve: const Interval(0.0, 0.8, curve: Curves.easeOut),
      ),
    );
    _ripple2Animation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _rippleController,
        curve: const Interval(0.25, 1.0, curve: Curves.easeOut),
      ),
    );
    _ripple3Animation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _rippleController,
        curve: const Interval(0.5, 1.0, curve: Curves.easeOut),
      ),
    );

    // Logo entrance
    _logoController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 900),
    );

    _logoScaleAnimation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(parent: _logoController, curve: Curves.elasticOut),
    );
    _logoOpacityAnimation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _logoController,
        curve: const Interval(0.0, 0.5, curve: Curves.easeIn),
      ),
    );

    // Text entrance
    _textController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 800),
    );

    _titleSlideAnimation =
        Tween<Offset>(begin: const Offset(0, 0.6), end: Offset.zero).animate(
          CurvedAnimation(
            parent: _textController,
            curve: const Interval(0.0, 0.7, curve: Curves.easeOut),
          ),
        );
    _titleOpacityAnimation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _textController,
        curve: const Interval(0.0, 0.6, curve: Curves.easeIn),
      ),
    );

    _subtitleSlideAnimation =
        Tween<Offset>(begin: const Offset(0, 0.8), end: Offset.zero).animate(
          CurvedAnimation(
            parent: _textController,
            curve: const Interval(0.2, 0.9, curve: Curves.easeOut),
          ),
        );
    _subtitleOpacityAnimation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _textController,
        curve: const Interval(0.2, 0.8, curve: Curves.easeIn),
      ),
    );

    _taglineOpacityAnimation = Tween<double>(begin: 0.0, end: 1.0).animate(
      CurvedAnimation(
        parent: _textController,
        curve: const Interval(0.5, 1.0, curve: Curves.easeIn),
      ),
    );

    // Fade out
    _fadeOutController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 500),
    );
    _fadeOutAnimation = Tween<double>(begin: 1.0, end: 0.0).animate(
      CurvedAnimation(parent: _fadeOutController, curve: Curves.easeInOut),
    );

    _startSequence();
    _loadVersions();
  }

  Future<void> _loadVersions() async {
    final frontend = await _versionService.getFrontendVersion();
    if (!mounted) return;
    setState(() => _frontendVersion = frontend);
  }

  Future<void> _startSequence() async {
    await Future.delayed(const Duration(milliseconds: 200));
    _logoController.forward();
    await Future.delayed(const Duration(milliseconds: 500));
    _rippleController.forward();
    await Future.delayed(const Duration(milliseconds: 300));
    _textController.forward();
    await Future.delayed(const Duration(milliseconds: 2000));
    await _fadeOutController.forward();
    widget.onComplete();
  }

  @override
  void dispose() {
    _pulseController.dispose();
    _rippleController.dispose();
    _logoController.dispose();
    _textController.dispose();
    _fadeOutController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return FadeTransition(
      opacity: _fadeOutAnimation,
      child: Scaffold(
        body: Container(
          decoration: const BoxDecoration(
            gradient: LinearGradient(
              begin: Alignment.topLeft,
              end: Alignment.bottomRight,
              colors: [Color(0xFF0A1628), Color(0xFF0D2137), Color(0xFF0A1628)],
              stops: [0.0, 0.5, 1.0],
            ),
          ),
          child: Stack(
            children: [
              // Subtle grid / map texture
              CustomPaint(
                size: MediaQuery.of(context).size,
                painter: _MapGridPainter(),
              ),
              // Glowing orb background
              Center(
                child: AnimatedBuilder(
                  animation: _logoController,
                  builder: (_, __) {
                    return Container(
                      width: 260,
                      height: 260,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        gradient: RadialGradient(
                          colors: [
                            const Color(0xFF00C2FF).withOpacity(
                              0.12 * _logoOpacityAnimation.value,
                            ),
                            Colors.transparent,
                          ],
                        ),
                      ),
                    );
                  },
                ),
              ),

              Center(
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    // Logo + ripples
                    SizedBox(
                      width: 180,
                      height: 180,
                      child: Stack(
                        alignment: Alignment.center,
                        children: [
                          // Ripple rings
                          AnimatedBuilder(
                            animation: _rippleController,
                            builder: (_, __) {
                              return Stack(
                                alignment: Alignment.center,
                                children: [
                                  _RippleRing(
                                    progress: _ripple1Animation.value,
                                    maxRadius: 90,
                                    color: const Color(0xFF00C2FF),
                                  ),
                                  _RippleRing(
                                    progress: _ripple2Animation.value,
                                    maxRadius: 90,
                                    color: const Color(0xFF00C2FF),
                                  ),
                                  _RippleRing(
                                    progress: _ripple3Animation.value,
                                    maxRadius: 90,
                                    color: const Color(0xFF00C2FF),
                                  ),
                                ],
                              );
                            },
                          ),

                          // Logo icon container
                          AnimatedBuilder(
                            animation: Listenable.merge([
                              _logoController,
                              _pulseController,
                            ]),
                            builder: (_, __) {
                              return Transform.scale(
                                scale:
                                    _logoScaleAnimation.value *
                                    _pulseAnimation.value,
                                child: Opacity(
                                  opacity: _logoOpacityAnimation.value,
                                  child: Container(
                                    width: 90,
                                    height: 90,
                                    decoration: BoxDecoration(
                                      shape: BoxShape.circle,
                                      gradient: const LinearGradient(
                                        begin: Alignment.topLeft,
                                        end: Alignment.bottomRight,
                                        colors: [
                                          Color(0xFF00C2FF),
                                          Color(0xFF0077FF),
                                        ],
                                      ),
                                      boxShadow: [
                                        BoxShadow(
                                          color: const Color(
                                            0xFF00C2FF,
                                          ).withOpacity(0.5),
                                          blurRadius: 28,
                                          spreadRadius: 4,
                                        ),
                                      ],
                                    ),
                                    child: const Icon(
                                      Icons.location_on_rounded,
                                      color: Colors.white,
                                      size: 46,
                                    ),
                                  ),
                                ),
                              );
                            },
                          ),
                        ],
                      ),
                    ),

                    const SizedBox(height: 36),

                    // App name
                    AnimatedBuilder(
                      animation: _textController,
                      builder: (_, __) {
                        return SlideTransition(
                          position: _titleSlideAnimation,
                          child: FadeTransition(
                            opacity: _titleOpacityAnimation,
                            child: ShaderMask(
                              shaderCallback:
                                  (bounds) => const LinearGradient(
                                    colors: [
                                      Color(0xFFFFFFFF),
                                      Color(0xFF00C2FF),
                                    ],
                                  ).createShader(bounds),
                              child: const Text(
                                'TrackMate',
                                style: TextStyle(
                                  fontSize: 42,
                                  fontWeight: FontWeight.w800,
                                  color: Colors.white,
                                  letterSpacing: -0.5,
                                  height: 1.0,
                                ),
                              ),
                            ),
                          ),
                        );
                      },
                    ),

                    const SizedBox(height: 8),

                    // Subtitle
                    AnimatedBuilder(
                      animation: _textController,
                      builder: (_, __) {
                        return SlideTransition(
                          position: _subtitleSlideAnimation,
                          child: FadeTransition(
                            opacity: _subtitleOpacityAnimation,
                            child: Text(
                              'Live Location Sharing',
                              style: TextStyle(
                                fontSize: 15,
                                fontWeight: FontWeight.w500,
                                color: const Color(
                                  0xFF00C2FF,
                                ).withOpacity(0.85),
                                letterSpacing: 2.5,
                              ),
                            ),
                          ),
                        );
                      },
                    ),

                    const SizedBox(height: 20),

                    // Tagline
                    AnimatedBuilder(
                      animation: _textController,
                      builder: (_, __) {
                        return FadeTransition(
                          opacity: _taglineOpacityAnimation,
                          child: Text(
                            'Stay close to the ones you love',
                            style: TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w400,
                              color: Colors.white.withOpacity(0.38),
                              letterSpacing: 0.3,
                            ),
                          ),
                        );
                      },
                    ),
                  ],
                ),
              ),

              // Version label
              Positioned(
                bottom: 20,
                left: 0,
                right: 0,
                child: Center(
                  child: Text(
                    _versionLabel,
                    style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w400,
                      color: Colors.white.withOpacity(0.28),
                      letterSpacing: 0.5,
                    ),
                  ),
                ),
              ),

              // Bottom dots indicator
              Positioned(
                bottom: 52,
                left: 0,
                right: 0,
                child: AnimatedBuilder(
                  animation: _textController,
                  builder: (_, __) {
                    return FadeTransition(
                      opacity: _taglineOpacityAnimation,
                      child: Row(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: List.generate(3, (i) {
                          return AnimatedBuilder(
                            animation: _pulseController,
                            builder: (_, __) {
                              final active = i == 1;
                              return Container(
                                margin: const EdgeInsets.symmetric(
                                  horizontal: 4,
                                ),
                                width: active ? 24 : 6,
                                height: 6,
                                decoration: BoxDecoration(
                                  borderRadius: BorderRadius.circular(3),
                                  color:
                                      active
                                          ? const Color(0xFF00C2FF).withOpacity(
                                            0.5 +
                                                0.5 * _pulseAnimation.value -
                                                0.5,
                                          )
                                          : Colors.white.withOpacity(0.18),
                                ),
                              );
                            },
                          );
                        }),
                      ),
                    );
                  },
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// Ripple ring widget
class _RippleRing extends StatelessWidget {
  final double progress;
  final double maxRadius;
  final Color color;

  const _RippleRing({
    required this.progress,
    required this.maxRadius,
    required this.color,
  });

  @override
  Widget build(BuildContext context) {
    if (progress <= 0) return const SizedBox.shrink();
    return Container(
      width: maxRadius * 2 * progress,
      height: maxRadius * 2 * progress,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        border: Border.all(
          color: color.withOpacity((1.0 - progress) * 0.5),
          width: 1.5,
        ),
      ),
    );
  }
}

// Subtle map grid background painter
class _MapGridPainter extends CustomPainter {
  @override
  void paint(Canvas canvas, Size size) {
    final paint =
        Paint()
          ..color = const Color(0xFF00C2FF).withOpacity(0.04)
          ..strokeWidth = 1.0
          ..style = PaintingStyle.stroke;

    const spacing = 36.0;

    for (double x = 0; x < size.width; x += spacing) {
      canvas.drawLine(Offset(x, 0), Offset(x, size.height), paint);
    }
    for (double y = 0; y < size.height; y += spacing) {
      canvas.drawLine(Offset(0, y), Offset(size.width, y), paint);
    }

    // Diagonal accent lines (map-like feel)
    final accentPaint =
        Paint()
          ..color = const Color(0xFF00C2FF).withOpacity(0.025)
          ..strokeWidth = 1.0;

    for (double i = -size.height; i < size.width + size.height; i += 80) {
      canvas.drawLine(
        Offset(i, 0),
        Offset(i + size.height, size.height),
        accentPaint,
      );
    }

    // Corner decorative dots
    final dotPaint =
        Paint()
          ..color = const Color(0xFF00C2FF).withOpacity(0.15)
          ..style = PaintingStyle.fill;

    for (double x = spacing / 2; x < size.width; x += spacing) {
      for (double y = spacing / 2; y < size.height; y += spacing) {
        canvas.drawCircle(Offset(x, y), 1.2, dotPaint);
      }
    }
  }

  @override
  bool shouldRepaint(_MapGridPainter oldDelegate) => false;
}