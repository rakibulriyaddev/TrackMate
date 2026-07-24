@echo off
title Api
cd /d "%~dp0Api"

echo [TrackMate] Restoring NuGet packages...
dotnet restore TrackMate.slnx
if %errorlevel% neq 0 (
    echo [ERROR] Restore failed.
    pause
    exit /b %errorlevel%
)

echo [TrackMate] Building solution (Api + Application + Domain + Infrastructure)...
dotnet build TrackMate.slnx --no-restore
if %errorlevel% neq 0 (
    echo [ERROR] Build failed.
    pause
    exit /b %errorlevel%
)

echo [TrackMate] Starting TrackMate.Api on http://localhost:5001 (behind local nginx on :80 - see env-setup-local skill) ...
dotnet run --project TrackMate.Api\TrackMate.Api.csproj --no-build --launch-profile http
