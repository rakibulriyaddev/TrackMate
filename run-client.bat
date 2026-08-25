@echo off
title Client
cd /d "%~dp0Client\android-native"

echo [TrackMate] Forwarding device port 8080 to host port 80 ...
adb reverse tcp:8080 tcp:80

echo [TrackMate] Building and installing native client on Android ...
call gradlew.bat installDebug
adb shell am start -n com.trackmate.app/.MainActivity
