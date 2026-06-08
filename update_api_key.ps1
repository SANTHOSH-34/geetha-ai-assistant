Write-Host "========================================" -ForegroundColor Cyan
Write-Host "    OpenAI API Key Configuration" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

Write-Host "Current API key in local.properties:" -ForegroundColor Yellow
Get-Content local.properties | Select-String "OPENAI_API_KEY"

Write-Host ""
Write-Host "To configure your API key:" -ForegroundColor Green
Write-Host "1. Get your API key from: https://platform.openai.com/api-keys" -ForegroundColor White
Write-Host "2. Copy your API key (it should start with 'sk-')" -ForegroundColor White
Write-Host "3. Run this command with your key:" -ForegroundColor White
Write-Host ""
Write-Host "   .\update_api_key.ps1 -ApiKey 'sk-your_actual_key_here'" -ForegroundColor Cyan
Write-Host ""

# Check if API key parameter was provided
if ($args.Count -eq 0) {
    Write-Host "No API key provided. Please run with your API key as parameter." -ForegroundColor Red
    Write-Host "Example: .\update_api_key.ps1 -ApiKey 'sk-your_actual_key_here'" -ForegroundColor Yellow
    exit 1
}

$apiKey = $args[0]

# Validate API key format
if (-not $apiKey.StartsWith("sk-")) {
    Write-Host "Error: API key should start with 'sk-'" -ForegroundColor Red
    Write-Host "Please check your API key format." -ForegroundColor Yellow
    exit 1
}

Write-Host "Updating local.properties with your API key..." -ForegroundColor Green

# Create backup
Copy-Item local.properties local.properties.backup
Write-Host "Created backup: local.properties.backup" -ForegroundColor Gray

# Update the API key
$content = Get-Content local.properties
$content = $content -replace 'OPENAI_API_KEY=.*', "OPENAI_API_KEY=$apiKey"
$content | Set-Content local.properties

Write-Host ""
Write-Host "✅ API key updated successfully!" -ForegroundColor Green
Write-Host ""

Write-Host "Now rebuilding the app..." -ForegroundColor Yellow
./gradlew clean
./gradlew assembleRelease

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "    Configuration Complete!" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "Your API key has been configured and the app has been rebuilt." -ForegroundColor Green
Write-Host "You can now install the new APK and test the ChatGPT features." -ForegroundColor Green
Write-Host ""
Write-Host "APK location: app/build/outputs/apk/release/app-release.apk" -ForegroundColor Cyan
Write-Host ""
