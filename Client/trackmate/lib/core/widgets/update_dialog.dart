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

        return Material(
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
                          onPressed: _openPlayStore,
                          child: const Text('Update'),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}
