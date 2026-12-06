$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
Start-Sleep -Seconds 4
& $adb shell screencap -p /sdcard/screenshot.png
& $adb pull /sdcard/screenshot.png (Join-Path $PSScriptRoot 'screenshot.png')
Write-Host "Screenshot saved to: $PSScriptRoot\screenshot.png"
