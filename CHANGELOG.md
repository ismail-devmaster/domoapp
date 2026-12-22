# Changelog — Domolux Smart Panel

## 1.0.0 — Initial Engineering Release

- Created dedicated native Kotlin + Jetpack Compose shell hosting a single long-lived hardware-accelerated WebView.
- Implemented custom Domolux adaptive launcher icon, obsidian launch theme, and bundled Google Fonts (`Plus Jakarta Sans`, `JetBrains Mono`).
- Added `SecureConfigStore` with Android Keystore AES-256-GCM encryption and disabled cloud backups.
- Added `PinHasher` (salted PBKDF2-HMAC-SHA256) with brute-force lockout protection.
- Added `UrlSecurityValidator` enforcing strict origin allowlisting, frontend path sanitization, and private-LAN-only cleartext HTTP rules.
- Added `ConnectionTester` (real OkHttp probing & latency measurement), `NetworkMonitor` (`ConnectivityManager.NetworkCallback`), and `EndpointFailoverManager` (local-first anti-flapping failover with bounded exponential backoff).
- Added `DomoluxWebViewController`, hardened `DomoluxWebViewClient` (always-cancel SSL, error categorization, renderer crash recovery), `DomoluxWebChromeClient`, and narrowly scoped `DomoluxJsBridge`.
- Added `KioskManager`, optional `BootReceiver`, and `DomoluxDeviceAdminReceiver`.
- Built responsive native Onboarding, Loading, Offline, Auth Error, Renderer Recovery, PIN Gate, and Admin Settings screens with English & Arabic string resources.
- Added JVM unit tests and Robolectric security/storage tests.
- Commented out unused template dependencies for a lightweight APK.
