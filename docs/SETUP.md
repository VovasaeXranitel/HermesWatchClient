# Setup

## Requirements

- Windows 10/11.
- Android Studio or Android SDK.
- Java 21.
- Wear OS watch paired for ADB debugging.
- Running Hermes Mobile/Public endpoint.

## Build

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

## Install

```powershell
.\scripts\install-hermes-watch.ps1
```

The install script finds the Wear OS device, installs the debug APK, and can pass
connection settings to the app.

## Connection Modes

### Public URL

Use a public HTTPS URL when the watch can resolve and reach it.

Example:

```text
https://mobile.example.com
```

### Local PC Hotspot Gateway

Use the local gateway when the watch is connected to the PC-hosted hotspot.

Default fallback:

```text
http://192.168.137.1:18764
```

The watch client can retry between public and local endpoints when connectivity
changes.
