# Testing — Domolux Smart Panel

## Automated Tests Included

- **`DomoluxCoreUnitTest.kt`** (JVM JUnit):
  - Private LAN HTTP allowed for Local endpoint; public HTTP rejected.
  - External endpoint requires HTTPS.
  - Metadata IP (`169.254.169.254`) and embedded URL credentials rejected.
  - Frontend path traversal (`..`) and external URL injection blocked.
  - Exact origin allowlist and cleartext policy enforced.
  - Local-first failover requires threshold failures, respects cooldown, and returns safely to Local after consecutive healthy probes.
  - Bounded exponential backoff (`3s`–`45s`).
- **`DomoluxSecurityRobolectricTest.kt`** (Robolectric API 36):
  - Verifies app label string (`Domolux Smart Panel`).
  - Verifies `PinHasher` salted PBKDF2-HMAC-SHA256 uniqueness, verification, and format rules.
  - Verifies `SecureConfigStore` does not persist plaintext tokens, URLs, or PINs in `SharedPreferences` and round-trips cleanly.

## Executed Test Results (`./gradlew :app:testDebugUnitTest`)

- `DomoluxCoreUnitTest`: **9 / 9 passed** (0 failures, 0 errors, `0.093s`)
- `DomoluxSecurityRobolectricTest`: **3 / 3 passed** (0 failures, 0 errors, `10.118s`)
- `ExampleRobolectricTest`: **1 / 1 passed** (0 failures, 0 errors, `0.067s`)
- `ExampleUnitTest`: **1 / 1 passed** (0 failures, 0 errors, `0.000s`)
- **Total**: **14 / 14 passed**

## Environment Limitations (Requires Physical Hardware / Live HA)

The following tests could **not** be executed in this container because no Android emulator, ADB daemon, physical tablet, or live Home Assistant server / Domolux HTML frontend is attached:
- Live WebView rendering against the original Domolux HTML/CSS/JS frontend and visual screenshot comparison.
- Real Home Assistant WebSocket auth, entity sync, lighting/climate/shutter/media controls, Arabic/RTL switching, and sleep screen behavior.
- Physical tablet screen off/on, Wi-Fi disconnect/reconnect, reboot auto-launch, Lock Task Mode, and prolonged 24h+ memory soak tests.
- Real TLS/SSL certificate error rejection against a self-signed endpoint.
