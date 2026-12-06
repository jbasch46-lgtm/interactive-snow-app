$adb = 'C:\Users\jbasc\AppData\Local\Android\Sdk\platform-tools\adb.exe'
& $adb logcat -d -t 150 2>&1 | Select-String -Pattern 'nohrsc|Coil|okhttp|snowmap|HttpException|UnknownHost|Network' | Select-Object -Last 40
