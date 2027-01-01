@echo off
cd /d "%~dp0"

rem Gradle 8.9 cannot run on Java 25, so build with JDK 21.
set "JDK21="
for /d %%D in ("%JAVA_HOME%" "%ProgramFiles%\Java\jdk-21*" "%ProgramFiles%\Eclipse Adoptium\jdk-21*" "%ProgramFiles%\Microsoft\jdk-21*" "%ProgramFiles%\Android\Android Studio\jbr") do if not defined JDK21 if exist "%%~D\release" findstr /r /c:"^JAVA_VERSION=.21\." "%%~D\release" >nul && set "JDK21=%%~D"
if not defined JDK21 (
    echo JDK 21 not found. Install it with:
    echo     winget install EclipseAdoptium.Temurin.21.JDK
    pause
    exit /b 1
)
set "JAVA_HOME=%JDK21%"
echo Using JDK: %JAVA_HOME%

if exist local.properties goto build
if defined ANDROID_HOME goto build
set "SDK=%LOCALAPPDATA%\Android\Sdk"
echo sdk.dir=%SDK:\=/%> local.properties
:build
if "%~1"=="" (call gradlew.bat assembleDebug) else (call gradlew.bat %*)
pause
