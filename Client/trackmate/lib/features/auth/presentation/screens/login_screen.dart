import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../providers/auth_provider.dart';
import '../widgets/google_sign_in_button.dart';
import '../../auth_routes.dart';

class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen>
    with TickerProviderStateMixin {
  late AnimationController _animController;
  late Animation<double> _fadeAnim;
  late Animation<Offset> _slideAnim;
  late AnimationController _pulseController;

  @override
  void initState() {
    super.initState();
    _animController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 700),
    );
    _fadeAnim = CurvedAnimation(parent: _animController, curve: Curves.easeOut);
    _slideAnim = Tween<Offset>(
      begin: const Offset(0, 0.06),
      end: Offset.zero,
    ).animate(CurvedAnimation(parent: _animController, curve: Curves.easeOut));
    _animController.forward();

    _pulseController = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2800),
    )..repeat();
  }

  @override
  void dispose() {
    _animController.dispose();
    _pulseController.dispose();
    super.dispose();
  }

  Future<void> _handleGoogleSignIn() async {
    await ref
        .read(authStateProvider.notifier)
        .signInWithOAuth(googleSignInProviderInstance);
    if (mounted) {
      final state = ref.read(authStateProvider);
      if (state.hasValue && state.value != null) {
        context.go(AuthRoutes.home);
      } else if (state.hasError) {
        debugPrint('[GoogleSignIn] error: ${state.error}');
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Sign-in failed. Please try again.')),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final authState = ref.watch(authStateProvider);
    final isLoading = authState.isLoading;

    return Scaffold(
      backgroundColor: const Color(0xFFF7F8FC),
      body: SafeArea(
        child: FadeTransition(
          opacity: _fadeAnim,
          child: SlideTransition(
            position: _slideAnim,
            child: Column(
              children: [
                Expanded(child: _buildTop()),
                _buildSheet(isLoading),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildTop() {
    return Align(
      alignment: const Alignment(0, -0.5),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const Text(
            'TrackMate',
            style: TextStyle(
              fontSize: 22,
              fontWeight: FontWeight.w800,
              color: Color(0xFF0A1628),
              letterSpacing: -0.3,
            ),
          ),
          const SizedBox(height: 40),
          _buildRadarPin(),
        ],
      ),
    );
  }

  Widget _buildRadarPin() {
    return SizedBox(
      width: 120,
      height: 120,
      child: AnimatedBuilder(
        animation: _pulseController,
        builder: (context, child) {
          return Stack(
            alignment: Alignment.center,
            children: [
              _buildRing(0),
              _buildRing(1),
              _buildRing(2),
              child!,
            ],
          );
        },
        child: const Icon(
          Icons.location_on_rounded,
          size: 54,
          color: Color(0xFF0A1628),
        ),
      ),
    );
  }

  Widget _buildRing(int index) {
    final t = (_pulseController.value + index / 3) % 1.0;
    final eased = Curves.easeOut.transform(t);
    final scale = 0.55 + eased * (1.7 - 0.55);
    final opacity = ((1 - eased) * 0.55).clamp(0.0, 1.0);
    return Opacity(
      opacity: opacity,
      child: Transform.scale(
        scale: scale,
        child: Container(
          width: 120,
          height: 120,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(color: const Color(0xFF2C4A8F), width: 1.5),
          ),
        ),
      ),
    );
  }

  Widget _buildSheet(bool isLoading) {
    return Container(
      width: double.infinity,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: const BorderRadius.only(
          topLeft: Radius.circular(24),
          topRight: Radius.circular(24),
        ),
        boxShadow: [
          BoxShadow(
            color: const Color(0xFF0A1628).withValues(alpha: 0.08),
            blurRadius: 24,
            offset: const Offset(0, -8),
          ),
        ],
      ),
      padding: const EdgeInsets.fromLTRB(24, 14, 24, 28),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 34,
            height: 4,
            decoration: BoxDecoration(
              color: Colors.grey.shade300,
              borderRadius: BorderRadius.circular(99),
            ),
          ),
          const SizedBox(height: 18),
          Text(
            'Sign in to your account',
            style: TextStyle(
              fontSize: 14,
              color: Colors.grey.shade500,
              fontWeight: FontWeight.w400,
              letterSpacing: 0.1,
            ),
          ),
          const SizedBox(height: 18),
          GoogleSignInButton(
            isLoading: isLoading,
            onPressed: _handleGoogleSignIn,
          ),
        ],
      ),
    );
  }
}

