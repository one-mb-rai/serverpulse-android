# ServerPulse (Android)

A distributable, multi-server Android monitoring & control app built with **Jetpack Compose + Material 3** (zero hardcoded server IPs or tokens). Pairs with the zero-dependency Python 3 companion agent (`serverpulse-api`).

## Screenshots
| Overview | Remote & Backup | Apps & Services | Settings & Alerts |
| :---: | :---: | :---: | :---: |
| ![Overview](docs/screenshots/overview.png) | ![Remote & Backup](docs/screenshots/remote-backup.png) | ![Apps & Services](docs/screenshots/apps.png) | ![Settings & Alerts](docs/screenshots/settings.png) |

## Features
- **Multi-Server Monitoring:** CPU, RAM, load average, uptime, thermals, optional GPU, filesystems, and standby-safe HDD states (`hdparm -C`).
- **History Sparklines:** Lightweight Canvas-based trend charts for CPU, Memory, and peak temperature via `/api/history`.
- **User Apps & Services:** View installed/running user services, snaps, and apt packages with Start / Stop / Restart (and optional type-to-confirm Uninstall/Disable gated on the server).
- **Docker Control (Capability-Gated):** Appears only on servers with Docker enabled; supports search, filters, Start/Stop/Restart, and live monospace log viewer.
- **Remote NAS & Backups:** Supports multiple remote NAS targets, standby-safe cached disk usage, backup trigger & logs, and allowlisted `journalctl` spin-up logs (`hd-idle`, etc.).
- **Security:** Android Keystore AES-256-GCM token encryption (`SecureTokenStore`), backup exclusions, pairing URI (`serverpulse://add?...`) onboarding, and Export/Import JSON (tokens excluded by default).
- **Alerts & Widget:** Optional WorkManager periodic health-check notifications (`POST_NOTIFICATIONS` on Android 13+) and a compact dark home screen AppWidget.
- **Power Actions (Optional):** Reboot/Shutdown shown only when explicitly enabled on the server, protected by a type-to-confirm dialog.

## Requirements
- Android 8.0 Oreo (`minSdk = 26`) or higher
- JDK 17 & Android SDK (`compileSdk = 37`)

## Build
```bash
./gradlew testDebugUnitTest assembleDebug
```
For a signed, R8-minified release APK:
```bash
./scripts/generate_keystore.sh
./gradlew testDebugUnitTest assembleRelease
```
See [RELEASE.md](RELEASE.md) for distribution details and checksums.
