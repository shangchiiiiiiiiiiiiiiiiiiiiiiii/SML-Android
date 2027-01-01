# SML by HJCX Technologies

SML (Simple • Mobile • Local) is an ad-free Android file-sharing beta for nearby Android devices.

## v0.2.0 Functional Beta

### Implemented in this source package
- Redesigned native Android interface.
- Nearby Connections discovery and advertising using `P2P_CLUSTER`.
- User-approved connection requests with matching authentication digits.
- Multiple file selection through Android's system document picker.
- File payload transfer through Google Nearby Connections.
- Transfer progress percentage.\n- A connected-device foreground service while a peer connection is active to improve process priority during background transfers.
- File-name metadata exchange.
- SHA-256 integrity verification before saving received files.
- Save received files to `Downloads/SML` (MediaStore on Android 10+, legacy Downloads on Android 8–9).
- Local transfer history.
- About and privacy information.
- No ads, analytics SDK, account, or app-owned cloud relay.

### Not yet implemented / not yet verified
- Dedicated Wi-Fi Direct fallback engine. Nearby Connections internally chooses among supported Bluetooth/BLE/Wi-Fi transports; that is not a separately implemented Wi-Fi Direct fallback.
- Guaranteed screen-off/background transfer. The foreground service improves process priority, but this beta still needs real-device screen-off and OEM battery-policy tests. Keep both phones nearby and avoid force-stopping SML.
- Automated retry/resume for interrupted transfers.
- Full device/OEM compatibility testing.
- Release signing and production security review.

## Build
The repository includes a GitHub Actions workflow at `.github/workflows/android-build.yml`.
Run **Build SML Android APK** manually from the Actions tab. The workflow uploads `SML-debug-apk` as an artifact.

## Test on two phones
1. Install the same SML debug APK on both Android devices. Both need Google Play services.
2. On the receiving phone, open SML and choose **Receive files → Make discoverable**.
3. On the sending phone, choose **Send files → Choose files → Scan for devices**.
4. Tap the receiving phone in the device list.
5. Compare the authentication digits shown on both phones. Accept only if they match.
6. Select **Accept** on both devices.
7. On the sender, tap **Send selected files**.
8. On the receiver, verify the file integrity prompt and save to Downloads.
9. Compare the received file with the original (name, size, and SHA-256 if desired).

## Requirements
- Minimum Android: 8.0 (API 26)
- Google Play services required for Nearby Connections
- Internet is not required for the actual peer-to-peer transfer, but Google Play services must be available and functional.
- Bluetooth and Wi-Fi should be enabled on both devices.
- Grant the nearby permissions requested by Android.

## Security notes
Nearby Connections encrypts established connections. SML additionally asks both users to compare the same authentication digits before accepting. The app computes SHA-256 on the sender's selected copy and verifies the received file before offering to save it. SHA-256 verifies integrity; it does not replace endpoint authentication.

## Privacy
SML contains no advertising or analytics SDK and does not use an app-owned cloud relay. Nearby Connections is a Google Play services API; Google's service-level diagnostics and privacy practices are separate from SML's own data collection. See Google's Nearby Connections documentation.

## Developer
HJCX Technologies

Powered by HJCX Technologies
