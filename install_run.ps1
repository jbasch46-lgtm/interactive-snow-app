$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME = 'C:\Users\jbasc\AppData\Local\Android\Sdk'
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
$apk = 'C:\Users\jbasc\Interactive Snow App\SnowMapApp\app\build\outputs\apk\debug\app-debug.apk'

Write-Host "Installing APK..."
& $adb install -r $apk 2>&1

Write-Host "Launching app..."
& $adb shell am start -n "com.example.snowmap/.MainActivity" 2>&1
Write-Host "Done."
