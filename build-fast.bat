@echo off
echo ===== ULTRA-FAST DEBUG BUILD =====
echo Starting optimized build...

REM Clean if requested
if "%1"=="clean" (
    echo Cleaning project...
    call gradlew clean
)

REM Run ultra-fast debug build
echo Building debug APK with maximum optimizations...
call gradlew assembleDebug --parallel --max-workers=8 --build-cache --configuration-cache --no-daemon --quiet

if %ERRORLEVEL% EQU 0 (
    echo.
    echo ===== BUILD SUCCESSFUL =====
    echo Debug APK built successfully!
    echo Location: app\build\outputs\apk\debug\app-debug.apk
) else (
    echo.
    echo ===== BUILD FAILED =====
    echo Check the error messages above.
)

pause
