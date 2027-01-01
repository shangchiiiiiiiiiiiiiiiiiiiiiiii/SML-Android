# SML implementation roadmap

## Stage 0 — Build foundation (current)
- [x] Android project structure
- [x] Minimum SDK 26
- [x] Basic home screen and About screen
- [x] GitHub Actions cloud APK build
- [ ] Confirm first successful GitHub Actions build

## Stage 1 — Nearby Connections
- [ ] Runtime permission coordinator for API 26–35
- [ ] Advertising and discovery
- [ ] Two-sided connection approval and authentication token display
- [ ] File picker using Storage Access Framework
- [ ] File payload send/receive and safe destination handling
- [ ] Progress, cancellation, failure and retry

## Stage 2 — Wi-Fi Direct fallback
- [ ] P2P discovery and group negotiation
- [ ] Authenticated TLS handshake and peer identity verification
- [ ] Chunked file transfer and integrity verification
- [ ] Fallback selection and connection cleanup

## Stage 3 — Background transfer and hardening
- [ ] Foreground service with correct service type per target SDK
- [ ] Notification actions and screen-off tests
- [ ] Temporary-file handling and atomic finalization
- [ ] SHA-256 verification, path traversal protection, duplicate-name policy
- [ ] Room transfer history
- [ ] Device testing including Android 8, Android 12+, and current Android

## Release gate
Do not call the app release-ready until both transfer engines, screen-off behavior, permission flows, security checks, and physical-device tests have passed. Debug APKs are for testing only.
