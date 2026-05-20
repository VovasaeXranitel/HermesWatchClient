# Architecture

## App

The watch app is a native Wear OS application with a single app module:

```text
app/
```

Main package:

```text
local.hermes.wear
```

Core responsibilities:

- Store Hermes URL, token, and model locally.
- Send short chat requests to `/v1/chat/completions`.
- Load recent sessions through `/mobile/sessions`.
- Check Hermes status through `/mobile/status`.
- Provide a compact voice/text UI for a round watch display.

## Server Expectations

The configured Hermes endpoint should expose:

```text
/mobile/status
/mobile/sessions
/v1/chat/completions
```

## Connection Strategy

The watch client supports:

- Public HTTPS root, configured by the user or install script.
- Local PC hotspot root, currently `http://192.168.137.1:18764`.

Requests use the configured root first and retry the alternate root after network
errors.

## UX Principle

The watch client should stay small and action-oriented. Anything requiring dense
reading or long interaction belongs in the phone or desktop client.
