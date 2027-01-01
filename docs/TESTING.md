# SML Testing Plan and Status

## Source-level scope in v0.2.0
- [x] UI and navigation source implemented.
- [x] Nearby Connections advertising/discovery callbacks implemented.
- [x] Connection approval and authentication digits implemented.
- [x] File picker and multiple selection implemented.
- [x] File metadata and SHA-256 verification implemented.
- [x] Downloads saving implemented for API 26+ paths.\n- [x] Connected-device foreground service added for active sessions.

## Not yet validated
No CI build or physical-device test has been run against this v0.2.0 package at the time of packaging.

## Physical test procedure
Use two Android phones with Google Play services:
1. Install the same APK on both.
2. Receiver: Receive files → Make discoverable.
3. Sender: Send files → Choose files → Scan for devices.
4. Select the receiver.
5. Compare authentication digits on both devices and accept on both.
6. Send one small image first.
7. Verify receiver's file name, size, SHA-256 integrity prompt and saved file.
8. Repeat with multiple files and a larger video.
9. Test disconnect, denied permission, receiver decline, and app backgrounding separately.

Record device model, Android version, Google Play services version, file type/size, outcome, and logs for each test.
