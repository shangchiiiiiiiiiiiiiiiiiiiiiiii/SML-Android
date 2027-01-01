# Security requirements

- Require explicit user approval on both devices.
- Show the Nearby authentication token on both devices and require a match before accepting.
- Never auto-accept unknown peers.
- For Wi-Fi Direct, require authenticated TLS; do not rely on an unencrypted raw socket.
- Use Android Storage Access Framework for user-selected source files.
- Save incoming files to app-controlled temporary files first.
- Sanitize display names and never use received names as arbitrary filesystem paths.
- Enforce configurable size limits and available-storage checks.
- Verify received byte count and SHA-256 before finalizing a file.
- Never execute received content.
- Avoid logging filenames, file contents, authentication tokens, or personal data.
- Do not include advertising or analytics SDKs.
