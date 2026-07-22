import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';
import 'package:open_filex/open_filex.dart';
import 'package:path_provider/path_provider.dart';

import '../constants/api_constants.dart';

enum DownloadStatus { idle, downloading, done, error }

class UpdateDownloadState {
  final DownloadStatus status;
  final double progress;

  const UpdateDownloadState({required this.status, this.progress = 0});
}

/// Drives the update dialog's progress UI — download happens in-app so the
/// user never leaves the current screen to install the update.
final updateDownloadNotifier = ValueNotifier<UpdateDownloadState>(
  const UpdateDownloadState(status: DownloadStatus.idle),
);

final _dio = Dio();

Future<void> downloadAndInstallUpdate() async {
  if (updateDownloadNotifier.value.status == DownloadStatus.downloading) {
    return;
  }
  updateDownloadNotifier.value = const UpdateDownloadState(
    status: DownloadStatus.downloading,
  );
  try {
    final dir = await getTemporaryDirectory();
    final path = '${dir.path}/trackmate-update.apk';
    await _dio.download(
      ApiConstants.apkDownloadUrl,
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
      status: DownloadStatus.done,
      progress: 1,
    );
    // Hands off to the system package installer — this is the one point
    // where Android requires leaving the app (no in-app APK install API).
    await OpenFilex.open(path);
  } catch (_) {
    updateDownloadNotifier.value = const UpdateDownloadState(
      status: DownloadStatus.error,
    );
  }
}
