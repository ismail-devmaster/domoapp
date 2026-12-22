# Security Model — Domolux Smart Panel

## Threat Model & Safeguards

1. **Zero Hardcoded Secrets**
   - No Home Assistant URLs, access tokens, API keys, or default administrator PINs are embedded in source code or committed to Git.
   - Installers configure each tablet independently during first-run onboarding.

2. **Credential Storage at Rest**
   - Home Assistant endpoints, optional Long-Lived Access Token, and PIN salt/hash are encrypted via **Android Keystore AES-256-GCM** (`AndroidKeystoreCipherProvider`) with a fresh random 12-byte IV per record.
   - Stored in private `MODE_PRIVATE` SharedPreferences (`domolux_secure_prefs`).
   - Android backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"`, `backup_rules.xml`, `data_extraction_rules.xml`).

3. **Administrator PIN Protection**
   - Hashed using **PBKDF2WithHmacSHA256** (120,000 iterations, random 16-byte salt) and compared in constant time via `MessageDigest.isEqual`.
   - Rate-limited: 5 consecutive incorrect attempts trigger a 30-second lockout.

4. **WebView Hardening**
   - Strict top-level origin allowlist (`UrlSecurityValidator.isRequestPermitted`): only the configured Local/External HA origins (matching scheme, host, and port) may load.
   - All TLS/SSL certificate errors call `handler.cancel()` — never bypassed.
   - File, content, universal file URL, mixed-content, popup, and multi-window access are disabled.
   - `WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)` — strictly disabled in release builds.
   - `DomoluxJsBridge` exposes zero secrets, zero filesystem/shell APIs, and zero arbitrary Android actions.
   - Optional installer-configured access token is delivered only to the verified main-frame configured HA origin via JSON-escaped `evaluateJavascript` inside `onPageFinished`.

5. **Private LAN Cleartext HTTP Guard**
   - Android's `network_security_config.xml` cannot express wildcard RFC1918 IPv4 ranges (`192.168.*`, `10.*`, `172.16–31.*`) or runtime-configured hostnames.
   - Therefore `network_security_config.xml` pins trust anchors strictly to `system` CAs and allows cleartext at the XML layer, while **runtime enforcement** in `UrlSecurityValidator` (checked in BOTH `OkHttp` probing and WebView `shouldOverrideUrlLoading` / `shouldInterceptRequest`) strictly blocks ALL `http://` traffic except to the exact configured Local HA host when it is a private RFC1918, loopback, or mDNS (`.local`/`.lan`/`.home.arpa`) host. Public/external hosts MUST use HTTPS.
   - Cloud metadata address `169.254.169.254` and embedded URL credentials (`user:pass@host`) are explicitly rejected.

6. **Remaining Operational Risks**
   - If a tablet uses HTTP on a home LAN without TLS, traffic between the tablet and local HA server is unencrypted on that Wi-Fi segment; prefer HTTPS or isolated IoT/management VLANs where feasible.
   - Without Device Owner provisioning, a physically present user can still reboot into safe mode or uninstall the app via Android Settings.
