# Retired: Android-hosted OpenAI Secure MCP Tunnel

Status: retired. The embedded OpenAI tunnel-client is no longer started by the Android app and its credentials, workspace association, task bridge and snapshot store were removed from the app.

The only active remote transport is Friday Live Control: one outbound WebSocket from the phone to `/device` on the Live Control v2 service, authenticated with the phone's enrolled Android Keystore key. See [Live Control bridge v2](FRIDAY_LIVE_CONTROL_BRIDGE_V2.md).

Remaining cleanup (needs repository workflow permission): remove `mobile/tunnel-bridge`, its Go/JNI steps in `build.yml`, `release.yml` and `friday-android-tunnel-bridge.yml`, then decommission the old Railway `friday-openai-tunnel` service after Live Control is verified end to end.
