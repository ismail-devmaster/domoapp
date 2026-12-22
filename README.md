# Domolux Smart Panel

Dedicated, ultra-lightweight, kiosk-ready Android application for displaying and operating the live **Domolux** Home Assistant interface on wall-mounted Android tablets.

> **Frontend Deployment Strategy**: This repository contained no pre-existing Domolux HTML/CSS/JS source files. Rather than inventing mock dashboards or duplicating assets inside the APK, Domolux Smart Panel connects directly to your real Home Assistant instance and loads the hosted Domolux frontend from its `/local/` endpoint (default: `/local/domolux/index.html`). This keeps frontend updates completely independent from APK updates and preserves the exact same origin for the Home Assistant WebSocket API.

## Key Features

- **Single Long-Lived Hardware-Accelerated WebView** — preserves DOM and WebSocket state across lifecycle transitions without unnecessary reloads.
- **Local-First Home Assistant Connectivity** — automatically prefers your private LAN endpoint and fails over cleanly to your HTTPS external tunnel with anti-flapping cooldowns and exponential backoff.
- **Android Keystore Encrypted Storage** — encrypts Home Assistant endpoints, optional Long-Lived Access Token, and PBKDF2-HMAC-SHA256 admin PIN hashes with per-record random IVs. Backups and cloud extraction are disabled.
- **Strict WebView Security** — allowlists only configured Home Assistant origins, restricts cleartext HTTP strictly to private LAN/mDNS Local endpoints, rejects all TLS/SSL certificate errors, disables file/content access, disables WebView debugging in release builds, and exposes a minimal non-sensitive JS bridge (`window.DomoluxPanel`).
- **Native Wall-Tablet Kiosk Mode** — immersive sticky fullscreen, keep-screen-awake, brightness slider, event-driven idle dimming, orientation locking, optional launch-on-boot, Lock Task Mode support, and a hidden 5-tap top-right corner trigger for PIN-protected administrator settings.
- **Branded Native Fallbacks** — zero empty white screens: smooth obsidian splash/loading screen, offline/unreachable recovery, authentication error screen, and WebView renderer crash recovery.

## Requirements

- Android 7.0 (API 24) or higher (tested against SDK 36/37 build tooling).
- Recommended tablets: Samsung Galaxy Tab A9+ (SM-X210), TPA10-M2E, and compatible wall-mounted panels.
- Java 11+ / Android Studio (or Gradle CLI via `./gradlew`).
- A live Home Assistant instance serving the Domolux frontend under `/config/www/domolux/index.html` (accessible as `/local/domolux/index.html`).

## Building the APK

```bash
# Build debug APK (development & testing)
./gradlew :app:assembleDebug

# Run local JVM + Robolectric unit tests
./gradlew :app:testDebugUnitTest
```

Output APK locations:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: configure `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables, then run `./gradlew :app:assembleRelease`.

## First-Run Installer Setup

1. Install and launch **Domolux Smart Panel**.
2. Enter your **Local Home Assistant URL** (e.g., `http://192.168.1.50:8123` or `http://homeassistant.local:8123`).
3. Optionally enter your **External Home Assistant URL** (HTTPS only, e.g., `https://home.yourdomain.com`).
4. Verify the **Domolux Frontend Path** (defaults to `/local/domolux/index.html`).
5. Optionally paste a Home Assistant **Long-Lived Access Token** (encrypted in Android Keystore and delivered strictly to the verified main-frame HA origin via a `domolux:native-auth` CustomEvent).
6. Choose a **4–8 digit Administrator PIN** and tap **Test Connection** to verify real HTTP reachability and latency.
7. Tap **Save & Launch Panel**.

## Accessing Administrator Settings

While viewing the live Domolux panel, **tap the top-right corner 5 times within 3 seconds** to open the PIN gate. From there you can update endpoints, test connectivity, adjust brightness/idle dim/orientation/boot/kiosk options, clear cache or tokens, view diagnostics, or exit the panel.

## Optional Frontend Bridge (`window.DomoluxPanel`)

Your hosted Domolux HTML/JS can optionally integrate with the native shell using these strictly scoped, non-sensitive APIs:
- `window.DomoluxPanel.getPanelInfo()` → returns JSON `{ app, version, platform }`
- `window.DomoluxPanel.requestAdminSettings()` → opens the PIN gate
- `window.DomoluxPanel.reportAuthError(reason)` → switches to the native auth failure screen
- `window.DomoluxPanel.notifyConnectionState(state)` → reports WebSocket state (e.g., `"connected"`)
- `window.addEventListener("domolux:native-auth", e => { /* e.detail.origin, e.detail.token */ })` → receives the optional installer-configured token only when the loaded main frame matches the configured HA origin.
