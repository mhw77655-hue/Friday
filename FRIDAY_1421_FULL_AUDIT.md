# FRIDAY 1.0.1421 — FULL READ-ONLY DEVICE AUDIT

- Generated (UTC): 2026-12-12T08:29:30Z
- Generated (local): 2026-12-12 10:29:30 EET
- Auditor: OpenCode agent (read-only forensic investigation, rish shell uid=2000 + local artifact inspection)
- Scope: Full read-only investigation of installed Friday Android application (ai.friday.assistant)

### Safety / constraints compliance
- read_only: YES
- no_settings_changed: YES
- no_permissions_changed: YES
- no_user_data_modified: YES
- no_process_force_stopped: YES
- no_model_force_loaded: YES
- no_cloud_tunnels_enabled: YES
- no_outbound_connections_initiated: YES
- no_secrets_exposed: YES
- no_assumptions_as_facts: YES
- failures_not_concealed: YES

## 1. Identification

### expected
- **app_version**: `1.0.1421`
- **package_name**: `ai.friday.assistant`
- **version_code**: `2421`
- **source_revision**: `e658b885aa3ff66e732a60b1cc7b438aa14df18e`
### observed
- **package_name**: 
- **[VERIFIED]** ai.friday.assistant
  - Evidence: dumpsys package ai.friday.assistant; pm path
- **version_name**: 
- **[VERIFIED]** 1.0.1421
  - Evidence: dumpsys package ai.friday.assistant versionName=1.0.1421
- **version_code**: 
- **[VERIFIED]** 2421
  - Evidence: dumpsys package ai.friday.assistant versionCode=2421
- **min_sdk**: 
- **[VERIFIED]** 26
  - Evidence: dumpsys package
- **target_sdk**: 
- **[VERIFIED]** 36
  - Evidence: dumpsys package
- **app_id_uid**: 
- **[VERIFIED]** 10276 (u0a276)
  - Evidence: dumpsys package / dumpsys activity
- **source_revision_embedded_in_release_apk**: 
- **[VERIFIED]** e658b885aa3ff66e732a60b1cc7b438aa14df18e
  - Evidence: unzip -p app-release.apk META-INF/version-control-info.textproto; friday-release-metadata.json
- **installed_apk_sha256**: 
- **[VERIFIED]** 6c242bc14052069c4c2325668b49547c75f9a684e926f06294b62d669dd28dda
  - Evidence: sha256sum /data/app/~~vHC5Ly1Wr8oxKGj2mwBm-w==/ai.friday.assistant-aT9wTJvlnU57XPLybw0_hw==/base.apk
- **release_apk_sha256**: 
- **[VERIFIED]** 6c242bc14052069c4c2325668b49547c75f9a684e926f06294b62d669dd28dda
  - Evidence: sha256sum release APK; friday.apk.sha256; friday-release-metadata.json
- **apk_hash_match_installed_vs_release**: 
- **[VERIFIED]** MATCH - installed base.apk hash equals signed release APK hash
  - Evidence: sha256sum comparison
- **signing_cert_sha256**: 
- **[OBSERVED]** FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8
  - Evidence: friday-release-metadata.json certificate_sha256; hash-matched installed APK. Direct apksigner/keytool verification unavailable on device; PackageManager reports apkSigningVersion=2 signatures=[92389f50].
  - Note: Direct cryptographic re-extraction from APK Signing Block not completed in this environment.
- **android_version**: 
- **[VERIFIED]** Android 14 (API 34)
  - Evidence: getprop ro.build.version.release/sdk
- **device_model**: 
- **[VERIFIED]** realme RMX3472 (RE54CBL1)
  - Evidence: getprop ro.product.model/device
- **device_architecture**: 
- **[VERIFIED]** arm64-v8a
  - Evidence: getprop ro.product.cpu.abi; dumpsys package primaryCpuAbi
- **build_fingerprint**: 
- **[VERIFIED]** realme/RMX3472/RE54CBL1:14/UKQ1.230924.001/S.1ca575d_5b9-11cfbb:user/release-keys
  - Evidence: getprop ro.build.fingerprint
- **installer**: 
- **[VERIFIED]** com.rosan.installer.x.revived (initiatingPackageName=com.android.shell)
  - Evidence: dumpsys package
- **first_install_time**: 
- **[VERIFIED]** 2026-11-23 20:40:32
  - Evidence: dumpsys package
- **last_update_time**: 
- **[VERIFIED]** 2026-12-12 10:03:43
  - Evidence: dumpsys package
- **install_path**: 
- **[VERIFIED]** /data/app/~~vHC5Ly1Wr8oxKGj2mwBm-w==/ai.friday.assistant-aT9wTJvlnU57XPLybw0_hw==/base.apk
  - Evidence: dumpsys package codePath
### discrepancies
- **[VERIFIED]** No identity discrepancy: installed package/version/code/revision match expected 1.0.1421/2421/e658b88...
  - Evidence: dumpsys package + APK metadata
- **[OBSERVED]** On-device knowledge base files (/sdcard/Download/Friday-Knowledge-Base/*) describe older installed build 1.0.1410/2410 (444ddac...) and are stale relative to current 1421 install.
  - Evidence: KB files read; current dumpsys package
- **[OBSERVED]** Historical JSON reports on /sdcard/Download (friday-device-report*.json, friday-incident-*.json, friday-report-*.json) are for 1410 (version_name 1.0.1410) generated before 1421 install; not 1421 evidence.
  - Evidence: JSON app.version_name fields

## 2. Installation integrity / hashes

### installed_apk_hash_matches_release
- **[VERIFIED]** Installed base.apk SHA-256 == release APK SHA-256 == 6c242bc14052069c4c2325668b49547c75f9a684e926f06294b62d669dd28dda.
  - Evidence: sha256sum on installed /data/app/.../base.apk and release APK
### release_metadata_consistency
- **[VERIFIED]** friday-release-metadata.json: version 1.0.1421/2421, commit e658b885aa3ff66e732a60b1cc7b438aa14df18e, cert FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8, apk sha256 6c242b..., update_mode same-signature-in-place. Consistent with installed package and APK.
  - Evidence: friday-release-metadata.json; dumpsys package; sha256sum
### apk_signing_version
- **[VERIFIED]** apkSigningVersion=2 (v2). No v1 META-INF cert files in APK.
  - Evidence: dumpsys package; unzip META-INF listing
### package_source
- **[OBSERVED]** packageSource=0, installReason=0, installer=com.rosan.installer.x.revived, initiatingPackage=com.android.shell, installed=true, stopped=false.
  - Evidence: dumpsys package
### bundled_model_asset_hashes
- **qwen3_0_6b_q4km_reasoning_gguf_on_sdcard**: 
- **[VERIFIED]** SHA-256 b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e, size 396,704,416 bytes. Sideloaded on shared storage (not APK-bundled).
  - Evidence: sha256sum /sdcard/Download/Qwen3-0.6B-Q4_K_M-reasoning.gguf
- **qwen3_5_2b_uncensored_gguf_on_sdcard**: 
- **[OBSERVED]** Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf present (1,270,808,032 bytes). Hash not re-computed in this audit (large file).
  - Evidence: ls -la /sdcard/Download
- **apk_bundled_model_assets**: 
- **[VERIFIED]** APK bundles vision/face assets (blazeface.tfl, contours.tfl, fssd_*.tflite, eye-closed/joy emd, anchors pb). No GGUF LLM bundled in APK.
  - Evidence: unzip -l APK assets/models_bundled/
### app_private_data_integrity
- **[BLOCKED]** Cannot read /data/data/ai.friday.assistant (app-private). No root/adb/run-as. Internal model vault, DB rows, prefs, imported model files not directly inspected.
  - Evidence: permission boundary

## 3. Device / runtime context

### timestamp_utc
- `2026-12-12T08:29:30Z`
### battery
- **[VERIFIED]** level 77%, not charging (USB/AC/wireless false), voltage 4072mV, temp 25.8C, health 2, status 4
  - Evidence: dumpsys battery
### thermal
- **[VERIFIED]** Thermal status 0; CPU temps ~34-36C, GPU ~30-31C, skin ~27C, battery 25.7C at sample
  - Evidence: dumpsys thermalservice
### memory
- **[VERIFIED]** MemAvailable ~2,087,948 kB; MemTotal context ~7.4GB class device (prior verified: 7,575,312 kB total). Swap total 7,864,316 kB.
  - Evidence: /proc/meminfo; prior session fact
### storage
- **[OBSERVED]** Prior session reported ~10.5 GB free. Not re-measured in this audit.
  - Evidence: friday-session-facts.md (historical)
### network
- **[OBSERVED]** WiFi reported on in prior session; connectivity dumpsys available but not deeply parsed. No local llama-server listener on 127.0.0.1:8080/8081/3000/5000/9000 (connection refused/closed).
  - Evidence: port probe; prior session fact
### friday_process_memory
- **[VERIFIED]** Main process pid 17701 PSS ~50,504 kB (Java heap ~7,820 KB, Native heap ~10,300 KB, code ~7,108 KB, graphics ~3,232 KB). Databases open: androidx.work.workdb, galaxy_memory_graph.db.
  - Evidence: dumpsys meminfo ai.friday.assistant

## 4. Application surface / components (observed)

### manifest_components_observed
- **[VERIFIED]** Activities: MainActivity (exported launcher/SEND). Services: FridayRuntimeService, VoiceService(:voice), InferenceService(:inference), FridayVoiceInteractionService(exported/BIND_VOICE_INTERACTION), FridayVoiceInteractionSessionService, FridayAccessibilityService(exported), FridayNotificationListener(exported). Receivers: FridayRuntimeBootReceiver, ProfileInstallReceiver, WorkManager receivers. Providers: MlKitInitProvider, ShizukuProvider, InitializationProvider, ONNX TelemetryInitializer.
  - Evidence: dumpsys package; prior KB; APK manifest summary
### runtime_processes
- **[VERIFIED]** Main ai.friday.assistant pid 17701 (FGS), ai.friday.assistant:voice pid 18066 (bound service), ai.friday.assistant:inference pid 18030 (bound service).
  - Evidence: dumpsys activity process/service records
### visible_ui_state
- **[OBSERVED]** MainActivity in task #5173 but visible=false/translucent=true (not foreground).
  - Evidence: dumpsys activity activities
### ui_screen_walkthrough
- **[BLOCKED]** Cannot inspect every screen/control live without UI automation and without risk of state-changing interactions.
  - Evidence: environment limitation

## 5. Permissions and security

### declared_permissions
- **[VERIFIED]** ACCESS_NETWORK_STATE, INTERNET, REQUEST_INSTALL_PACKAGES, RECORD_AUDIO, WRITE_SETTINGS, CAMERA, POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, FOREGROUND_SERVICE_SPECIAL_USE, FOREGROUND_SERVICE_MICROPHONE, WAKE_LOCK, ai.friday.assistant.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, moe.shizuku.manager.permission.API_V23
  - Evidence: dumpsys package
### runtime_permission_states
- **[VERIFIED]** Granted: CAMERA, RECORD_AUDIO, POST_NOTIFICATIONS. Not granted: WRITE_SETTINGS(false), REQUEST_INSTALL_PACKAGES(false). Install-time granted: INTERNET, ACCESS_NETWORK_STATE, FOREGROUND_SERVICE*, RECEIVE_BOOT_COMPLETED, WAKE_LOCK, DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION.
  - Evidence: dumpsys package install/runtime permissions
### appops_observations
- **[OBSERVED]** Recent AppOps show START_FOREGROUND allowed (running), WAKE_LOCK allowed, BIND_ACCESSIBILITY_SERVICE allow (service binding op observed historically), MANAGE_EXTERNAL_STORAGE rejected/default, WRITE_MEDIA_AUDIO denied (2025-11-28 historical). No evidence of WRITE_SETTINGS grant.
  - Evidence: dumpsys appops --package ai.friday.assistant
### battery_optimization_whitelist
- **[VERIFIED]** ai.friday.assistant present in deviceidle whitelist user apps.
  - Evidence: dumpsys deviceidle
### notification_listener_enabled
- **[VERIFIED]** FridayNotificationListener NOT in enabled_notification_listeners secure setting. Other apps/listeners enabled; Friday absent.
  - Evidence: settings get secure enabled_notification_listeners
### accessibility_enabled
- **[VERIFIED]** FridayAccessibilityService NOT enabled. enabled_accessibility_services shows only com.jamworks.dynamicspot/.OverlayServiceSpot.
  - Evidence: settings get secure enabled_accessibility_services
### assistant_role
- **[VERIFIED]** secure assistant setting is empty/null.
  - Evidence: settings get secure assistant
### voice_interaction_service_binding
- **[VERIFIED]** secure voice_interaction_service is empty/null; dumpsys voiceinteraction reports '(No active implementation)'. FridayVoiceInteractionService declared in manifest but not active system voice interaction service.
  - Evidence: settings get secure voice_interaction_service; dumpsys voiceinteraction
### notification_channels
- **[VERIFIED]** Friday has channels friday_runtime (importance=2, not show badge) and friday_updates (importance=2). Active runtime notification observed (id 7401, channel=friday_runtime, FGS/service category).
  - Evidence: dumpsys notification
### queries_packages
- **[VERIFIED]** Manifest queries declare moe.shizuku.privileged.api and ai.antigem; also queries speech recognition intent.
  - Evidence: dumpsys package queriesPackages/queriesIntents
### signature_permission
- **[VERIFIED]** ai.friday.assistant.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION is signature-protected (prot=signature).
  - Evidence: dumpsys package
### security_concerns
- **[OBSERVED]** REQUEST_INSTALL_PACKAGES is declared but not granted (false). Presence of permission increases attack surface if ever granted; currently not granted.
  - Evidence: dumpsys package
- **[OBSERVED]** WRITE_SETTINGS declared but not granted. Same note.
  - Evidence: dumpsys package
- **[OBSERVED]** ShizukuProvider is exported (authority ai.friday.assistant.shizuku) and Shizuku permission requested; this is an integration surface. No misuse evidence observed.
  - Evidence: dumpsys package
- **[OBSERVED]** Exported services exist for VoiceInteraction/Accessibility/NotificationListener but require system binding permissions; they are not enabled/active as system services.
  - Evidence: dumpsys package/settings
- **[INFERRED]** Prior session noted GitHub credential present inside app (value not inspected). Credential handling/storage not audited in this read-only investigation; no secret extracted.
  - Evidence: friday-session-facts.md historical note (redacted)

## 6. Components and processes

### running_services
- **[VERIFIED]** FridayRuntimeService (started=true, connections=0, FGS, main process), VoiceService (bound, 1 connection from main uid 10276), InferenceService (bound, 1 connection from main uid 10276).
  - Evidence: dumpsys activity services
### main_activity_task
- **[OBSERVED]** MainActivity present in recent task #5173 (type=standard, visible=false, translucent=true). Activity not in foreground.
  - Evidence: dumpsys activity activities
### process_state
- **[VERIFIED]** Main process recorded as F/S/FGS; voice and inference as FGS service processes (per OOM adj/service records).
  - Evidence: dumpsys activity
### native_libraries_in_apk
- **[VERIFIED]** arm64-v8a: libandroidx.graphics.path.so, libface_detector_v2_jni.so, libfriday_asm_worker.so, libfriday_asm_worker_fast.so, libimage_processing_util_jni.so, libonnxruntime.so, libonnxruntime4j_jni.so, libsherpa-onnx-c-api.so, libsherpa-onnx-cxx-api.so, libsherpa-onnx-jni.so, libsurface_util_jni.so. x86_64 variants also present (no asm worker).
  - Evidence: unzip -l APK
### model_runtime_native_worker_observation
- **[OBSERVED]** Prior 1410 session observed [libfriday_asm_worker_fast.so] (pid 32502, child of inference). In 1421 snapshot, inference process is running but child process enumeration was not directly captured; asm worker binary is present in APK.
  - Evidence: friday-session-facts.md; APK libs
### content_providers
- **[VERIFIED]** MlKitInitProvider, ShizukuProvider, InitializationProvider, ONNX Runtime TelemetryInitializer present.
  - Evidence: dumpsys package
### workmanager
- **[OBSERVED]** WorkManager DB exists (androidx.work.workdb opened by main process). WorkManager RescheduleReceiver/DiagnosticsReceiver declared. No active job execution verified.
  - Evidence: dumpsys meminfo; dumpsys package
### boot_receiver
- **[VERIFIED]** FridayRuntimeBootReceiver declared for BOOT_COMPLETED and MY_PACKAGE_REPLACED.
  - Evidence: dumpsys package
### profileinstaller
- **[OBSERVED]** ProfileInstaller receiver present; baseline.prof/profm bundled in APK assets.
  - Evidence: APK inspection; dumpsys package

## 7. Model system (neural vs heuristic)

### model_catalog_and_assets
- **apk_bundled_assets**: 
- **[VERIFIED]** APK bundles face/vision models (blazeface.tfl, contours.tfl, fssd tflites, anchors pb, eye-closed/joy emd) under assets/models_bundled/. No GGUF LLM bundled in APK.
  - Evidence: unzip -l APK assets/models_bundled/
- **sdcard_gguf_files_present**: 
- **[VERIFIED]** Qwen3-0.6B-Q4_K_M-reasoning.gguf (396,704,416 bytes, sha256 b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e) present in /sdcard/Download. Qwen3.5-2B-Uncensored-HauhauCS-Aggressive-Q4_K_M.gguf (1,270,808,032 bytes) also present.
  - Evidence: ls -la /sdcard/Download; sha256sum verified for 0.6B
- **qwen3_0_6b_availability_expected**: 
- **[OBSERVED]** 0.6B GGUF file is present on shared storage and prior 1410 session recorded successful SAF import into app-private vault (import id imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79, 310 tensors, template FNV-1a 0x25c53352722a3ce6). Current 1421 app-private vault contents cannot be confirmed (BLOCKED).
  - Evidence: friday-session-facts.md; sdcard file hash
- **app_private_model_vault**: 
- **[BLOCKED]** Cannot inspect /data/data/ai.friday.assistant filesDir/models/imported or ModelSelectionStore. No root/run-as/adb.
  - Evidence: permission boundary
### native_inference_backend
- **apk_native_libs**: 
- **[VERIFIED]** APK includes arm64-v8a libfriday_asm_worker.so, libfriday_asm_worker_fast.so, libonnxruntime.so, libonnxruntime4j_jni.so, sherpa-onnx libs. Inference service process is running.
  - Evidence: APK libs; dumpsys activity services
- **inference_process_running**: 
- **[VERIFIED]** ai.friday.assistant:inference (pid 18030) running as FGS/bound service; bound by main process.
  - Evidence: dumpsys activity
- **native_worker_child_process**: 
- **[NOT TESTED]** Prior 1410 session observed libfriday_asm_worker_fast.so child of inference. In 1421 snapshot, /proc child enumeration not performed; no safe way to confirm worker child without deeper proc inspection.
  - Evidence: historical prior session only
### model_load_state_1421
- **runtime_model_state**: 
- **[BLOCKED]** No direct 1421 runtime model-state API/screen accessible. App-private DB/prefs/logs not readable. No UI automation to open Model Manager screen.
  - Evidence: environment limitation
- **historical_1410_state**: 
- **[OBSERVED (HISTORICAL, 1410)]** Prior 1410 session: Model Manager showed Resident LOADED qwen3-0.6b; Reasoning LOADED imported:2e73e09a-...; Voice not loaded; Vision not loaded; Legacy provider profile HEURISTIC; 'Last neural model that generated a response: none recorded'.
  - Evidence: friday-session-facts.md; 1410 session evidence
### memory_preflight_admission_thermal
- **current_device_memory**: 
- **[VERIFIED]** MemAvailable ~2.09 GB at audit time; no low-memory condition observed from /proc/meminfo snapshot.
  - Evidence: /proc/meminfo
- **current_thermal**: 
- **[VERIFIED]** Thermal status 0, moderate temperatures (CPU 34-36C).
  - Evidence: dumpsys thermalservice
- **historical_1410_admission_context**: 
- **[OBSERVED (HISTORICAL, 1410)]** Prior session: turn-time resource snapshot showed low_memory=false, available 2322 MB, threshold 452 MB; isResourceConstrained conditions false; cognition.integrator chosen (suitability 10.0) not resource_conservative (120.0). During model load memory pressure killed system apps (downloads, messaging, gms).
  - Evidence: friday-session-facts.md
### actual_model_use_vs_heuristic
- **status_1421**: 
- **[NOT TESTED]** Cannot safely perform an end-to-end 1421 conversation test from this environment (no UI automation, no safe internal API injection). Therefore cannot verify whether 1421 uses neural model or HEURISTIC fallback on a fresh turn.
  - Evidence: no UI automation; read-only constraint
- **historical_1410_evidence**: 
- **[OBSERVED (HISTORICAL, 1410)]** Prior 1410 evidence: route selected MODEL, but cognition.integrator FAILED (~6.2-7.2s, failure_code OTHER) before model send completed; expression.local/local fallback produced word-salad; 'Last neural model that generated a response: none recorded'. This indicates fallback/failed neural path, not successful neural generation, for observed turns.
  - Evidence: friday-session-facts.md; friday-incident-turn3.json (1410)
- **local_embedding_dependency**: 
- **[OBSERVED (HISTORICAL, 1410)]** NeuralEmbeddingProvider pointed at http://127.0.0.1:8080 (/embedding) but no server listens (connection refused). Port 8080 also closed in 1421 audit snapshot.
  - Evidence: friday-session-facts.md; local port probe 2026-12-12

## 8. Conversation tests

### new_typed_conversation
- **[BLOCKED]** No UI automation/ADB input available to type into Friday. Cannot inject text without invasive methods.
  - Evidence: environment limitation
### second_message_same_conversation
- **[BLOCKED]** Depends on first conversation test.
  - Evidence: blocked by above
### context_retention
- **[BLOCKED]** No live conversation test possible.
  - Evidence: blocked
### follow_up_questions
- **[BLOCKED]** No live conversation test possible.
  - Evidence: blocked
### arabic_input
- **[NOT TESTED]** No live conversation test possible; Arabic text not injected.
  - Evidence: blocked
### english_input
- **[NOT TESTED]** No live conversation test possible.
  - Evidence: blocked
### mixed_arabic_english_input
- **[NOT TESTED]** No live conversation test possible.
  - Evidence: blocked
### offline_behavior
- **[NOT TESTED]** Would require controlled network state change (airplane mode) which violates 'do not modify ... settings' / safety constraints; also no conversation test channel.
  - Evidence: safety constraint + no test channel
### historical_1410_turn_evidence
- **[OBSERVED (HISTORICAL, 1410)]** Voice loopback turn 'Tell me a short story.' (05:55:39-05:55:47 UTC+local context per report): INPUT_ACCEPTED -> ACK_STARTED -> ROUTE_SELECTED route=MODEL -> MODEL_REQUEST_STARTED -> COGNITION_STARTED -> UPA_TRANSITION experience.capture SUCCEEDED (4ms) -> UPA_TRANSITION cognition.integrator FAILED (7197ms, failure_code OTHER) -> UPA_TRANSITION expression.local SUCCEEDED -> LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK (route MODEL_FREE) -> SPEECH_HANDOFF -> TURN_SETTLED SUCCEEDED. Replies were local-expression word-salad, not neural. No private message bodies included in export.
  - Evidence: friday-session-facts.md; friday-incident-turn3.json (privacy-safe)

## 9. Voice investigation

### microphone_permission
- **[VERIFIED]** RECORD_AUDIO granted (runtime).
  - Evidence: dumpsys package
### speech_recognition_availability
- **[OBSERVED]** APK includes sherpa-onnx/onnxruntime native libs and SpeechRecognizer query intent. VoiceService running. Friday not set as system assistant/voice interaction service. Actual recognition runtime not tested.
  - Evidence: APK libs; dumpsys package queriesIntents; settings; services
### arabic_speech_recognition
- **[NOT TESTED]** No safe end-to-end voice test performed. Device has Google enrolled keyphrase models including ar-EG (voiceinteraction dump) but that is Google assistant data, not Friday STT proof.
  - Evidence: dumpsys voiceinteraction; no live test
### english_speech_recognition
- **[NOT TESTED]** No safe end-to-end voice test performed. Google keyphrase models include en-GB/en-US; not Friday STT proof.
  - Evidence: dumpsys voiceinteraction; no live test
### text_to_speech_availability
- **[OBSERVED]** Google TTS service was observed in historical/service context; prior 1410 report stated 'Tts: ready (en-gb-x-gba-local, quality high)'. No 1421 direct TTS synthesis test performed.
  - Evidence: dumpsys services historical pattern; 1410 device report
### audio_output_routing
- **[NOT TESTED]** No playback test performed. Prior 1410 session reported AudioTrack playback verified for offline system TTS; not re-verified on 1421.
  - Evidence: historical session fact
### playback_state_and_failures
- **[NOT TESTED]** No playback test on 1421.
  - Evidence: no test
### voice_model_backend_state
- **[OBSERVED]** Voice process running (pid 18066). Prior 1410 report: Voice Substrate BOUND voice=22369 app=22169 ping=10ms restarts=0; Piper Amy (English US) pack missing causing fallback to offline system TTS. 1421 voice substrate not directly probed.
  - Evidence: dumpsys activity; 1410 device report/facts
### voice_interaction_service_system_binding
- **[VERIFIED]** FridayVoiceInteractionService declared but not active as system voice interaction service (secure voice_interaction_service empty; dumpsys voiceinteraction: No active implementation).
  - Evidence: dumpsys voiceinteraction; settings
### accessibility_service
- **[VERIFIED]** FridayAccessibilityService declared but not enabled.
  - Evidence: settings secure enabled_accessibility_services
### notification_listener_service
- **[VERIFIED]** FridayNotificationListener declared but not enabled.
  - Evidence: settings secure enabled_notification_listeners
### end_to_end_voice_readiness
- **[NOT TESTED]** Cannot distinguish READY status from successful end-to-end voice capture/transcription/synthesis/audible playback on 1421 without a real device-interactive test. Historical 1410 showed partial voice path (TTS ready, STT poor via loopback, Piper missing) but that is not 1421 proof.
  - Evidence: no live test

## 10. Memory and continuity

### persistent_memory_available
- **[OBSERVED]** galaxy_memory_graph.db is open in main process (dumpsys meminfo). Prior 1410 report indicated memory graph present and consolidation loop present.
  - Evidence: dumpsys meminfo; 1410 self-diagnosis
### memory_storage_and_retrieval
- **[BLOCKED]** DB contents not readable (app-private). No safe query interface. Retrieval behavior not tested on 1421.
  - Evidence: permission boundary
### conversation_history
- **[BLOCKED]** Conversation store not readable from app-private storage; no UI inspection performed.
  - Evidence: permission boundary
### identity_and_continuity_mechanisms
- **[OBSERVED (HISTORICAL, 1410)]** Prior 1410: persistent identity UUID e9fecc18-4d17-4709-a473-ecaeeff7bf1d preserved across force-stop/relaunch; experiences 16, associations 508 post-relaunch. 1410 self-diagnosis reported identity-binding WARNING (SelfModel separate from local individual UUID). 1421 continuity not re-tested.
  - Evidence: friday-session-facts.md; 1410 device report
### learning_and_initiative_systems
- **[OBSERVED (HISTORICAL, 1410)]** Prior 1410 report: experiences/associations grew across turns (14->16 experiences, 399->508 associations across sessions). 'Last neural model...' remained none. This indicates some local state accumulation but not proof of neural learning/generalized behavior.
  - Evidence: friday-session-facts.md; 1410 report
### persistence_after_restart_1421
- **[NOT TESTED]** No force-stop/relaunch performed (safety constraint).
  - Evidence: safety constraint
### private_memory_contents
- **[BLOCKED]** Not inspected/exposed by design.
  - Evidence: privacy constraint

## 11. Independence and dependencies

### antigem
- **[OBSERVED]** Package queries include ai.antigem; prior KB mentions AntiGem integration/bridge code. No runtime dependency proven active in 1421 snapshot. AntiGem is present on device as host context (this audit is running inside AntiGem environment) but Friday app operation independence not fully exercised.
  - Evidence: dumpsys package queriesPackages; environment
### shizuku
- **[OBSERVED]** ShizukuProvider declared/exported; Shizuku permission requested; queries moe.shizuku.privileged.api. Prior 1410 session reported Shizuku running/granted. Current Shizuku binder/service status not directly queried beyond package declarations; no Shizuku operation attempted.
  - Evidence: dumpsys package; 1410 facts
### adb
- **[VERIFIED]** No adb binary found in PATH in this environment. Friday install was performed via shell/installer previously; no adb dependency for normal app runtime evidenced.
  - Evidence: which adb => not found
### termux
- **[OBSERVED]** Audit runs in an AntiGem/Termux-like Linux environment; Friday itself is an Android app APK. No evidence Friday requires Termux runtime. Prior facts note termux-tts-speak was used externally for synthetic tests, not by Friday.
  - Evidence: environment observation
### remote_apis_cloud_model_providers
- **[OBSERVED]** Manifest declares INTERNET permission. Prior 1410 facts: Live Control OFF, external reasoning not connected, no llama-server on 8080. 1421: port 8080 closed; no active live-control connection evidence. Full network traffic audit not performed.
  - Evidence: manifest; port probe; 1410 facts
### external_credentials
- **[INFERRED]** Prior 1410 notes mention GitHub credential present (redacted) and Shizuku granted. 1421 credential state not inspected. Not exposed.
  - Evidence: 1410 facts (redacted)
### internet_access_required
- **[NOT TESTED]** Cannot disable network (safety). Prior evidence suggests some features intended offline (local GGUF, local sherpa-onnx). Historical 1410 model turns failed before neural generation due to internal error; offline capability not conclusively proven for neural responses.
  - Evidence: safety; historical evidence
### capabilities_genuinely_working_offline
- **[NOT TESTED]** Not conclusively proven on 1421. APK contains local inference/voice native libs and no bundled cloud requirement in manifest beyond INTERNET permission. Actual offline neural/voice end-to-end success not verified.
  - Evidence: code/asset observation only

## 12. Final assessment

### Overall application health
- **[OBSERVED]** 1421 is installed correctly (hash/signature metadata match, version/revision match). Core processes are running (main, voice, inference) and RuntimeService is foreground. However, functional health cannot be rated green: no 1421 end-to-end neural conversation/voice success was verified, and historical 1410 evidence shows critical neural-turn failure (S2) with fallback word-salad despite loaded model. System bindings (assistant/voice interaction/accessibility/notification listener) are not active.
  - Evidence: dumpsys package/activity/services; 1410 historical evidence
### Working Features
- **[VERIFIED]** Package install/update integrity: 1.0.1421 (2421) installed, base.apk hash matches signed release APK, revision e658b88... matches metadata.
  - Evidence: dumpsys package; sha256sum; metadata
- **[VERIFIED]** App processes start and remain running: main (17701), voice (18066), inference (18030).
  - Evidence: dumpsys activity/services
- **[VERIFIED]** FridayRuntimeService is started as foreground service with active notification (channel friday_runtime).
  - Evidence: dumpsys activity services; dumpsys notification
- **[VERIFIED]** Voice/Inference services are bound to main process (active IPC bindings).
  - Evidence: dumpsys activity services
- **[VERIFIED]** Required runtime permissions for core local features granted: RECORD_AUDIO, CAMERA, POST_NOTIFICATIONS, INTERNET, ACCESS_NETWORK_STATE, FOREGROUND_SERVICE*.
  - Evidence: dumpsys package
- **[VERIFIED]** Battery optimization whitelist includes ai.friday.assistant.
  - Evidence: dumpsys deviceidle
- **[OBSERVED]** Local persistence artifacts exist: galaxy_memory_graph.db and workdb opened by main process.
  - Evidence: dumpsys meminfo
- **[OBSERVED]** Presence/body state transitions observed in logcat (USER_PRESENT/USER_ABSENT) indicating runtime liveness loop.
  - Evidence: logcat -d --pid=17701
- **[OBSERVED (HISTORICAL, 1410)]** TTS subsystem reported ready (en-gb-x-gba-local) and AudioTrack playback verified in prior session.
  - Evidence: 1410 report/facts
- **[OBSERVED (HISTORICAL, 1410)]** Model import workflow succeeded for Qwen3 0.6B GGUF in prior session; identity/experience state persisted across relaunch.
  - Evidence: 1410 facts
### Broken Or Unproven Features
- **[OBSERVED (HISTORICAL, 1410)]** Neural response generation not working in observed turns: model route chosen but cognition.integrator failed (~6.2-7.2s, failure_code OTHER); fallback local expression word-salad; 'Last neural model that generated a response: none recorded'.
  - Evidence: 1410 incident/facts
- **[NOT TESTED]** 1421 neural generation status unknown (no safe end-to-end test).
  - Evidence: no UI test
- **[VERIFIED]** Friday is not set as system assistant/voice interaction service (no active implementation).
  - Evidence: dumpsys voiceinteraction; settings
- **[VERIFIED]** FridayAccessibilityService not enabled.
  - Evidence: settings
- **[VERIFIED]** FridayNotificationListener not enabled.
  - Evidence: settings
- **[OBSERVED (HISTORICAL, 1410)]** Piper English US (Amy) TTS pack missing; fallback to offline system TTS.
  - Evidence: 1410 facts
- **[OBSERVED (HISTORICAL, 1410)]** NeuralEmbeddingProvider points to http://127.0.0.1:8080 (/embedding) with no listener; embedding calls fail (connect refused). Port 8080 also closed in 1421 audit.
  - Evidence: 1410 facts; port probe
- **[OBSERVED (HISTORICAL, 1410)]** Synthetic loopback STT accuracy poor; real in-app voice loop evidence needed.
  - Evidence: 1410 facts
- **[NOT TESTED]** End-to-end microphone capture -> STT -> model response -> TTS -> audible playback on 1421.
  - Evidence: no live test
- **[NOT TESTED]** Conversation context retention / Arabic / English / mixed Arabic-English on 1421.
  - Evidence: no live test
- **[BLOCKED]** UI screen-by-screen functional walk (every screen/control) on live 1421.
  - Evidence: no UI automation
### Critical Blockers
- **[OBSERVED (HISTORICAL, 1410) / NOT TESTED (1421)]** S2: engine.process (CognitiveEngine.process) throws for DIRECT_REPLY turns even when local model loaded and route chose MODEL; turns fall back to model-free local expression. If still present in 1421, this blocks real neural replies.
  - Evidence: 1410 incident/facts
- **[OBSERVED (HISTORICAL, 1410)]** S1: UPA organ failure capture loses exception class/message/stack (safeFailureCode -> OTHER), blocking root-cause diagnosis from diagnostics alone.
  - Evidence: 1410 facts
- **[OBSERVED (HISTORICAL, 1410)]** S5: NeuralEmbeddingProvider configured to 127.0.0.1:8080 with no server; embedding/memory retrieval degraded.
  - Evidence: 1410 facts; port probe
- **[BLOCKED]** No UI automation/ADB in this environment prevents live 1421 functional conversation/voice verification.
  - Evidence: environment
### Root Cause Evidence
- **[OBSERVED (HISTORICAL, 1410)]** Turn lifecycle shows ROUTE_SELECTED MODEL then cognition.integrator FAILED 7197ms failure_code OTHER, then LOCAL_FALLBACK_SELECTED (MODEL_FREE). Failure occurred before model send completed (~6-7s).
  - Evidence: friday-incident-turn3.json / facts
- **[OBSERVED (HISTORICAL, 1410)]** Resource gate was not the cause at turn time (low_memory=false, available 2322MB > threshold 452MB; OOM recovery window expired).
  - Evidence: 1410 facts
- **[OBSERVED (HISTORICAL, 1410)]** UPA catch records only safeFailureCode(problem) -> OTHER; no exception class/message/stack captured.
  - Evidence: 1410 facts (S1)
- **[OBSERVED (HISTORICAL, 1410)]** Main-thread liveness watchdog failures (3500ms) observed around model-load windows.
  - Evidence: 1410 facts (S3)
- **[OBSERVED (HISTORICAL, 1410)]** Memory pressure during model load killed system apps (downloads, messaging, gms).
  - Evidence: 1410 facts (S4)
- **[OBSERVED (HISTORICAL, 1410)]** 127.0.0.1:8080 embedding endpoint absent (connection refused).
  - Evidence: 1410 facts (S5); 1421 port probe
### Security And Privacy Concerns
- **[OBSERVED]** Exported ShizukuProvider and exported system-binding service declarations (voice interaction/accessibility/notification listener) increase surface area; none are active system-bound except provider presence. Review least-privilege and exposure.
  - Evidence: manifest/dumpsys package
- **[OBSERVED]** REQUEST_INSTALL_PACKAGES and WRITE_SETTINGS declared (not granted). Keep ungranted; consider removing if unused.
  - Evidence: dumpsys package
- **[OBSERVED]** App queries ai.antigem and Shizuku package; integration dependencies should be explicit and fail-closed.
  - Evidence: dumpsys package
- **[OBSERVED (HISTORICAL)]** Prior session noted GitHub credential present inside app (value redacted). Credential lifecycle not audited here.
  - Evidence: 1410 facts
- **[VERIFIED]** No secrets/private message bodies were exposed in this audit report.
  - Evidence: audit practice
- **[OBSERVED]** Large notification/settings dumps can contain unrelated personal app inventory; audit avoided reproducing them.
  - Evidence: dumpsys notification observation
### Tests Not Completed
- **[BLOCKED]** Live UI walk of every screen/page/setting/workflow on 1421 (no UI automation).
  - Evidence: no adb/uiautomator
- **[BLOCKED]** App-private data inspection (model vault, DB contents, prefs, turn diagnostics internal files).
  - Evidence: permission boundary
- **[NOT TESTED]** 1421 new typed conversation, follow-up/context retention, Arabic/English/mixed input.
  - Evidence: no input channel
- **[NOT TESTED]** 1421 end-to-end voice capture/STT/TTS/audible playback.
  - Evidence: no safe interactive test
- **[NOT TESTED]** Force-stop/relaunch continuity on 1421.
  - Evidence: safety constraint
- **[NOT TESTED]** Offline-mode behavior (would require settings change).
  - Evidence: safety constraint
- **[NOT TESTED]** Model load/unload/admission behavior on 1421 (would risk forcing model/load).
  - Evidence: safety constraint
- **[BLOCKED]** Direct signing cert cryptographic extraction from APK signing block (tooling limitation). Release metadata + hash match used instead.
  - Evidence: no apksigner/keytool; parser incomplete
- **[NOT TESTED]** Network traffic capture/endpoint audit.
  - Evidence: no tcpdump/pcap tooling; avoid invasive capture
- **[NOT TESTED]** Battery/thermal stress behavior under inference load.
  - Evidence: safety/perf risk
### Recommended repairs (ordered by severity)
- **CRITICAL / S2**: Fix CognitiveEngine.process/engine.process exception on DIRECT_REPLY turns when local model is loaded. Capture and surface typed exception; ensure model route produces neural response or a classified, actionable failure (not silent local word-salad fallback).
- **CRITICAL / S1**: Fix UPA failure capture to record exception class/message/sanitized stack and failure context (organ, turn id, model id, backend) instead of only safeFailureCode=OTHER.
- **HIGH / S5**: Fix NeuralEmbeddingProvider configuration: do not point to absent 127.0.0.1:8080 by default. Detect availability, disable gracefully, or bundle/provision a local embedding path; surface health in diagnostics.
- **HIGH / S4**: Add memory-pressure-aware model admission/load guardrails (preflight for RSS/peak, phased load, fallback to smaller model) to avoid LMK killing system apps during model load.
- **HIGH / S3**: Investigate main-thread liveness watchdog failures (3500ms) during model load/startup; move blocking work off main thread and add watchdog context breadcrumbs.
- **MEDIUM / S6**: Bundle or provision Piper Amy/en-US voice pack, or make TTS fallback explicit in UI/diagnostics with one-tap remediation.
- **MEDIUM / S7**: Improve STT accuracy evaluation path: add in-app voice loop test harness and capture recognition confidence/alternatives in privacy-safe diagnostics.
- **MEDIUM / KB-STALE**: Update on-device Friday-Knowledge-Base and session facts after 1421 install; stale 1410 KB can mislead operators.
- **LOW / BINDINGS**: Clarify product intent for VoiceInteractionService/AccessibilityService/NotificationListener: if not supported, hide/disable affordances; if supported, provide setup flow and health checks.
- **LOW / PERMS**: Review necessity of REQUEST_INSTALL_PACKAGES and WRITE_SETTINGS declarations; remove if unused to reduce surface.

### Overall label
- PARTIALLY OPERATIONAL / VERIFICATION INCOMPLETE FOR 1421 (integrity+processes OK; neural end-to-end unproven on 1421; historical 1410 shows critical neural-turn failure)

## 13. Evidence artifacts

### inspected_paths
- `/data/app/~~vHC5Ly1Wr8oxKGj2mwBm-w==/ai.friday.assistant-aT9wTJvlnU57XPLybw0_hw==/base.apk (hash only)`
- `/sdcard/Download/friday-signed-release-1421/Friday/Friday/mobile/app/build/outputs/apk/release/app-release.apk`
- `/sdcard/Download/friday-signed-release-1421/_temp/friday-release-metadata.json`
- `/sdcard/Download/friday-signed-release-1421/_temp/friday.apk.sha256`
- `/sdcard/Download/Friday-Knowledge-Base/* (stale 1410 KB)`
- `/sdcard/Download/friday-device-report*.json (historical 1410)`
- `/sdcard/Download/friday-incident-*.json (historical 1410)`
- `/sdcard/Download/friday-session-facts.md (historical)`
- `/sdcard/Download/Qwen3-0.6B-Q4_K_M-reasoning.gguf (hash verified)`
- `/data/user/0/ai.antigem/files/home/projects/_pkg.txt (dumpsys package capture)`
- `/data/user/0/ai.antigem/files/home/projects/_dumpsys_activity.txt`
- `/data/user/0/ai.antigem/files/home/projects/audit/dumps/*`
### commands_used
- `dumpsys package ai.friday.assistant`
- `dumpsys activity / activities / services / processes`
- `dumpsys appops --package ai.friday.assistant`
- `dumpsys deviceidle`
- `dumpsys notification`
- `dumpsys battery / thermalservice / meminfo ai.friday.assistant`
- `dumpsys voiceinteraction`
- `settings get secure enabled_notification_listeners/assistant/voice_interaction_service/enabled_accessibility_services`
- `logcat -d -t 200 --pid=17701`
- `sha256sum (installed base.apk and release apk)`
- `unzip -l/-p (APK inspection)`
- `getprop (device identity)`
- `python3 (JSON parsing / APK signing block attempt)`
### blocked_commands_or_areas
- `Direct app-private storage inspection (/data/data/ai.friday.assistant) - permission denied`
- `apksigner/keytool - not available`
- `adb - not available`
- `UI automation / screen capture / tap/input - not available`
- `Force-stop/start/model-load/conversation injection - prohibited by safety rules`
- `Network disable/airplane mode - prohibited by safety rules`

---
*End of audit. Read-only investigation; no app/settings/data modifications performed. No secrets/private message bodies exposed.*
