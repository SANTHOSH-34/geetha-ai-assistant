@echo off
echo ========================================
echo    OpenAI API Key Configuration
echo ========================================
echo.
echo This script will help you configure your OpenAI API key.
echo.
echo Step 1: Get your API key from https://platform.openai.com/api-keys
echo Step 2: Copy your API key (it should start with 'sk-')
echo Step 3: Paste it below when prompted
echo.
set /p API_KEY="Enter your OpenAI API key: "

if "%API_KEY%"=="" (
    echo Error: No API key entered!
    pause
    exit /b 1
)

if not "%API_KEY:~0,3%"=="sk-" (
    echo Error: API key should start with 'sk-'
    echo Please check your API key format.
    pause
    exit /b 1
)

echo.
echo Updating local.properties file...
echo.

REM Create backup of current local.properties
if exist local.properties (
    copy local.properties local.properties.backup
    echo Created backup: local.properties.backup
)

REM Update the API key in local.properties
powershell -Command "(Get-Content local.properties) -replace 'OPENAI_API_KEY=.*', 'OPENAI_API_KEY=%API_KEY%' | Set-Content local.properties"

echo.
echo ✅ API key updated successfully!
echo.
echo Now rebuilding the app...
echo.

REM Clean and rebuild
call gradlew clean
call gradlew assembleRelease

echo.
echo ========================================
echo    Configuration Complete!
echo ========================================
echo.
echo Your API key has been configured and the app has been rebuilt.
echo You can now install the new APK and test the ChatGPT features.
echo.
echo APK location: app/build/outputs/apk/release/app-release.apk
echo.
pause
