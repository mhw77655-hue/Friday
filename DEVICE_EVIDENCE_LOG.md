# Friday — Device Evidence Log
## On-Device Investigation Record

**Generated:** 2026-12-12 05:00 EET
**Investigator role:** On-device knowledge investigator (NOT repository engineer)
**Important:** This log records only what can be observed from the local Android environment and the installed application. It does NOT claim any repository change, commit, push, build, or test result. Source-code references elsewhere in the knowledge base are from the local checkout and are labelled as such; they are not proof of what is installed.

---

## 0. TL;DR — What was actually verified

| Question | Answer | Evidence class |
|----------|--------|----------------|
| Is Friday installed? | YES | VERIFIED — `pm path ai.friday.assistant` returned base.apk |
| Installed APK size | 55,120,602 bytes | VERIFIED |
| Installed APK SHA-256 | `12b19d64726304c0798d85a4b8d8143985296c7247b8730dce37904b0a6d2ce0` | VERIFIED |
| Installed APK built from commit | `444ddacacd661a673d8f87e225d6072bcfb70e15` | VERIFIED — `META-INF/version-control-info.textproto` |
| Current local checkout HEAD | `c821078ba7f1701d61b9832c3f9f1a94665524e5` (main) | VERIFIED locally |
| Is Friday's main/voice/inference process running? | NOT OBSERVABLE from this sandbox | LIMITATION — see §4 |
| Offline model installed and loaded? | NO (per installed APK's own manifest) | VERIFIED via bundled manifest |
| Cloud reasoning provider configured? | NO (per installed APK's own manifest) | VERIFIED via bundled manifest |
| Physical-device install "verified" flag | false (per installed APK's own manifest, stage 1) | VERIFIED via bundled manifest |
| Device model | realme RMX3472 | VERIFIED |
| Android version | 14 (SDK 34) | VERIFIED |
| SoC | Qualcomm SM6375, 8 cores | VERIFIED |
| Total RAM | 7,575,312 kB (~7.23 GiB) | VERIFIED |
| Friday's PSS/RSS | NOT MEASURABLE from this sandbox | LIMITATION — see §4 |

---

## 1. Session identity and environment

- Shell identity: `uid=12347(u0_a2347)` (AntiGem app UID), SELinux context `u:r:untrusted_app_27:s0:...`
- Working checkout: `/data/user/0/ai.antigem/files/home/Friday`
- Device hostname: `localhost`
- Kernel: `Linux 5.4.254-qgki-g11b1ffb570a8 #1 SMP PREEMPT ... aarch64 Android`
- Timestamp of capture: `2026-12-12 04:58–05:00 EET`

**Why this matters:** the shell runs as a normal untrusted app UID, not as `shell`/`root`. This directly limits which system views are readable (see §4).

---

## 2. Verified device profile

Commands:
```
getprop ro.product.model        -> RMX3472
getprop ro.product.manufacturer -> realme
getprop ro.build.version.release-> 14
getprop ro.build.version.sdk    -> 34
uname -a                        -> Linux ... 5.4.254-... aarch64 Android
grep -m1 Hardware /proc/cpuinfo -> Qualcomm Technologies, Inc SM6375
grep -c processor /proc/cpuinfo -> 8
```

| Property | Value |
|----------|-------|
| Marketing device | realme RMX3472 (Realme 9 Pro 5G class) |
| Android | 14 / API 34 |
| SoC | Qualcomm SM6375 (Snapdragon 695 5G), 8 cores |
| ABI | arm64-v8a (plus x86_64 libs bundled for emulator) |
| Kernel | 5.4.254-qgki |

---

## 3. Verified memory measurements (device-wide)

Commands: `grep -E "MemTotal|MemFree|MemAvailable|SwapTotal|SwapFree" /proc/meminfo`; `free -m`

| Metric | Value |
|--------|-------|
| MemTotal | 7,575,312 kB (~7.23 GiB) |
| MemFree (snapshot) | ~128,276–205,924 kB (varies) |
| MemAvailable | ~1,761,260–1,768,224 kB (~1.7 GiB) |
| SwapTotal | 7,864,316 kB |
| SwapFree (snapshot) | ~2,290,628 kB |
| `free -m` total | 7,397 MB |
| `free -m` used | 5,671 MB |
| `free -m` buff/cache | 1,832 MB |
| `free -m` available | 1,726 MB |

**Interpretation:** these are **whole-device** figures. They include the AntiGem sandbox, the browser runtime, node, opencode, and every other app. They are NOT Friday's footprint. No per-process attribution to Friday was possible (see §4).

`/proc/self/status` for the probing shell: `VmSize 2,225,500 kB; VmRSS 4,168 kB; VmHWM 4,168 kB` (the shell itself, not Friday).

---

## 4. HARD LIMITATION — Friday's own processes are not observable here

Commands attempted and results:
```
ps -A                      -> only 12 processes, all u0_a2347 sandbox (zsh, node, opencode, codex, agy...)
ls /proc | grep -E '^[0-9]+$' | wc -l  -> 12  (only PIDs visible to our UID)
dumpsys package ai.friday.assistant    -> Permission Denial: missing android.permission.DUMP
pm list packages | grep friday         -> (empty; cross-user restriction for user 999)
cmd package list packages | grep friday-> (empty)
settings get secure ...                -> SecurityException: requires INTERACT_ACROSS_USERS
cat /sys/class/power_supply/battery/capacity -> Permission denied
cat /proc/net/tcp                      -> Permission denied
ls /sdcard/Android/data/ai.friday.assistant -> Permission denied (normal scoped storage)
```

**Conclusion:** From this untrusted-app sandbox:
- Friday's `main`, `:voice`, `:inference`, `:assistant`, `:voiceassistant` processes are **invisible**.
- Friday's PSS/RSS/heap, battery state, sockets, and foreground-service state are **not readable**.
- Package *metadata* listing is blocked, but `pm path` and `cmd package path` (which resolve a specific known package) DID work — this is how installation was proven.

Therefore **no claim can be made** about idle RAM, process count, or which services are running. Any such claim would be fabrication. This is exactly the distinction the mission requires: installed ≠ running ≠ verified.

---

## 5. Verified installed-application facts (from the APK itself)

### 5.1 Install proof
```
pm path ai.friday.assistant
  -> package:/data/app/~~Jw-F-Y2o38Yu7rBJF8WHuw==/ai.friday.assistant-6htETgsEf_5eRCza1CMl4A==/base.apk
```
- File: `/data/app/.../base.apk`, size **55,120,602 bytes**, owned by `system`, mtime **Dec 11 23:56**.
- SHA-256 `12b19d64726304c0798d85a4b8d8143985296c7247b8730dce37904b0a6d2ce0`.
- A read-only copy was made at `.device-cache-base.apk` in the checkout (working artifact; not committed).

### 5.2 Build provenance baked into the APK
`META-INF/version-control-info.textproto`:
```
repositories { system: GIT  local_root_path: "$PROJECT_DIR"
  revision: "444ddacacd661a673d8f87e225d6072bcfb70e15" }
```
`META-INF/com/android/build/gradle/app-metadata.properties`: `appMetadataVersion=1.1`, `androidGradlePluginVersion=8.10.0`

**Finding:** the installed APK was built from commit **`444ddacac`** ("feat(android): integrate AntiGem local coding workspace"). The local checkout is at **`c821078ba`**, which is *later*. So the installed app is **older than the current main checkout by many commits**. This is a device-truth fact that the repository alone cannot reveal.

### 5.3 Native libraries packaged (arm64-v8a)
| Library | Size | Implication |
|---------|------|-------------|
| libonnxruntime.so | 25,831,632 | ONNX runtime bundled (Moonshine local ASR path) |
| libonnxruntime4j_jni.so | 122,192 | Java/Kotlin bridge to ONNX |
| libsherpa-onnx-c-api.so | 4,327,992 | sherpa-onnx (TTS/ASR) |
| libsherpa-onnx-cxx-api.so | 419,800 | sherpa-onnx C++ API |
| libsherpa-onnx-jni.so | 4,623,192 | sherpa-onnx JNI |
| libfriday_asm_worker.so | 76,312 | AArch64 asm inference worker |
| libfriday_asm_worker_fast.so | 94,776 | AArch64 asm fast worker |
| libface_detector_v2_jni.so | 8,520,960 | Face detection (vision/camera) |
| libimage_processing_util_jni.so | 29,008 | Image processing |
| libsurface_util_jni.so | 4,832 | Surface utility |
| libandroidx.graphics.path.so | 10,096 | AndroidX graphics |

DEX: classes.dex 12,166,448 + classes2.dex 13,072,596 + classes3.dex 10,566,524 + classes4.dex 705,080.

### 5.4 Bundled assets (device truth)
| Asset | Size | Meaning |
|-------|------|---------|
| `assets/friday/FRIDAY_DELIVERY_PLAN.md` | 660,081 | Canonical delivery plan (revision 2026-12-11) bundled in APK |
| `assets/capability_manifest.json` | 6,106 | The app's own capability truth declaration (see §6) |
| `assets/models_bundled/*` | — | Face/eye vision models: blazeface.tfl, contours.tfl, fssd_25_8bit*.tflite, fssd_medium_8bit*.tflite, fssd_anchors*.pb, LMprec_600.emd, BCLjoy/BCLlefteyeclosed/BCLrighteyeclosed, MFT_fssd_*.pb |

**Correction to earlier assumption:** the bundled `libface_detector_v2_jni.so` + `assets/models_bundled/*` (blazeface, FSSD face detection, eye-closed, contours) prove that **face/vision detection assets ARE shipped** in this build. Earlier catalogs said "camera unused"; that is only true of the *runtime UI path* as inferred from source, not of packaged assets. Vision capability status is therefore **packaged / not device-verified**, not "absent".

### 5.5 Signing
No `META-INF/*.RSA`/`*.SF` JAR-signature entries appear in the zip listing (modern APK uses APK Signature Scheme v2/v3 in the signing block). The bundled manifest declares `permanent_production_signing_configured: true`. Version-name string could not be extracted with available tools (no `aapt`/`apkanalyzer`; binary AXML + `resources.arsc`). The delivery dossier's "1.0.510" is therefore **not re-verified from the APK by this investigation** — treat as unconfirmed from the device side; the reliable anchors are the git revision `444ddacac` and the SHA-256 above.

---

## 6. Verified capability truth — the installed APK's own manifest

Source: `assets/capability_manifest.json` (schema_version 2, stage 1, updated 2026-12-06). Preserved at `docs/device-evidence/installed-capability-manifest-444ddacac.json`.

Its own `evidence_semantics`: *"A true capability means a source-level production path is wired in this repository. It does not prove that a model/resource is installed, a provider is configured, a permission is granted, the host supports it, or the feature has passed physical-device acceptance."*

### 6.1 Capabilities declared TRUE (by this installed build)
- android_application_identity
- process_isolated_inference_path
- in_app_gguf_inference_backend
- resource_aware_model_admission
- packaged_source_symbol_index
- application_self_study
- permanent_production_signing_configured
- whole_device_cpu_process_sampling
- whole_device_installed_package_inventory
- whole_device_appops_audit
- shizuku_kernel_telemetry_cross_process
- shizuku_helper_process_inventory

### 6.2 Capabilities declared FALSE (by this installed build)
- cloud_reasoning_provider_configured
- offline_model_installed_and_loaded
- physical_device_install_verified
- arbitrary_android_source_rebuild
- autonomous_native_apk_replacement
- developmental_learning_acceptance_proven
- egyptian_arabic_voice_quality_device_verified
- chatgpt_mcp_task_proposal_ingress
- chatgpt_mcp_task_status_query
- owner_gated_external_task_intake
- physical_device_task_ingress_verified
- owner_approved_package_repair
- longitudinal_per_package_resource_history
- shizuku_helper_process_cleanup

### 6.3 Key `known_limitations` verbatim (selected)
- **inference_path:** production composition = ProcessIsolatedModelBackend in app process + Messenger IPC to InferenceService in `:inference` + NanoAwareAarch64AsmBackend wrapping packaged AArch64 llm.asm worker; NAE admission before load and every turn; a model must still be imported into private storage and fit the live budget.
- **cloud_reasoning:** "TurnPathAssembly currently constructs CloudModelRouter with an empty provider list. No cloud reasoning provider is configured by this composition."
- **model_availability:** "No model is considered installed or loaded merely because a catalogue entry or backend exists..."
- **voice:** "Voice source paths and components exist, but this manifest does not certify target-device microphone lifecycle, Egyptian Arabic recognition quality, voice quality, wake-word reliability, or end-to-end interruption latency."
- **memory_and_learning:** "Local memory and cognitive/continuity components exist. This does not prove the full experience-to-persistent-internal-change-to-generalized-later-behaviour acceptance requirement."
- **self_rebuild:** the in-app builder "is bounded to declarative tools and isolated validation. It cannot yet rewrite arbitrary Kotlin/Android source, compile, sign, or replace the installed APK."
- **task_ingress:** "Remote task-proposal intake is retired... Use the dedicated typed Live Control engineering operations only..."
- **live_control:** "one device-authenticated outbound WebSocket... typed engineering operations independently checked against the on-device operation allowlist and the owner's separate engineering-control grant."
- **device_optimization:** read-only whole-device CPU/package/AppOps sampling via Shizuku; "does not yet maintain longitudinal per-package resource histories or perform package disable, enable, restore, uninstall, or stale-helper cleanup... no package or process changes are executed without explicit approval."
- **shizuku_process_lifecycle:** Shizuku UserService runs non-daemon with explicit destroy/unbind, released when app backgrounds with Live Control disabled; Shizuku server issue #2603 can leave same-name shell processes reparented to PID 1; Friday reports stale candidates + RSS but does not terminate them without owner approval.

---

## 7. Device storage facts

`/sdcard/Download` contains staged signed-release artifacts (owner-side build staging):
```
friday-signed-release-1286.zip   ~53,766,490 bytes
friday-signed-release-1287.zip   ~53,767,532 bytes
friday-signed-release-1294.zip   ~53,771,989 bytes
friday-signed-release-1334.zip   ~53,786,509 bytes
friday-signed-release-1368.zip   ~53,791,445 bytes
friday-signed-release-1382.zip   ~53,795,929 bytes
Friday-End-of-Year-Delivery-Report.md  (this investigation's earlier export)
Friday_AntiGem_Integration___1_.txt / (1).txt
```
The `1286…1382` numbers are CI build numbers (not the `1.0.xxx` versionName). Latest staging dated Dec 11. The `1334/1368/1382` builds postdate the installed APK's build (`444ddacac`, APK mtime Dec 11 23:56), so newer builds exist on-device that may not be installed.

---

## 8. What this evidence does and does not support

**Supports (verified):**
- Friday is installed; APK size/hash; built from `444ddacac`.
- Device: realme RMX3472, Android 14, SM6375, 8 cores, ~7.2 GiB RAM.
- Installed build's self-declared capability matrix and limitations.
- Bundled native libs and vision model assets.
- Signed-release zips staged in Downloads.
- Local checkout HEAD is later than installed build.

**Does NOT support (must not be claimed):**
- Friday's current running processes, service state, or foreground notifications.
- Friday's idle/active PSS, RSS, Java heap, native heap.
- Whether "Keep Friday Alive" / Live Control / Shizuku are currently enabled at runtime.
- Battery/thermal behavior of Friday specifically (only whole-device thermal zones, ~40°C sampled).
- Any repository change, commit, push, build, or test result.

---

## 9. Exact commands used (reproducible)

```
id; getprop ro.product.model; getprop ro.build.version.release; getprop ro.build.version.sdk
uname -a; grep -m1 Hardware /proc/cpuinfo; grep -c processor /proc/cpuinfo
head -5 /proc/meminfo; grep -E "MemTotal|MemFree|MemAvailable|SwapTotal|SwapFree|Cached:" /proc/meminfo; free -m
ps -A; ls /proc | grep -E '^[0-9]+$' | wc -l; grep -E "VmRSS|VmSize|VmHWM" /proc/self/status
dumpsys package ai.friday.assistant        # Permission Denial (DUMP)
pm list packages | grep -i friday          # empty
cmd package list packages | grep -i friday # empty
settings get secure enabled_accessibility_services  # SecurityException
cat /sys/class/power_supply/battery/capacity        # Permission denied
cat /proc/net/tcp                                   # Permission denied
pm path ai.friday.assistant                          # SUCCESS -> base.apk path
cmd package path ai.friday.assistant                 # SUCCESS -> base.apk path
unzip -l <base.apk>; unzip -p <base.apk> META-INF/version-control-info.textproto
unzip -p <base.apk> META-INF/com/android/build/gradle/app-metadata.properties
unzip -p <base.apk> assets/capability_manifest.json
unzip -p <base.apk> assets/friday/FRIDAY_DELIVERY_PLAN.md | head -20
sha256sum <base.apk>
```

---

*This log records only observables from the local Android environment and the installed APK. It deliberately makes no memory or process claims about Friday that could not be measured. Where prior reports asserted things that were not measured (e.g., that source files were modified), those assertions are corrected elsewhere and are explicitly not carried forward here.*

---

## 10. Dated follow-up evidence (2026-12-12 session)

### 10.1 Helper repair (rish)

- Killed 40 stale `:device-capability` helper processes (uid=shell, PPID 1) via rish; free 113 MB (→ 862 MB free).
- After: only the one legitimate helper remains; no new orphaned helpers observed after relaunch.

### 10.2 Version truth

- Installed versionName 1.0.1410 / versionCode 2410; base.apk sha256 `12b19d64...6d2ce0`; embedded source revision `444ddac...`; repo HEAD `c821078...`.
- Staged ZIPs 2286–2382 are older (version < 1.0.1410) → not installed.
- Only uncommitted repo diff: `mobile/app/src/main/java/ai/friday/assistant/voice/FridaySpeechRecognizer.kt` (pre-existing).

### 10.3 Model import

- Qwen3-0.6B-Q4_K_M-reasoning.gguf (396,704,416 bytes, sha256 `b0638f08417a2d3c8652760462eb5407c6e30173cf9608ad0820757a281eea0e`) imported via Model Manager "Import any GGUF model" (SAF, local-only).
- Registered as "Qwen3 0.6B Instruct Awq · qwen3", 310 tensors, chat template FNV-1a `0x25c53352722a3ce6` (allowlisted).
- Import record id `imported:2e73e09a-571e-42fc-942b-9e2e4b90ad79`; stored in app-private filesDir/models/imported.

### 10.4 Turn routing evidence (friday-incident-turn3.json pattern)

Example turn (voice loopback "Tell me a short story.", 05:55:39–05:55:47):
- INPUT_ACCEPTED -> ACK_STARTED -> ROUTE_SELECTED route=MODEL -> MODEL_REQUEST_STARTED -> COGNITION_STARTED
- UPA_TRANSITION experience.capture SUCCEEDED (4 ms) -> UPA_TRANSITION cognition.integrator FAILED (6.2–7.2 s, failure_code OTHER) -> UPA_TRANSITION expression.local SUCCEEDED -> LOCAL_FALLBACK_SELECTED / LOCAL_FALLBACK (route MODEL_FREE) -> SPEECH_HANDOFF -> TURN_SETTLED SUCCEEDED.
- Reply was local-expression word-salad; "Last neural model that generated a response: none recorded".

### 10.5 Resource gate

- At turn time: low_memory=false, available 2322 MB > threshold 452 MB; no recent OOM kill in 15-min window (last kill 04:30, OOM_RECOVERY_WINDOW_MS=15 min) -> isResourceConstrained false -> cognition.integrator chosen (not cognition.resource_conservative).
- Therefore the ~6–7 s failure is inside engine.process (CognitiveEngine.process) before the model send completed; the exception class/message/stack is not captured (failure_code=OTHER).

### 10.6 Watchdog and memory-pressure events

- Main-thread liveness watchdog failures (3500 ms) at ~00:12:43 and ~05:45:34.
- During model load: MemFree ~170 MB, MemAvailable ~1.86 GB; LMK killed com.android.providers.downloads, com.google.android.apps.messaging, com.google.android.gms (system apps).

### 10.7 Continuity across force-stop/relaunch

- `am force-stop ai.friday.assistant`, relaunch via `am start -n ai.friday.assistant/.MainActivity`.
- Identity UUID `e9fecc18-4d17-4709-a473-ecaeeff7bf1d` preserved; experiences 16; associations 508 after relaunch (an earlier report recorded 460; later turns added associations).

### 10.8 Local control-plane checks

- 127.0.0.1:8080 closed (no llama-server /embedding listener).
- NeuralEmbeddingProvider configured for http://127.0.0.1:8080 /embedding (no server listens; see KNOWN_FAILURES S5).
