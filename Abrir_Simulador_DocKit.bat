@echo off
setlocal
set "SDK=D:\Dev\android-sdk"
set "ADB=%SDK%\platform-tools\adb.exe"

"%ADB%" devices | findstr "emulator-5554" >nul
if errorlevel 1 (
  echo Abriendo el simulador de DocKit...
  start "" "%SDK%\emulator\emulator.exe" -avd unipdf_test -gpu auto -no-boot-anim
)

echo Esperando a que arranque Android...
"%ADB%" wait-for-device
set "BOOT="
:waitboot
for /f "tokens=*" %%b in ('"%ADB%" shell getprop sys.boot_completed 2^>nul') do set "BOOT=%%b"
if not "%BOOT%"=="1" (
  timeout /t 2 /nobreak >nul
  goto waitboot
)
"%ADB%" shell input keyevent 82 >nul 2>&1
"%ADB%" shell wm dismiss-keyguard >nul 2>&1
"%ADB%" shell svc power stayon true >nul 2>&1
"%ADB%" shell am start -n com.dockit.app/.MainActivity >nul 2>&1
exit
