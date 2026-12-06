$adb = 'C:\Users\jbasc\AppData\Local\Android\Sdk\platform-tools\adb.exe'
# Clear logcat and get fresh output after a moment
& $adb logcat -c
Start-Sleep -Seconds 3
& $adb logcat -d 2>&1 | Select-String -Pattern 'nohrsc|OkHttp|coil|HttpFetch|snow|404|500|error|Error|exception|Exception' -CaseSensitive:$false | Select-Object -Last 50
