# Rider App

Minimal starter Android application for testing the local Android APK build and repository release pipeline.

## Build APK Locally

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
For a release build (unsigned or signed if configured):

```powershell
.\gradlew.bat assembleRelease
```
