# Performance — Domolux Smart Panel

## Engineering Optimizations Implemented

- **Single Long-Lived WebView**: Created once per Activity lifecycle and preserved across `onPause`/`onResume` and configuration changes (`configChanges` declared in manifest).
- **Hardware Acceleration**: Enabled at Application, Activity, and WebView layer (`LAYER_TYPE_HARDWARE`).
- **Zero Polling Architecture**: `NetworkMonitor` uses `ConnectivityManager.NetworkCallback`; idle dimming uses an event-driven coroutine reset on `ACTION_DOWN` touch events.
- **Minimal Native Dependencies**: Heavy unused SDKs (Room, Retrofit, Moshi, Firebase, Coil, CameraX) are excluded from the build.
- **Memory Pressure Handling**: `MainActivity.onTrimMemory` clears transient WebView cache only when the OS reports `TRIM_MEMORY_BACKGROUND` or higher.
- **Kiosk Touch Ergonomics**: Injects lightweight CSS disabling overscroll bounce, tap highlight flashes, and accidental text selection outside input fields.
- **Zero White Launch Flash**: Immediate `#0B101A` obsidian window background in `themes.xml`.

## Measured Build Metrics

- **Debug APK path**: `app/build/outputs/apk/debug/app-debug.apk`
- **Debug APK size (unminified, R8 disabled)**: `19,717,290 bytes` (`18.8 MiB`)
- **Package ID**: `com.aistudio.domoluxpanel.kqzmtv`
- **Min SDK / Target SDK**: API `24` (Android 7.0) / API `37`
- **Note**: A release build with R8 shrinking enabled will reduce size significantly (especially unused icons in `material-icons-extended`).

## Physical Tablet Benchmarks Required

Because no Android emulator, ADB connection, or physical tablet hardware is available inside this cloud build container, the following measurements **must be captured on target hardware** (e.g., Samsung Galaxy Tab A9+ SM-X210 and TPA10-M2E) before commercial rollout:

1. Cold launch to first obsidian frame & first rendered Domolux screen.
2. Warm resume latency (display wake / background return).
3. Authenticated live dashboard load & WebSocket reconnection latency after HA restart.
4. RAM footprint (`adb shell dumpsys meminfo com.aistudio.domoluxpanel.kqzmtv`) at boot, +1h, +24h, +7d.
5. Idle and interactive CPU utilization (`adb shell top` / Android Studio Profiler).
6. Frame jank & scroll smoothness using Chrome Remote Debugging (debug builds only).
