import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';
import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';

import '../constants/api_constants.dart';
import 'update_checker.dart';

enum DownloadStatus { idle, downloading, installing, done, error }

/// After this many failed attempts, the update dialog stops offering Retry.
const int maxDownloadRetries = 3;

class UpdateDownloadState {
  final DownloadStatus status;
  final double progress;
  final int attempts;

  const UpdateDownloadState({
    required this.status,
    this.progress = 0,
    this.attempts = 0,
  });
}

/// Drives the update dialog's progress UI — download happens in-app so the
/// user never leaves the current screen to install the update.
final updateDownloadNotifier = ValueNotifier<UpdateDownloadState>(
  const UpdateDownloadState(status: DownloadStatus.idle),
);

final _dio = Dio();

Future<void> downloadAndInstallUpdate() async {
  final priorAttempts = updateDownloadNotifier.value.attempts;
  if (updateDownloadNotifier.value.status == DownloadStatus.downloading) {
    return;
  }
  final latestVersion = updateLatestVersionNotifier.value;
  if (latestVersion == null) {
    updateDownloadNotifier.value = UpdateDownloadState(
      status: DownloadStatus.error,
      attempts: priorAttempts + 1,
    );
    return;
  }
  updateDownloadNotifier.value = UpdateDownloadState(
    status: DownloadStatus.downloading,
    attempts: priorAttempts,
  );
  try {
    final dir = await getTemporaryDirectory();
    final path = '${dir.path}/trackmate-update.apk';
    await _dio.download(
      ApiConstants.apkDownloadUrlForVersion(latestVersion),
      path,
      onReceiveProgress: (received, total) {
        if (total <= 0) return;
        updateDownloadNotifier.value = UpdateDownloadState(
          status: DownloadStatus.downloading,
          progress: received / total,
        );
      },
    );
    updateDownloadNotifier.value = const UpdateDownloadState(
      status: DownloadStatus.installing,
      progress: 1,
    );
    // Hands off to the system package installer — this is the one point
    // where Android requires leaving the app (no in-app APK install API).
    // OpenFilex.open() fails silently on its own (no exception) when there's
    // no install-unknown-apps permission, no handler, etc., so its result
    // must be checked or a failed handoff looks identical to a successful one.
    final result = await OpenFilex.open(path);
    if (result.type != ResultType.done) {
      throw Exception('OpenFilex failed: ${result.type} ${result.message}');
    }
    updateDownloadNotifier.value = const UpdateDownloadState(
      status: DownloadStatus.done,
      progress: 1,
    );
  } catch (_) {
    updateDownloadNotifier.value = UpdateDownloadState(
      status: DownloadStatus.error,
      attempts: priorAttempts + 1,
    );
  }
}
