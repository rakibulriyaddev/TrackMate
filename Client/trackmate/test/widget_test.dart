// Basic Flutter widget test for TrackMate app.

import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/app.dart';
import 'package:trackmate/features/auth/presentation/widgets/google_sign_in_button.dart';

void main() {
  testWidgets('App shows login screen', (WidgetTester tester) async {
    await tester.pumpWidget(
      const ProviderScope(
        child: App(),
      ),
    );

    // LoginScreen has an infinitely-repeating pulse animation, so
    // pumpAndSettle() never terminates — pump a bounded number of frames
    // past the 700ms entrance animation instead.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 800));

    expect(find.text('TrackMate'), findsOneWidget);
    expect(find.text('Sign in to your account'), findsOneWidget);
    // Not asserting the button's inner "Continue with Google" text: it's
    // conditional on authStateProvider's async build() (reads secure storage)
    // resolving, which isn't mocked here — assert the button itself instead.
    expect(find.byType(GoogleSignInButton), findsOneWidget);
  });
}
