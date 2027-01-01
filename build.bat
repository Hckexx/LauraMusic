@echo off
cd /d "%~dp0"
if exist local.properties goto build
if defined ANDROID_HOME goto build
set "SDK=%LOCALAPPDATA%\Android\Sdk"
echo sdk.dir=%SDK:\=/%> local.properties
:build
call gradlew.bat assembleDebug
pause
