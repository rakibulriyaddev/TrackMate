import 'package:flutter/material.dart';

import '../services/update_checker.dart';
import '../services/update_downloader.dart';

/// Full-screen overlay rendered as a Stack sibling of the routed content
/// (via MaterialApp.router's `builder`), not as a pushed Route. This avoids
/// GoRouter's declarative page-stack reconciliation popping the prompt
/// before the user ever sees it (see update_checker.dart for the root
/// cause). `Dialog` is a plain widget and doesn't require a Navigator, so
/// it renders fine here.
class UpdateOverlay extends StatelessWidget {
  /// Both severities are interaction-gated: the overlay stays up — blocking
  /// the screen underneath, whatever phase is currently showing — until the
  /// user taps a button. Minor updates resolve on "Later", or once the
  /// download finishes and the system installer has been handed the APK.
  /// Major (forced) updates have no "Later" and never dismiss on their own —
  /// there is no way past this screen without actually installing.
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
                  child: ValueListenableBuilder<UpdateDownloadState>(
                    valueListenable: updateDownloadNotifier,
                    builder: (context, download, _) {
                      final downloading =
                          download.status == DownloadStatus.downloading;
                      final exhausted =
                          download.status == DownloadStatus.error &&
                          download.attempts >= maxDownloadRetries;

                      return Column(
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
                          if (downloading) ...[
                            const SizedBox(height: 20),
                            LinearProgressIndicator(
                              value:
                                  download.progress > 0
                                      ? download.progress
                                      : null,
                            ),
                            const SizedBox(height: 8),
                            Text(
                              '${(download.progress * 100).toStringAsFixed(0)}%',
                              style: const TextStyle(fontSize: 12),
                            ),
                          ],
                          if (download.status == DownloadStatus.error) ...[
                            const SizedBox(height: 12),
                            Text(
                              exhausted
                                  ? 'Download failed after $maxDownloadRetries attempts. Please check your connection and restart the app.'
                                  : 'Download failed. Please try again.',
                              style: const TextStyle(
                                color: Colors.red,
                                fontSize: 13,
                              ),
                            ),
                          ],
                          const SizedBox(height: 24),
                          Row(
                            mainAxisAlignment: MainAxisAlignment.end,
                            children: [
                              if (!forced && !downloading)
                                TextButton(
                                  onPressed:
                                      () =>
                                          updateSeverityNotifier.value = null,
                                  child: const Text('Later'),
                                ),
                              if (!exhausted)
                                TextButton(
                                  onPressed:
                                      downloading
                                          ? null
                                          : () async {
                                            await downloadAndInstallUpdate();
                                            // Forced updates never dismiss —
                                            // there's no way past this screen
                                            // without actually installing.
                                            // Minor updates dismiss once the
                                            // APK has been handed to the
                                            // system installer.
                                            if (!forced &&
                                                updateDownloadNotifier
                                                        .value
                                                        .status ==
                                                    DownloadStatus.done) {
                                              updateSeverityNotifier.value =
                                                  null;
                                            }
                                          },
                                  child: Text(
                                    downloading
                                        ? 'Downloading…'
                                        : download.status ==
                                            DownloadStatus.error
                                        ? 'Retry'
                                        : 'Update',
                                  ),
                                ),
                            ],
                          ),
                        ],
                      );
                    },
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
