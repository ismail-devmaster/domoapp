# Architecture — Domolux Smart Panel

## Overview

Domolux Smart Panel is a minimal, single-Activity native Android shell written in Kotlin that hosts one long-lived, hardware-accelerated `android.webkit.WebView` displaying the live Home Assistant-hosted Domolux frontend.

## Module Layout

| Package | Responsibility |
| --- | --- |
| `com.example.DomoluxApp` | Lightweight manual singleton container (zero heavy DI framework overhead). |
| `com.example.MainActivity` | Single-task edge-to-edge kiosk Activity owning the WebView lifecycle, immersive mode, touch-idle dimming, and back-press protection. |
| `com.example.model` | Strongly typed models (`PanelConfig`, `PanelScreenState`, `DiagnosticSnapshot`, `ConnectionTestResult`). |
| `com.example.security` | `UrlSecurityValidator`, `AndroidKeystoreCipherProvider` (AES-256-GCM), `PinHasher` (PBKDF2-HMAC-SHA256), `SecureConfigStore`. |
| `com.example.network` | `ConnectionTester` (OkHttp real reachability & latency checks), `NetworkMonitor` (event-driven `NetworkCallback`), `EndpointFailoverManager` (local-first anti-flapping state machine). |
| `com.example.kiosk` | `KioskManager` (immersive sticky, keep-awake, brightness, orientation, Lock Task Mode), `BootReceiver`, `DomoluxDeviceAdminReceiver`. |
| `com.example.webview` | `DomoluxWebViewController`, `DomoluxWebViewClient`, `DomoluxWebChromeClient`, `DomoluxJsBridge`. |
| `com.example.ui` | `PanelViewModel` (MVVM + `StateFlow`) and minimal Compose shells (`OnboardingScreen`, `FallbackScreens`, `AdminSettingsScreen`, `DomoluxComponents`, `DomoluxPanelRoot`). |

## Connectivity & Failover Flow

1. On startup, `EndpointFailoverManager` selects `LOCAL` first (when configured and `LOCAL_FIRST` is active), otherwise `EXTERNAL`.
2. `NetworkMonitor` observes `ConnectivityManager.NetworkCallback` events with zero polling.
3. On main-frame load errors, `EndpointFailoverManager` requires **2 consecutive failures** and cooldown clearance before switching from `LOCAL` to `EXTERNAL`.
4. While running on `EXTERNAL`, a low-frequency local probe runs every 45 seconds when Wi-Fi/Ethernet is connected. Returning to `LOCAL` requires **2 consecutive healthy probes** plus a **30-second hold-down cooldown** to prevent flapping.
5. Repeated total failures use bounded exponential backoff (`3s → 6s → 12s → 24s → 45s max`).

## Dependency Minimization

Unused template libraries (Room, Retrofit, Moshi, Firebase AI/Firestore/Auth/AppCheck, Coil, CameraX) are commented out in `app/build.gradle.kts` to minimize APK size, memory footprint, and cold-start initialization time on resource-constrained wall tablets.
