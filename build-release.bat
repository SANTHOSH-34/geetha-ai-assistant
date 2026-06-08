@echo off
echo ===== BUILDING GEETHA34 RELEASE APK =====
echo Using Gradle 7.5.1 + AGP 7.3.1 (stable versions)
echo.

REM Clean the project first
echo Cleaning project...
call gradlew clean
if %errorlevel% neq 0 (
    echo Clean failed!
    pause
    exit /b 1
)

REM Build release APK
echo Building release APK...
call gradlew assembleRelease
if %errorlevel% neq 0 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo ===== BUILD COMPLETED SUCCESSFULLY =====
echo APK location: app\build\outputs\apk\release\app-release.apk
echo APK size: 
dir app\build\outputs\apk\release\app-release.apk | find "app-release.apk"
echo.
echo The APK is ready for deployment!
pause
