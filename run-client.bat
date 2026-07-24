@echo off
title Client
cd /d "%~dp0Client\trackmate"

echo [TrackMate] Forwarding device port 80 to host ...
adb reverse tcp:80 tcp:80

echo [TrackMate] Starting Flutter client on Android ...
flutter run -d android
