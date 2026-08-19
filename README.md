# Doraemon Terminal

A native BlackBerry OS 7.1 application that turns a BlackBerry Bold 9900 into a pocket terminal for a personal AI companion.

I still carry a Bold 9900 — physical QWERTY, optical trackpad, a keyboard-first workflow that modern touchscreens gave up on. I wanted a way to talk to my home AI assistant from it, so I built one from scratch: a real BlackBerry Java (CLDC) app, no emulation layer, no web wrapper, running native on 2011-era hardware and talking over the LAN to an AI agent on my Mac Mini.

<p align="center">
  <img src="docs/Doraemon_Terminal_Square_Logo_Master.png" width="140" alt="Doraemon Terminal icon" />
</p>

## What it does

- **Native chat terminal** on the physical device — no bubbles, no modern-phone chrome. Message rows in a CRT-green / cyan-blue palette, uppercase sender tags, right-aligned timestamps, a `>` input prompt.
- **Persistent history** — every message is written to on-device storage (RMS `RecordStore`) and restored with date headers the next time the app opens.
- **A Matrix-style falling-code screensaver** — starts on its own after a minute of idle, or on demand from the menu. Pure hand-rolled 2D graphics, no image assets, tuned to run comfortably on a single-core 2011 ARM chip.
- **Menu-key-driven interaction** — no on-screen buttons. Every action lives on the physical Menu key, plus single-key shortcuts (T/B/M/O/C) when navigating history, matching how BlackBerry's own OS7 apps actually behave rather than imitating a modern touch UI.
- **Talks to a real backend over HTTP** — JSON requests/responses to a local AI agent, with a hand-rolled JSON parser (BlackBerry OS7 has no bundled JSON library), UTF-16 surrogate-pair-aware Unicode handling so Hindi/Punjabi text and emoji degrade gracefully on a font that doesn't support them, and a request watchdog tuned for a backend that can take minutes to respond.
- **Settings screen** for endpoint configuration, a masked API key field, and a live connection test — all native BlackBerry list/dropdown/password components, no custom widgets pretending to be something else.

## Why it's interesting

Most "retro phone" projects are toys — a Hello World, a port of an existing web app. This one is a full application built directly against `net.rim.device.api.ui`: hand-tuned trackpad navigation, manual text wrapping and layout math (BlackBerry's `Field` API gives you a canvas, not a layout engine), a font-availability fallback chain for a device whose exact firmware capabilities I couldn't assume in advance, and careful attention to what OS7's actual first-party apps look like rather than skinning a modern chat app onto old hardware.

The whole thing runs in well under the memory and CPU budget of a phone with a fraction of a modern smartphone's resources.

## Tech

- **Language:** Java (CLDC 1.1 subset — no generics, no lambdas, no `java.util.concurrent`)
- **UI:** `net.rim.device.api.ui.*` — hand-drawn `Field` subclasses, no third-party UI library
- **Networking:** `javax.microedition.io.HttpConnection` (BlackBerry OS7 predates `java.net`)
- **Persistence:** `javax.microedition.rms.RecordStore`
- **JSON:** hand-rolled parser/serializer (`SimpleJson.java`) — no external dependency
- **Target:** BlackBerry Bold 9900, OS 7.1, BlackBerry JDE component pack 7.1.0

## Project layout

```
src/com/doraemon/terminal/
  DoraemonApp.java          entry point
  ui/
    TerminalScreen.java      chat screen, header, input, shortcuts
    SettingsScreen.java      connection + preferences
    MatrixRainScreen.java    idle screensaver
  net/
    DoraemonClient.java      HTTP client
  json/
    SimpleJson.java          request/response JSON
  settings/
    DoraemonSettings.java    config model
    SettingsStore.java       persisted settings
    HistoryStore.java        persisted chat history
  util/
    TextCompat.java          Unicode/emoji display fallback
res/                         app icon + avatar assets
```

## Building it

You'll need Eclipse with the BlackBerry Java Plugin and the 7.1.0 component pack (RIM's SDK tooling, long since discontinued but still findable through preservation archives). Import this project, let the `BlackBerry JRE 7.1.0` library resolve, and build — it compiles clean with the shipped `.project`/`.classpath`. Deploy over USB with the BlackBerry Desktop Software's `JavaLoader`, or run it in the BlackBerry Bold 9900 simulator.

## Status

Actively used on my own device, daily. Voice input is scaffolded in the UI but not yet wired to a transcription backend — that's the next piece.

---

Built by [Allen Dior](https://github.com/Allendior).
