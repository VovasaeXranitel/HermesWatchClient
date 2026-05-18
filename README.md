# Hermes Watch Client

Standalone Wear OS client for Hermes.

## What It Contains

- Native Wear OS app module: `app`
- Package: `local.hermes.wear`
- Voice/text prompts, sessions, and compact Hermes status UI
- Watch install helper scripts in `scripts`

## Build

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

To compile default connection values into a local debug build:

```powershell
$env:HERMES_DEFAULT_URL='https://mobile.example.com'
$env:HERMES_DEFAULT_TOKEN='...'
.\gradlew.bat :app:assembleDebug --console=plain
```

Do not commit real tokens.

## Install To Debug-Connected Watch

```powershell
.\scripts\install-hermes-watch.ps1
```

The watch client can use the public Hermes URL or the local PC hotspot gateway when the watch is connected to the PC-hosted network.
