@echo off
title Client
cd /d "%~dp0Client\trackmate"

echo [TrackMate] Starting Flutter client on Android ...
flutter run -d android
