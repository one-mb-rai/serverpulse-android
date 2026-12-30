# ServerPulse v1.0.0 — Release Notes & Distribution Guide

## Overview
**ServerPulse** is a multi-server Android monitoring & control app built with Jetpack Compose + Material 3, paired with a zero-dependency Python 3 companion agent (`nas-control-api/server.py`).

- **Application ID:** `dev.serverpulse.app`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Minimum Android Version:** Android 8.0 Oreo (`minSdk = 26`)
- **Target / Compile SDK:** `37`

## Changelog (v1.0.0)
- **Security & Onboarding (Phase 1):** Android Keystore AES-256-GCM token encryption (`SecureTokenStore`), backup exclusions, pairing URI parser & `--show-qr` helper, pull-to-refresh, live `Updated Xs ago` timestamps, and per-server last-working-endpoint memory.
- **Docker & Quick Links (Phase 2):** Capability-gated `Containers` tab with search/filter chips, Start/Stop/Restart controls, confirmation dialogs, monospace container logs bottom sheet, and Overview `Quick Links`.
- **History, Alerts & Widget (Phase 3):** In-memory `/api/history` ring buffer, Canvas sparkline area charts on CPU/RAM/Thermals, optional WorkManager periodic health-check notifications (`POST_NOTIFICATIONS` on Android 13+), and compact home screen AppWidget.
- **Multi-Remote, Logs & Power (Phase 4):** Multiple `remote_targets` support, allowlisted `journalctl` system/spin-up log viewer (`hd-idle`, etc.), and optional power actions (Reboot/Shutdown) gated by `allow_power_actions: true` and type-to-confirm dialog.
- **Packaging & Tests (Phase 5):** One-line `install.sh` / `uninstall.sh`, `Dockerfile` + `docker-compose.yml`, adaptive obsidian+cyan vector icon, in-app Setup Guide, Export/Import Servers JSON, Python API tests (`tests/test_api.py`), and Android unit tests (`ServerRepositoryTest.kt`).
- **Release Signing (Phase 6):** R8 minification & resource shrinking (`proguard-rules.pro`), gitignored `keystore.properties` signing config, and `scripts/generate_keystore.sh`.

## Build & Sign Locally
1. Generate a local release keystore (never commit `.jks` or `keystore.properties`):
   ```bash
   ./scripts/generate_keystore.sh
   ```
2. Build and verify:
   ```bash
   JAVA_HOME=/snap/android-studio/current/jbr \
   ANDROID_HOME=/home/nas/Android/Sdk \
   ./gradlew test assembleRelease
   ```
3. Compute SHA-256 checksum for distribution:
   ```bash
   sha256sum app/build/outputs/apk/release/app-release.apk
   ```

## Current Build Checksums (v1.0.0)
- `app-debug.apk`: `4625d346ef95ab7e0d1b5974ca7fb82defe1b6df26703fe4383eda0b3fd7c04b`
- `app-release-unsigned.apk` (R8 minified & shrunk): `4691645da5d081cd11fc2ff4b1375589509828da822627133f67d57c7b96f535`

## Sideloading Instructions
1. Transfer the signed `app-release.apk` (or `app-debug.apk` for testing) to your Android 8.0+ device, or run:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
2. Install the companion agent on each Linux server:
   ```bash
   sudo bash install.sh
   ```
3. Copy the printed `serverpulse://add?...` pairing URI (or scan the ASCII QR code) and tap **Paste Pairing Link** inside **Add Server**.

## Distribution Checklist
- [ ] Run `python3 -m unittest discover -s /home/nas/homelab/nas-control-api/tests -v`
- [ ] Run `./gradlew testDebugUnitTest assembleRelease`
- [ ] Verify `sha256sum` matches GitHub Release notes
- [ ] Confirm no tokens, host IPs, or `.jks` files exist in git history
- [ ] (Optional F-Droid) Ensure reproducible unsigned build metadata and SPDX license header
