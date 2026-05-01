@echo off
title Client
cd /d "%~dp0Client\trackmate"

echo [TrackMate] Starting Flutter client on http://localhost:3000 ...
flutter run -d chrome --web-port=3000
