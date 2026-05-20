# Contributing

This is a private project. Keep changes small, reviewable, and focused.

## Local Checks

Run before pushing:

```powershell
.\gradlew.bat :app:assembleDebug --console=plain
```

## Rules

- Do not commit secrets, tokens, or signing keys.
- Keep runtime configuration in Wear OS settings, environment variables, or local ignored files.
- Prefer focused commits with clear messages.
- Update docs when changing install, release, or connection behavior.
- Keep watch-specific code in this repository. Phone code lives in `HermesPhoneClient`.

## Pull Requests

Use the PR template and include:

- What changed.
- Why it changed.
- How it was tested.
- Any user-visible behavior changes.
