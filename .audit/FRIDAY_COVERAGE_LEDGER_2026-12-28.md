# Friday coverage ledger — 2026-12-28

**Audit branch:** `audit/coverage-2026-12-28`  
**Audited main snapshot:** `17ad26f01a2a55b7ab79e8c2b9f7648e19738de1`  
**Repository:** `mhw77655-hue/Friday`  
**Purpose:** record verified coverage, partial coverage, blockers and explicit non-examination. This file is an audit record, not a release approval.

## 1. Repository inventory

| Inventory | Found |
|---|---:|
| Tracked tree paths | 1,988 |
| GitHub Actions workflows | 23 |
| Markdown files | 187 |
| Test-path entries (path/name heuristic) | 638 |
| Kotlin files | 1,217 |
| JavaScript files | 21 |
| MJS files | 8 |
| Python files | 42 |
| Recursive tree response | Complete; not truncated |

A separate source-inventory artifact from CI at `278297c9577a17cae042e9c868ced297600081b0` reported 1,340 code/config files and 241,363 lines, including 663 production Kotlin files. These counts use a different inclusion rule from the repository tree and must not be compared as if they were the same denominator.

### Examined at source level

- `AGENTS.md` (full): direct authorized changes on main; the delivery plan is canonical; preserve approval and security gates.
- `.ralph/FRIDAY_DELIVERY_PLAN.md`: latest sections and relevant sections inspected, but the entire 5,500+ line plan has **not** been read end-to-end.
- `.ralph/VISION.md`, `.ralph/OWNER_WORDS.md`, continuous completion/build/brain briefs: relevant/latest portions inspected; not all historical sections exhaustively reconciled.
- `README.md`, `CLAUDE.md`, `REPO_FACTS.md`, `KNOWN_FAILURES.md`, `UNVERIFIED_CAPABILITIES.md`, `RUNTIME_AND_PROCESS_MAP.md`, `APPLICATION_MAP.md`, `DEVICE_CAPABILITIES.md`, `INTEGRATION_CONFIGURATION.md`, `USER_WORKFLOWS.md`, `SCREEN_AND_SETTINGS_CATALOG.md`: inspected at least their opening content/headings; several remain partial.
- `docs/FRIDAY_AGENT_TASK_RELAY.md`, repository-structure and local-station/cloud-architecture documents, `vault/README.md`, and `vault/RESEARCH_CORPUS_RULES.md`.
- Objective ledger implementation and tests: `ObjectiveExecutionLedgerStore.kt`, its unit tests and repair instrumentation tests.
- Business path: `BusinessLedgerDatabase.kt`, `BusinessSiteArtifactStore.kt`, `BusinessSitePreviewActivity.kt`, `BusinessWorkspaceScreen.kt`, `BusinessShareIntakeActivity.kt`, `BusinessShareIntakeRepository.kt`, `ClaudeCompanion.kt`, business operation instrumentation tests.
- Agent/task path: `FridayAgentTaskRelay.kt`, `AgentTaskReplyStore.kt`, `AgentTaskReplyInboxBridge.kt`, poll worker, relay settings, and relay documentation.
- Model/brain path: `ModelManager.kt`, `TurnPathAssembly.kt`, `FridayEngine.kt`, `CognitiveEngine.kt`, trace/runtime-related source and tests.
- Cloud path: `services/friday-live-control-v2/src/server.js`, engineering command handlers and related tests.
- Build/release path: `mobile/app/build.gradle.kts`, `gradle.properties`, `.github/workflows/build.yml`, release workflow, OmniRoute preparation script, candidate sandbox workflows, REA tools.
- Historical `vault/` directory: README and corpus rules read. It is explicitly a historical Jarvis archive, **not** the active Friday/Obsidian memory authority.

This is targeted examination, not a claim that every source file, package, dependency or test has been audited.

## 2. CI and release evidence

### Verified

- Live Control service workflow run **52241607312** at main commit `10dc47770cabf368be2df56b9adaeca45b9a341a`: **success**.
- Android build run **52241194457** at product source commit `278297c9577a17cae042e9c868ced297600081b0`: **success**.
  - Six JVM test shards passed.
  - Disposable x86_64 emulator instrumentation: 155 tests, 0 failures, 0 errors, 1 skipped.
  - The AArch64 native-worker launch test was skipped because the emulator ABI was x86_64; this is not physical ARM64 acceptance.
  - Debug APK and source/audit artifacts uploaded.
- Python test coverage from that run: 50.19% line coverage and 43.02% branch coverage. This is Python harness coverage, **not** overall Android/Kotlin coverage.
- Android lint from that run: 0 errors, 217 warnings, 5 hints. Warnings have not been blanket-fixed; some synchronous preference commits may be intentional for security-sensitive persistence.
- Production-signed candidate workflow run **52244075602**: **success** for signature, certificate fingerprint, source freshness and APK digest verification.
  - Artifact: `friday-signed-release-1623` (Actions artifact ID `18029511401`).
  - Version: `1.0.3213`, versionCode `4213`.
  - Product source commit embedded in metadata: `278297c9577a17cae042e9c868ced297600081b0`.
  - APK size: 204,872,203 bytes.
  - SHA-256: `dcfd24ba33e6d3774d27a369c6e23702c9ccb469b1132ad2c8bf9b8ad2a3a62e`.
  - Release contains ARM64 only and uses the configured permanent signing certificate.
  - `PUBLISH_RELEASE=false`; signed candidate was **withheld**, not published and not staged for installation.
  - The one-time Live Control recovery publication was also refused by its source-freshness guard because Android product changes existed after the separately approved recovery SHA. A successful step conclusion must not be mistaken for publication.

### Failed or incomplete

- REA candidate contract run **52240237033** failed independent verification: `candidate-friday-assimilation.json` was not staged, and the embedded REA summary lacked canonical `evidence_records`.
- PR #628's exact-head contract run **52240277377** also failed because the summary still lacked canonical evidence records, even though that branch staged the packet. This isolates a second defect in `inspect-candidate-apk.mjs` summary construction.
- The provider-readiness failure that previously prevented REA investigation was repaired: the new run reached provider readiness, executed REA investigation and uploaded evidence. Do not mark the REA pipeline complete until both packet and summary contracts pass.
- Instrumented candidate contract run **52240229794** was still running at the last check; terminal result not recorded here.
- Main CI after merges #625 and #629: pending at ledger creation; exact merged-main result not yet recorded.

## 3. Merged work verified live

- PR #503, #504, #606, #607, #610, #621, #622, #624 and #198 were confirmed merged.
- PR #625 merged as `46ec1e0149bdceb48a5e38164f89b41a92aee4eb`: scheduled six-hour reconciliation of missed workflow failures, metadata-only issue packets, deduplication, and no owner-heartbeat/absence escalation.
- PR #629 merged as `17ad26f01a2a55b7ab79e8c2b9f7648e19738de1`: Builder selects the fixed instrumented sandbox only when exact failed job/step evidence identifies an emulator/instrumentation failure; other failures remain on the debug profile.
- PR #197 closed unmerged; PR #198 merged.
- PR #627 closed unmerged because it introduced a separate consumer-council transcript/timeline authority. Do not revive that architecture. Reuse the canonical task/evidence model.

## 4. Open work and merge constraints

- **PR #523:** do not merge until the Q8_0 memory-accounting undercount is fixed and independently verified.
- **PR #556:** open draft and not mergeable at last inspection. Do not merge wholesale: branch is stale and its broad GitHub REST approach and outdated companion changes require reconciliation. Port only verified, needed improvements.
- **PR #577:** static website QA and artifact hardening; branch CI passed, but not integrated into current main.
- **PR #578:** business operator/legal delivery-gate documentation; not integrated.
- **PR #579:** outbound-contact consent gate; branch CI passed, but not integrated.
- **PR #595/#596:** open draft collaboration/consumer relay proposals; do not create another transcript store.
- **PR #608:** closed unmerged; failure reconciliation work was superseded by #625.
- **PR #619:** open, draft/mergeability needs recheck; do not assume its branch is needed merely because a related setting test exists on main.
- **PR #628:** open and failing the REA evidence contract; repair before considering merge.
- **PR #629:** merged.
- The latest main snapshot at this ledger creation is `17ad26f01a2a55b7ab79e8c2b9f7648e19738de1`.

## 5. Production and architecture findings

1. **Business draft flow exists in production source.** Claude can create a local draft site without inventing a public URL; owner UI and MCP manifest were updated. Service CI and Android/emulator CI passed for that slice. It is not the complete business workflow.
2. **Confirmed inbox-media path mismatch:** `BusinessLedgerDatabase.addInboxMedia` records canonical files under `business-media` as absolute paths, while current `BusinessSiteArtifactStore.copyInboxMedia` resolves them under `business-inbox`. The existing share-intake-to-site attachment path is therefore not trustworthy. PR #556/#577 contains a candidate correction; add a regression test and port the verified fix.
3. **Static website QA is missing from current main path.** PR #577 has a deterministic local HTML/CSS audit and preview report. It must be integrated with the current local-draft operation and tested; do not describe static checks as real browser or deployment QA.
4. **Outbound contact needs an owner-recorded consent gate.** Current main must not allow a model to self-certify permission. PR #579 contains a consent record, revocation/recheck and UI gate; reconcile with the local-draft code and integrate with tests. Legal sufficiency remains an owner/professional determination, not an AI assertion.
5. **Shared agent collaboration must reuse the canonical ObjectiveExecutionLedgerStore and LocalTaskInbox.** Issue #186 rejects a separate chat transcript/timeline authority. GitHub public relay is only for public task metadata; it must not carry private phone snapshots or the live Obsidian vault.
6. **Antigravity is not yet a registered Friday Builder resource.** The right design is a provider-authenticated, pull-based MCP worker adapter that claims existing Friday tasks and returns proposals/evidence to the canonical task inbox. It must not introduce a second task database or grant unrestricted production authority.
7. **Obsidian access is not provider-neutral yet.** Claude-specific `claude.obsidian.*` operations exist behind their own policy. The current ChatGPT Live Control tool surface does not expose those operations. The active SAF-selected vault was not inspected through this ChatGPT tool surface. The repo's `vault/` folder is historical, not a substitute.
8. **Distillation remains design-only.** Record observable tool/action/observation/outcome traces and verified corrections, not hidden chain-of-thought. No specialist has been trained or evaluated in this audit.
9. **APK size is a material delivery cost.** The signed ARM64 candidate is ~205 MB; `assets/omniroute-runtime.zip` alone is 131 MB, and `libnode.so` is the largest native library. The preparation script already removes upstream docs and many desktop/dev payloads. Investigate a signed, hash-pinned, Wi-Fi/owner-approved on-demand runtime asset or a demonstrably smaller OmniRoute runtime; preserve offline fallback and verify all routes before splitting.
10. **The current signed candidate is not the final integrated update.** It contains the local business draft slice and current source commit, but not the outstanding QA/consent/REA/agent-gateway/physical acceptance work. Do not publish or ask the owner to install it.

## 6. Private runtime inspection

A connected phone was inspected through the authorized Live Control snapshot and typed read-only diagnostics. Detailed device identifiers, version, memory, crash records, model state and voice counters are deliberately **not copied into this public audit branch**. The inspection found material runtime blockers: no neural model admitted, Builder has no available execution resource, platform speech-recognition errors and historical native process crashes. The full private telemetry should remain in the device's private evidence store.

Tablet physical state and acceptance were **not examined** in this audit. No physical tap/type/swipe/scroll acceptance is claimed.

## 7. Public evidence and privacy review

The public repository contains multiple root-level device/incident diagnostic reports. Their privacy flags exclude conversation text, transcripts, audio and credentials, but they still contain device/runtime/resource/process/failure metadata. Raw contents are intentionally not reproduced here. Review whether these reports belong in a public repository and prevent future unredacted device snapshots from being committed. Removing current copies would not erase Git history.

## 8. Coverage status

| Area | Status | Reason |
|---|---|---|
| Repository tree and top-level inventory | **Examined** | Complete recursive tree, 1,988 paths |
| Core project instructions | **Examined** | AGENTS.md read fully |
| Canonical delivery plan | **Partial** | Relevant/latest sections inspected; not end-to-end |
| Other plans/specs/objective files | **Partial / not examined** | 187 Markdown files; only targeted documents read |
| CI workflow inventory | **Found; partial** | 23 workflows found; selected critical workflows and runs examined |
| Recent CI runs/artifacts | **Partial** | Build, release, Live Control, candidate REA and selected PR exact-head runs examined; not every run/artifact |
| PRs/issues/comments | **Partial** | Critical delivery, builder, REA, business and council items examined; not all 51 open PRs or all historical comments |
| Production Kotlin inventory | **Found; partial** | 663 production Kotlin files in CI audit; 155 lacked a heuristic test-path match (not proof of no tests) |
| Dependency/license/security audit | **Not examined** | Full SBOM, license and transitive dependency review remains |
| Repository history/size/bloat | **Not examined** | No complete history or object-store analysis |
| Connected phone | **Examined privately** | Detailed telemetry intentionally withheld from public ledger |
| Connected tablet | **Not examined** | No verified tablet session/evidence |
| Active Obsidian SAF vault | **Not examined** | Current ChatGPT tool surface lacks the Claude-only vault status/read tools |
| Railway/Supabase live service state | **Not examined** | No fresh provider-side inspection in this audit |
| Physical acceptance | **Not examined** | Emulator evidence only; no real-device action test |
| Production signed candidate | **Examined** | Signature/digest/source metadata verified; candidate withheld from publication |

## 9. Next execution order

1. Repair the REA evidence contract: stage the assimilation packet, add canonical evidence records/refs to the summary, and allow the app's evidence store to accept a strictly validated Android candidate packet without granting execution authority.
2. Port business artifact hardening/static QA and fix the inbox-media path with regression tests.
3. Integrate owner-recorded contact consent/revocation gates and update the business operator skill.
4. Add the provider-authenticated Antigravity/Claude/Gemini/ChatGPT worker gateway on the existing task/evidence model; expose scoped Obsidian knowledge access through Friday, not direct vault credentials.
5. Diagnose voice fallback and local-model admission from measured device constraints; do not lower memory safety reserves without device evidence.
6. Reduce OmniRoute APK footprint with a measured, hash-pinned optional runtime strategy.
7. Verify Tab A7 pairing and physical controls, then run real phone ARM64 acceptance.
8. Produce one final signed release from the fully integrated source, verify monotonic versionCode and digest, stage it, and only then request installation/physical acceptance.

**No completion claim is made for any item marked partial, not examined, blocked or pending.**
