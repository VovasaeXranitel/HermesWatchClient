# Release

## Debug APK

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Distribution

For now, install through ADB:

```powershell
.\scripts\install-hermes-watch.ps1
```

If a signed release flow is needed, add a dedicated watch release script and keep
the signing key outside Git.

## Versioning

Version fields live in:

```text
app/build.gradle.kts
```

Update both `versionCode` and `versionName` before a release.
