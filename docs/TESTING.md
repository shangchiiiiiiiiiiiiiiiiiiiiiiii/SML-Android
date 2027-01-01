# SML Testing Notes

## 0.2.1 build fixes
- `Payload.asBytes()` is nullable; ignore an absent byte array safely.
- `Payload.asFile()` and its `asUri()` are nullable; validate both before opening the received stream.

## Required physical-device tests
- Android 8/API 26 installation and launch.
- Android 12+ runtime permission flow.
- Two-device discovery, authentication, accept/reject, and disconnect.
- Single and multiple file transfers in both directions.
- SHA-256 verification and Downloads save.
- Screen-off/background transfer on supported OEM configurations.
- Interrupted transfer and cleanup behavior.

A successful compile is not proof of successful device-to-device operation. Record each physical-device result separately.
