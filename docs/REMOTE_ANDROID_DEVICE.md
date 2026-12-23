# Remote Android device connection

Friday can act as an ADB host for a separate Android device over Android 11+ Wireless Debugging. The target device does not need Friday installed.

## Current implementation

- Pure-Kotlin ADB protocol client with Android Wireless Debugging TLS upgrade.
- Pairing uses the target's temporary six-digit code and pairing port.
- The later connect port is a different temporary port shown on the Wireless Debugging main screen.
- The host ADB private key is encrypted at rest with AES-GCM using a non-exportable Android Keystore key and stored under noBackupFilesDir.
- Endpoint input accepts IP literals only; hostnames are rejected to avoid DNS-based target substitution.
- The current surface verifies model, Android release/API level, screen dimensions and density, and can request an explicitly named app to open.
- No arbitrary shell string is accepted from callers. Commands are fixed in the client; package names are strictly validated.
- The client accepts private or link-local IP literals only. Never expose ADB ports to the public internet.
- Security limitation: the selected ADB library uses TLS encryption but currently accepts any tablet server certificate instead of pinning the target certificate. The tablet authenticates/authorizes Friday's ADB host key; Friday does not yet cryptographically pin the tablet identity. Use only on a trusted private Wi-Fi network, never on public/shared Wi-Fi, and do not treat this increment as suitable for transferring passwords or other highly sensitive content. Certificate pinning is a release blocker before broad unattended use.

## Pairing

1. Put the host phone and target tablet on the same trusted Wi-Fi network.
2. On the tablet, enable Developer options and Wireless Debugging.
3. Choose Pair device with pairing code and enter its IP address, temporary pairing port and six-digit code in Friday.
4. Return to the Wireless Debugging main screen and enter its separate connect port.
5. Friday performs a TLS ADB connection and reads a bounded device identity snapshot.

Pairing is authorized by Android's own Wireless Debugging UI. Friday cannot silently enable debugging or bypass the tablet's security boundary.

## Current acceptance boundary

This increment establishes pairing, secure transport, bounded inspection and app launch. It does not yet implement screenshot streaming, semantic UI hierarchy, tap/type gestures, continuous reconnect, mDNS discovery or Claude MCP exposure. Those are subsequent increments and must use observe → authorize → act → independently verify rather than optimistic command acknowledgements.

OmniShizuku remains a local privilege provider for the phone running Friday. It is not the remote ADB transport and is not required to pair the separate tablet.
