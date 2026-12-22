# Wall-Tablet Setup & Provisioning — Domolux Smart Panel

## Standard Installation (No Device Owner Required)

Features that work out-of-the-box without Device Owner provisioning:
- Immersive sticky fullscreen mode.
- Keep screen awake while active.
- Custom screen brightness and idle dimming.
- Landscape / Portrait / Automatic orientation lock.
- Hidden 5-tap corner trigger and PIN-protected admin settings.
- Back-button kiosk guard.
- Manual Screen Pinning (`startLockTask()` prompts user to pin/unpin).

### Steps
1. Enable Developer Options or sideload the signed APK onto the tablet.
2. Disable battery optimization for **Domolux Smart Panel** (`Settings → Apps → Domolux Smart Panel → Battery → Unrestricted`).
3. Configure Wi-Fi to stay on during sleep.
4. Launch **Domolux Smart Panel** and complete the first-run Installer Setup.
5. For reliable boot launch on Android 10+, grant **Display over other apps** or set **Domolux Smart Panel** as the default Home/Launcher app if desired.

## Managed Kiosk Provisioning (Optional Device Owner)

Required ONLY for silent, prompt-free **Lock Task Mode** (disabling status bar pull-down, Home/Recents keys, and system power/exit prompts):

1. Factory reset the tablet (do NOT add a Google account during setup).
2. Install the APK via ADB:
   ```bash
   adb install domolux-smart-panel.apk
   ```
3. Set Domolux Smart Panel as Device Owner:
   ```bash
   adb shell dpm set-device-owner com.aistudio.domoluxpanel.kqzmtv/com.example.kiosk.DomoluxDeviceAdminReceiver
   ```
4. Open Admin Settings inside the app and enable **Kiosk Lock Task Mode**.
5. Launch-on-boot and full navigation lockdown now activate automatically without user prompts.

## Target Tablet Notes

- **Samsung Galaxy Tab A9+ (SM-X210)**: Disable Samsung Edge Panels, Taskbar, and Adaptive Brightness to avoid visual interference. Use Landscape orientation lock.
- **TPA10-M2E Panels**: Verify the installed Android System WebView version in **Admin Settings → Diagnostics** and update via Play Store/APK if older than Chromium 110+.
