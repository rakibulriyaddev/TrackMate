@echo off
title Client
cd /d "%~dp0Client\trackmate"

echo [TrackMate] Forwarding device port 7000 to host ...
adb reverse tcp:7000 tcp:7000

echo [TrackMate] Starting Flutter client on Android ...
flutter run -d android
