$adb = 'C:\Users\jbasc\AppData\Local\Android\Sdk\platform-tools\adb.exe'
Start-Sleep -Seconds 4
& $adb shell screencap -p /sdcard/screenshot.png
& $adb pull /sdcard/screenshot.png 'C:\Users\jbasc\Interactive Snow App\screenshot.png'
Write-Host "Screenshot saved to: C:\Users\jbasc\Interactive Snow App\screenshot.png"
