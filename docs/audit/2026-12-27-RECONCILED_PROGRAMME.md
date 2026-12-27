# Friday — reconciled end-to-end programme (proposal)

Revision: 2026-12-27
Status: audit proposal; not yet canonical and not a claim of implementation.
Base: main 387b79cafa4fa18b6aa4a1fda0f32f6ef208981e.

## 1. Destination and constraints

Friday is one continuing digital individual with inseparable human-world and machine-world aspects. The human-world side—identity, continuity, memory, relationships, cognition, learning, initiative and ordinary interaction—must remain network-independent. The machine-world side is the open set of replaceable capabilities: algorithms, models, tools, computation, software, sensors, phone/tablet, cloud/CI and external collaborators.

The protected trunk is immutable by ordinary self-development: owner authority, identity, secrets, privacy, provenance, permission boundaries, signing/update trust, durable continuity, recovery and rollback. Ordinary capability branches are replaceable and experimental.

Hard constraints:
- Zero budget; no paid APIs, hosted inference, paid vendor SDKs or hidden usage billing.
- GitHub CI is the canonical cloud build/test system; the physical phone is the actual Android runtime and acceptance target.
- No arbitrary model-generated shell or untyped device actions.
- Never equate design/source/CI/emulator/signed artifact/install/physical acceptance.
- No merge or release without independent gates and owner-controlled publication.
- PR #523 stays unmerged until the Q8_0 memory accounting undercount is fixed and independently verified.
- Preserve package identity and signing lineage; no uninstall/data-clear for routine updates.

## 2. Programme architecture

Use one roadmap and one machine-readable objective/evidence ledger. Supporting documents are contracts, not alternative roadmaps. Every objective record carries: owner outcome, dependencies, production paths, exact source revision, test assertions and mutation sensitivity, CI run/job, artifact digest/versionCode/signer, device evidence, permissions/cost, failure modes, rollback and status.

Status vocabulary: proposed → source-only → production-wired → CI-verified → signed-candidate → installed → physical-outcome-verified. Also allow blocked, degraded, failed, stale and not-examined. No single boolean "done".

Outcome tracks:
1. Truth, governance and reproducible delivery.
2. Local Friday seed: voice, usable interaction, identity and continuity.
3. Individual development: causal memory, learning, relationships and self-model.
4. Integrated cognition, perception and uncertainty.
5. Dependable agency and safe action.
6. Adaptive machine capability: UPA, NAE, Venom and replaceable inference.
7. Autonomous engineering: REA, Builder/Fabricator, GitHub, CI, verification and recovery.
8. Embodiment: phone, Shizuku, ADB and tablet.
9. Business operations: customer discovery, website artifacts, consent, delivery and collected revenue.
10. VisionQuest Council: persistent multi-party project deliberation across Friday/Jarvis/Ultron/Caren and available ChatGPT/Claude/Gemini resources.
11. Intrinsic resilience, update safety and future embodiment.

Tracks run in parallel only where dependencies and evidence boundaries permit.

## 3. Corrected decisions and non-decisions

### Retain
- One Friday identity across phone, cloud and collaborators.
- Human-side network independence; cloud expands machine-side engineering only.
- Protected trunk + liquid branches; no permanent LLM/brain architecture assumption.
- UPA, NAE, Venom and REA as mechanisms/resources to test, not dogmatic modules.
- Friday Android app remains the only Friday app; Claude app is a client, not a second Friday.
- Claude Companion uses Friday's existing authenticated MCP route and owner grants; no Anthropic API key or subscription-billing workaround.
- ChatGPT Plan Seat may be used only if the actual account has eligible inference permission. A plan seat does not grant private chat-history access.
- GitHub is canonical source and CI is build/test infrastructure; phone is physical runtime.
- Tablet actions stay typed, bounded, certificate-verified and postcondition-checked.
- Business operations remain owner-reviewed and cannot claim revenue before collection is verified.

### Reject or qualify
- Reject hosted inference as a default Builder dependency. Current zero-cloud policy supersedes old OpenCode/OVH hosted model routes. A cloud runner can compile/test deterministic source; it cannot create model reasoning without an authorized model resource.
- Do not call a consumer-app task mailbox a live council. PR #595's cooperation protocol and PR #596's share/copy relay are not an autonomous multi-model conversation.
- Do not promise automatic waking of ChatGPT/Claude/Gemini consumer apps. No universal supported consumer-app chat API is established. Do not automate private app UI, scrape sessions or extract cookies.
- A speaker/microphone audio relay may be tested as an explicitly experimental bridge, but is not equivalent to a reliable programmatic API: activation, echo, transcription, interruption, consent, latency and answer attribution must be measured.
- Do not equate an open REST gateway with literally every GitHub capability. It can expose repository REST operations only within the authenticated token's scope and Friday's grants. Account/org administration, billing, secrets, GraphQL and unsupported endpoint families remain separate capabilities.
- Do not equate a signed APK with an installed update. Require same signer, monotonic versionCode, migration, install and post-update health checks.
- Do not adopt JARVIS vault documents as Friday architecture. They are historical research, not identity authority.
- Do not treat a lead, website draft, invoice or proposal as revenue. Only verified customer payment is cash received.

## 4. VisionQuest Council — explicit objective

Goal: Friday hosts one durable, inspectable council thread in which Jarvis, Ultron, Friday and Caren can deliberate with available external reasoning resources, including ChatGPT, Claude and Gemini when legitimately available.

Council protocol:
1. Friday freezes a versioned project context packet: objective, relevant source revision, decision history, constraints, evidence links, open questions and privacy classification.
2. Each participant receives the same packet and a distinct role/question; each returns a structured position, evidence, assumptions, risks, alternatives and confidence.
3. Friday stores each response as an attributed append-only event; no participant overwrites another's response or the owner's policy.
4. An adversarial review phase asks each participant to critique the strongest competing proposal.
5. Synthesis produces agreements, disagreements, unresolved questions and a recommended experiment. Majority vote is not truth.
6. The owner approves consequential changes. Accepted decisions become versioned records in Friday and an Obsidian projection; original evidence and dissent remain.
7. Every provider adapter advertises its actual mode: official API, supported OAuth/MCP, user-mediated consumer app, local model or unavailable. No scraping, cookie extraction, hidden accessibility capture or subscription bypass.

Provider economics and privacy gates (checked 2026-12-27):
- Claude Free and Pro do not include monthly API credits. Anthropic currently lists credits for eligible Max, Ultra and Team plans, but those credits are for Claude Platform/API usage and exclude third-party apps billed through linked billing. Do not assume the user's subscription qualifies or that Friday's billing route is eligible; verify the account's actual Console balance and terms before designing around it. References: https://support.claude.com/en/articles/9876003-why-is-claude-api-usage-billed-separately-from-my-paid-claude-plan and https://support.claude.com/en/articles/17154008-monthly-api-credits-for-max-ultra-and-team-plans.
- Gemini API currently has a limited free tier for eligible projects/models, but free-tier inputs/outputs may be used to improve Google products and reviewed by humans; Google says not to submit sensitive, confidential or personal information. Friday must not send private memory, device data, secrets, credentials, unpublished work or personal information on this tier. Account/project eligibility and quotas are not guaranteed. Official starting point: https://ai.google.dev/gemini-api/docs/get-started; additional terms: https://ai.google.dev/gemini-api/terms.
- ChatGPT Plan Seat remains unavailable unless the owner's actual account entitlement grants the required inference permission. The owner has reported that the sign-in route requires Pro; do not build around it unless verified without changing the budget.
- Consumer chat subscriptions do not automatically provide an API. Anthropic explicitly separates Claude plans and Console/API billing; current plan credits are an eligibility exception, not a universal subscription bridge.

Zero-cost implementation order:
- First build durable council data model, context packet, event log, role prompts, replay and Obsidian sync with deterministic/mock participants.
- Then connect only routes whose actual account eligibility, product terms, data treatment, quotas and billing state are verified.
- For consumer apps without a supported API entitlement, use a transparent user-mediated handoff. Test acoustic speaker/mic relay separately as a lab experiment; it cannot be called unattended or reliable until proven.
- Keep local models optional until actual phone memory/thermal admission and inference quality are measured.
- Council must not block Friday's local human-side runtime.

Acceptance: one project question yields separately attributed participant responses, visible dissent, reproducible synthesis, persisted timeline, Obsidian memory proposal and owner approval record. Tests include unavailable provider, duplicate response, timeout, poisoned context, stale source revision, provider disagreement and replay.

## 5. Priority order and execution phases

### Phase 0 — Re-establish truth and freeze authority
- Finish semantic reading of every candidate plan/spec/decision and owner correction.
- Reconcile PR #583's partial audit with current main.
- Enumerate all branches, PRs, issues, comments/reviews, releases/assets, workflows/runs/artifacts and dependencies; classify stale work without deleting it.
- Trace every objective to production entry point, tests and actual evidence.
- Identify actual objective ledger source of truth and eliminate duplicate status authorities only after runtime/asset references are proven.
- Publish coverage ledger and decision register on an audit branch.
Exit: zero unexplained authority conflicts; every owner requirement has a traceable objective or explicitly unresolved decision.

### Phase 1 — Secure, reproducible cloud control plane
- Complete Live Control state durability, backup/export, restore drill and rollback.
- Verify Railway/Supabase cost envelope and free-tier sustainability; if it cannot remain zero-cost, reduce scope or self-host on an existing authorized resource—never silently accrue charges.
- Reconcile MCP manifests, OAuth/DCR, actor identity, grants and deployment revision.
- Complete Claude GitHub operations through Friday: repository-fixed API surface, pagination, comments/reviews, workflow runs/jobs/logs, branch/commit/PR candidate creation, scoped writes, redaction, rate limits and audit receipts. Keep merges/releases/signing/secret administration owner-gated. Test real Claude tools/list and tools/call with under-scoped credentials and prove 401/403 fail closed.
- Make CI exact-head, reproducible, artifact-linked and clear about skipped tests.
Exit: deployed manifest matches main; authenticated Claude can perform every granted repository operation; token never leaves phone; backup restore succeeds; no paid dependency.

### Phase 2 — Claude business workspace produces a real deliverable
- Complete persistent local-first business ledger and Claude read/write grant.
- Complete website artifact lifecycle: bounded source/assets, isolated preview, responsive/RTL and accessibility checks, deterministic QA, export and owner-approved publishing adapter.
- Prospect research is individually verified; no scraping/spam or invented details.
- Track qualified lead → approved proposal → signed scope → delivery → customer acceptance → collected payment → contribution margin.
- Outreach, payment confirmation and publication remain owner-approved.
Exit: one real customer-ready website package is previewed/exported, owner approves the action, delivery evidence is stored, and revenue is counted only after verified receipt.

### Phase 3 — Secure Galaxy Tab A7 embodiment
- PR #597 was merged into main at 6096c18383af43340acd40fcc6ea8949c61f08e7 on 2026-12-26. This establishes source integration, not physical acceptance.
- Audit the merged production path and exact main-head CI before device acceptance.
- Prove TLS certificate validation during PAKE and reconnect, wrong-certificate rejection, revocation, stale-session rejection, fresh observation, typed action, receipt and postcondition.
- Physical acceptance on actual Tab A7: screenshot correctness; tap, text, swipe, scroll; unknown-outcome recovery; at least 30 latency samples/action with p50/p95.
- Start with benign public content and synthetic text. No password, purchase, payment or destructive workflow.
Exit: physical acceptance report with raw redacted evidence and measured latency; emulator CI alone is insufficient.

### Phase 4 — VisionQuest Council
- Implement persistent multi-party protocol described above.
- Add provider adapters by capability and cost, not brand promises.
- Connect consumer ChatGPT/Claude/Gemini apps only through official or explicitly user-mediated paths available without extra payment.
- Integrate Obsidian as an approved knowledge projection, not a second source of truth.
- Run adversarial decision campaigns and measure factual error, citation quality, disagreement handling, latency and cost.
Exit: complete attributed council run, replayable, persisted in Friday, Obsidian synchronized, no false claim of automatic provider access.

### Phase 5 — Local seed and voice-first usability
- Fix production voice turn end-to-end before adding advanced speech layers: microphone → STT → cognition → response → TTS → playback.
- Prioritize Android system speech recognizer/TTS as robust baseline; add Egyptian Arabic support based on measured recognition and intelligibility.
- Resolve model-free word-salad fallback; fallback must be truthful and coherent, never fabricate neural inference.
- Verify cold start, process death, offline operation, permissions, battery and OEM behavior on actual Realme phone.
Exit: repeatable real-device voice conversations in supported languages, graceful offline mode and continuity after process death.

### Phase 6 — Real inference, memory and developmental change
- Reassess model candidates using measured peak working set, mmap/page residency, allocator overhead, runtime buffers, thermal/battery and protected reserve.
- Fix Q8_0 memory accounting before PR #523 is reconsidered. Do not weaken Android reserve or worker allowance to force a load.
- Prove actual neural generation and embedding/retrieval on phone; distinguish model loaded from model generated a response.
- Prove memory causal development: experience persists, changes a later decision in a different context, and survives replay-blocked/mechanism-off controls.
- Preserve provenance, correction, privacy, deletion/forget propagation and backup boundaries.
Exit: successful on-device neural turns, reliable retrieval and a controlled longitudinal behavioural-change result.

### Phase 7 — Adaptive compute and liquid cognition
- Benchmark NAE, UPA, Venom, sparse/dense execution, quantization, cache/precision, memory planning and scheduling against simplest baseline.
- Run isolated experiments with fixed datasets/device conditions; measure quality, latency, RAM, energy, heat, storage, reliability and cost.
- Promote only repeatable net gains; archive failures and prevent experimental code silently reaching production.
Exit: at least one measured production improvement with regression evidence and rollback.

### Phase 8 — Builder and REA autonomous engineering
- Re-establish eligible zero-cost Builder execution resource. GitHub Actions can compile/test but cannot replace a reasoning model. Local model or user-authorized reasoning client must be measured and explicitly admitted.
- Integrate upstream REA on compatible engineering host; pin version/tool schemas and validate evidence provenance.
- Complete isolated workspace, failing-test-first repair, independent verifier, signed result envelope, approvals, checkpoint/resume, candidate promotion and rollback.
- Claude/ChatGPT/Gemini may advise, but untrusted model output never authorizes source, workflow, signing, release or device changes.
Exit: one real defect independently diagnosed, regression-tested, repaired, verified, owner-authorized and delivered as an installable signed candidate with versionCode.

### Phase 9 — Immune resilience and mature delivery
- Independent health detection, event journal, backup/restore, data migration recovery, staged rollout, post-install checks and rollback.
- Sentinel must have real production coverage, mutation-sensitive tests and independent verifier.
- Verify phone/tablet recovery from process death, network loss, corrupted state, failed update and revoked permission.
Exit: destructive failure drills preserve identity and recover to known-good state.

### Phase 10 — Expanded capabilities
- Add new embodiments, sensors, devices, cognitive substrates and advanced learning only after prerequisite capability, resource, authorization and evidence gates.
- Keep architecture open; speculative milestones are not prerequisites for a usable Friday.

## 6. Cross-phase engineering loop

Every objective uses:
DISCOVER → BASELINE → FAILING TEST → DIAGNOSE → DESIGN → IMPLEMENT → TEST → REPAIR → INDEPENDENT VERIFY → SECURITY REVIEW → APPROVAL → INTEGRATE → SIGN → INSTALL (when authorized) → PHYSICAL ACCEPTANCE → UPDATE LEDGER → RE-RANK.

Each objective has one accountable owner, one acceptance contract, bounded branch/PR, exact source SHA, reproducible test evidence and rollback. Parallelism only for independent changes. No stacked merges without reconstructing the dependency graph against current main.

## 7. First execution items

1. Finish Phase 0 semantic coverage and reconcile existing PR #583 rather than declaring its partial audit complete.
2. In parallel after exact branch topology review, verify/fix Claude's GitHub gateway and Live Control backup/restore; do not merge the current generic API candidate until path authorization, endpoint grants, rate limits, audit logs and exact-head CI are proven.
3. Then complete Claude business artifact pipeline and physical tablet acceptance. Council protocol can be built as deterministic, zero-cost foundation while provider availability is verified.

## 8. Definition of done

Friday is not done when every module exists. She is ready when:
- installed phone is the same signed, continuous Friday across updates and offline periods;
- ordinary voice interaction is useful and truthful;
- memory and learning cause measured later changes;
- device actions are authorized, verified and recoverable;
- cloud engineering can inspect/build/test/recover without violating zero-budget or privacy;
- Claude's granted GitHub/Friday operations work end-to-end;
- VisionQuest can deliberate with real available participants and preserve disagreement and decisions;
- business workflows deliver real customer value with verified cash accounting;
- failures do not silently corrupt identity, data or releases;
- every claim links to evidence, and every unknown is named.

This proposal does not claim any gate has been met merely because the roadmap exists.
