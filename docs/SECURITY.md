# SML Security Notes

## Implemented in v0.2.0 source
- Nearby Connections encrypted peer-to-peer transport.
- Explicit accept/reject on both endpoints.\n- Connected-device foreground service while a peer session is active.
- Authentication digits shown to users for out-of-band comparison.
- Filename sanitization before writing to Downloads.
- SHA-256 integrity verification of the received file against sender metadata.
- No account system, advertising SDK, analytics SDK, or app-owned relay server.

## Limitations
- SHA-256 is an integrity check, not a sender identity signature.
- The Nearby Connections API is provided by Google Play services and has its own service diagnostics and privacy practices.
- File names and metadata are received from the peer and must be treated as untrusted.
- This is a beta implementation and has not undergone an independent security audit.
- Background transfer reliability and screen-off operation are not guaranteed in this version.
