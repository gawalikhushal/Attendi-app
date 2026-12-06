@echo off
setlocal

set ADB="C:\Users\gawal\AppData\Local\Android\Sdk\platform-tools\adb.exe"
set APK="app\build\outputs\apk\debug\app-debug.apk"

if not exist %ADB% (
    echo [ERROR] ADB not found at %ADB%
    pause
    exit /b 1
)

if not exist %APK% (
    echo [INFO] APK not found. Building APK now...
    call .\gradlew.bat assembleDebug
)

echo [INFO] Checking for connected devices...
%ADB% devices

echo.
echo [INFO] Installing Attendi App to connected device...
%ADB% install -r %APK%

if %ERRORLEVEL% EQU 0 (
    echo.
    echo [SUCCESS] Attendi App installed successfully!
    echo [INFO] Launching app...
    %ADB% shell monkey -p com.attendi.app -c android.intent.category.LAUNCHER 1
) else (
    echo.
    echo [ERROR] Installation failed.
    echo Please make sure your phone has USB Debugging enabled, or start an emulator.
)

pause
