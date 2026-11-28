@echo off
REM ==============================================================================
REM PrivateCall Android APK Build Script
REM ==============================================================================
setlocal

echo [PrivateCall] Preparing to assemble debug APK...
cd /d "%~dp0"

REM 1. Check for Java
where javac >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [ERROR] Java Development Kit (JDK 17+) was not found in your system PATH.
    echo Please install JDK 17 (e.g. Eclipse Temurin or Android Studio JDK) and set JAVA_HOME.
    pause
    exit /b 1
)

REM 2. Check for Android SDK
if "%ANDROID_HOME%"=="" if "%ANDROID_SDK_ROOT%"=="" (
    echo [WARNING] ANDROID_HOME or ANDROID_SDK_ROOT is not set.
    echo Defaulting to standard Android Studio location: %LOCALAPPDATA%\Android\Sdk
    set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
)

REM 3. Run Gradle assembleDebug
echo [PrivateCall] Running Gradle build...
call gradlew.bat assembleDebug

if %ERRORLEVEL% equ 0 (
    echo [SUCCESS] PrivateCall APK assembled successfully!
    echo Location: %~dp0android\app\build\outputs\apk\debug\app-debug.apk
) else (
    echo [ERROR] Build failed. Please check the Gradle logs above.
)

pause
