@echo off
echo ========================================
echo    API Key Status Check
echo ========================================
echo.

if not exist local.properties (
    echo ❌ local.properties file not found!
    pause
    exit /b 1
)

echo Checking local.properties file...
echo.

findstr "OPENAI_API_KEY" local.properties

echo.
echo ========================================
echo    Current Status
echo ========================================
echo.

for /f "tokens=2 delims==" %%i in ('findstr "OPENAI_API_KEY" local.properties') do set CURRENT_KEY=%%i

if "%CURRENT_KEY%"=="your_openai_api_key_here" (
    echo ❌ API key not configured
    echo Please run configure_api_key.bat to set up your API key
) else if "%CURRENT_KEY:~0,3%"=="sk-" (
    echo ✅ API key is configured
    echo Key starts with: %CURRENT_KEY:~0,10%...
) else (
    echo ⚠️ API key format may be invalid
    echo Current value: %CURRENT_KEY%
)

echo.
echo ========================================
echo    Next Steps
echo ========================================
echo.
if "%CURRENT_KEY%"=="your_openai_api_key_here" (
    echo 1. Run configure_api_key.bat to set your API key
    echo 2. Or manually edit local.properties file
    echo 3. Rebuild the app after setting the key
) else (
    echo 1. API key appears to be configured
    echo 2. Rebuild the app: gradlew clean assembleRelease
    echo 3. Install the new APK and test
)

echo.
pause
