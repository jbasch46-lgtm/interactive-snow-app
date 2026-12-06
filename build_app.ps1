$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;" + $env:PATH
Set-Location (Join-Path $PSScriptRoot 'SnowMapApp')
Write-Host "Building SnowMapApp..."
& ".\gradlew.bat" assembleDebug 2>&1
Write-Host "Exit code: $LASTEXITCODE"
