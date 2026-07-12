import 'package:flutter/material.dart';
import 'package:url_launcher/url_launcher.dart';

import '../constants/api_constants.dart';
import '../services/update_checker.dart';

Future<void> _openPlayStore() async {
  final marketUri = Uri.parse(
    'market://details?id=${ApiConstants.playStorePackageName}',
  );
  final webUri = Uri.parse(
    'https://play.google.com/store/apps/details?id=${ApiConstants.playStorePackageName}',
  );
  if (!await launchUrl(marketUri, mode: LaunchMode.externalApplication)) {
    await launchUrl(webUri, mode: LaunchMode.externalApplication);
  }
}

/// Full-screen overlay rendered as a Stack sibling of the routed content
/// (via MaterialApp.router's `builder`), not as a pushed Route. This avoids
/// GoRouter's declarative page-stack reconciliation popping the prompt
/// before the user ever sees it (see update_checker.dart for the root
/// cause). `Dialog` is a plain widget and doesn't require a Navigator, so
/// it renders fine here.
class UpdateOverlay extends StatelessWidget {
  /// Both severities are interaction-gated: the overlay stays up — blocking
  /// the screen underneath, whatever phase is currently showing — until the
  /// user taps a button. Minor updates resolve on either "Later" or "Update"
  /// (opening the store doesn't itself dismiss the prompt, but tapping
  /// "Update" counts as the user's choice, so it dismisses too). Major
  /// (forced) updates have no "Later" and "Update" never dismisses — there
  /// is no way past this screen without actually updating.
  const UpdateOverlay({super.key});

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<UpdateSeverity?>(
      valueListenable: updateSeverityNotifier,
      builder: (context, severity, _) {
        if (severity == null || severity == UpdateSeverity.none) {
          return const SizedBox.shrink();
        }

        final forced = severity == UpdateSeverity.major;

        return Positioned.fill(
          child: Material(
            color: Colors.black54,
            child: Center(
              child: Dialog(
                child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      const Text(
                        'Update available',
                        style: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      const SizedBox(height: 16),
                      Text(
                        forced
                            ? 'A required update is available. Please update TrackMate to continue.'
                            : 'A new version of TrackMate is available.',
                      ),
                      const SizedBox(height: 24),
                      Row(
                        mainAxisAlignment: MainAxisAlignment.end,
                        children: [
                          if (!forced)
                            TextButton(
                              onPressed: () =>
                                  updateSeverityNotifier.value = null,
                              child: const Text('Later'),
                            ),
                          TextButton(
                            onPressed: () async {
                              await _openPlayStore();
                              // Forced updates never dismiss — Update is the
                              // only button and there's no way past this
                              // screen without actually updating. Minor
                              // updates treat tapping Update as the user's
                              // choice, same as Later.
                              if (!forced) {
                                updateSeverityNotifier.value = null;
                              }
                            },
                            child: const Text('Update'),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}
