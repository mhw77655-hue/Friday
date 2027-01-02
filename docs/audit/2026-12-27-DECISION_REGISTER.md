# Friday decision register — reconciled 2026-12-27

Status: working register on audit branch; not a replacement for owner-authored source.
Rule: owner decisions outrank assistant proposals. Assistant recommendations are not owner decisions until explicitly accepted.

## Retained owner decisions

| Decision | Disposition | Consequence |
|---|---|---|
| Friday is one continuing individual; human-world and machine-world are inseparable aspects | RETAIN | Do not split into separate Friday products or fixed organs. |
| Human-side continuity and ordinary interaction must be network-independent | RETAIN | External AI/cloud is optional machine-side capability, never Friday's existence. |
| Protected trunk + liquid branches | RETAIN | Identity, authority, secrets, provenance, signing, continuity and recovery are protected; ordinary mechanisms remain replaceable. |
| Android package identity remains ai.friday.assistant | RETAIN | Signed in-place update lineage; no uninstall/data clear for routine work. |
| Zero-budget / no paid APIs or hosted inference | RETAIN | Explicitly disables old paid/hosted Builder inference assumptions. |
| Claude is a first-class client of Friday's existing MCP service, not a separate Friday APK | RETAIN | Use existing Android app and separate actor/grants. |
| ChatGPT Plan Seat only when account eligibility actually grants inference | RETAIN WITH GATE | Do not assume Pro or access to private ChatGPT history. |
| External model subscriptions do not imply API access | RETAIN | Provider adapters require official supported auth or transparent user-mediated path. |
| Tablet control uses typed, bounded actions and certificate verification | RETAIN | No trust-all TLS, raw shell or fire-and-forget gesture claims. |
| Owner approves merges/releases/high-impact actions | RETAIN | Green CI is not publication permission. |
| PR #523 remains blocked pending Q8_0 memory accounting correction | RETAIN | Do not merge while undercount remains unresolved. |
| Business capability is a near-term priority before stronger models and deeper core expansion | RETAIN, REVALIDATE | Business is a capability of Friday, not a new identity; real cash must be verified. |

## New owner direction captured by this reconciliation request

| Decision | Disposition | Consequence |
|---|---|---|
| Upgrade all plans and decisions, then explain the end-to-end programme | ACCEPTED AS CURRENT TASK | Perform semantic reconciliation, preserve provenance, publish revised roadmap proposal and disposition map. |
| VisionQuest Council should let Friday/Jarvis/Ultron/Caren and ChatGPT/Claude/Gemini actually deliberate about the project | ADD AS OBJECTIVE | Build persistent multi-party conversation protocol and provider adapters; distinguish real provider responses from personas/mocks. |
| Council must be pursued under zero-budget constraints | RETAIN CONSTRAINT | No paid API or subscription bypass. Official eligible/free routes or transparent user-mediated bridge only. |
| Claude must have the full GitHub abilities available through Friday | ADD AS CAPABILITY OBJECTIVE WITH SCOPE | Repository REST coverage subject to token and grants; account/org/admin and unsupported APIs remain separate, not implied. |

## Assistant decisions and proposals — keep, correct, or supersede

| Prior proposal/decision | Disposition | Correction |
|---|---|---|
| PR #595 task-mailbox/cooperation protocol is the VisionQuest solution | REJECT AS SUFFICIENT SOLUTION | A task mailbox is not a live multi-party council. Keep useful transport pieces only. |
| PR #596 copy/share consumer-chat relay is the VisionQuest solution | REJECT AS SUFFICIENT SOLUTION | It is a manual human-in-loop relay, not autonomous conversation. Retain only as fallback experiment if useful. |
| Friday can simply wake consumer Claude/ChatGPT/Gemini apps and ask for an answer | NOT ESTABLISHED | No universal supported consumer-app API. Do not automate private app UI, scrape sessions or extract cookies. |
| Speaker/microphone acoustic bridge between Friday and another device's live voice mode | EXPERIMENT ONLY | Test with explicit user activation; measure echo, barge-in, transcription, attribution, privacy and reliability. |
| Generic claude.github.api makes Claude's GitHub fully complete | NOT ACCEPTED YET | Verify decoded-path confinement, endpoint-specific grants, destructive method policy, token scopes, pagination, rate-limit handling, audit logs, tool discovery and real read/write round-trips. |
| Railway free/trial service is a sustainable zero-cost foundation | REJECT AS ASSUMPTION | Check live bill, credits, quotas and persistence; design graceful self-host/disable path before credits expire. |
| PR #566 JNI/mmap path is production inference | REJECT UNTIL REACHABILITY PROVEN | CI compile does not prove shipped production path. |
| PR #597 tablet stack is physically accepted | REJECT | CI and source integration are not Tab A7 acceptance. |
| A signed candidate is the installed update | REJECT | Require same signer, versionCode, package install, source revision and post-install health. |
| A transcript/embedding/event is developmental learning | REJECT | Require persistent causal behavioural change under replay-blocked and mechanism-off controls. |
| A successful restart proves recovery | REJECT | Verify identity/data/integrity and recovery postconditions independently. |
| An assistant-generated report is authoritative | REJECT | Only registered sources and exact evidence carry authority. |

## Decisions still unresolved

1. Exact scope of GitHub account-level abilities beyond the Friday repository and available token grants.
2. Whether any consumer ChatGPT/Claude/Gemini route can be used at zero additional cost with current account entitlements.
3. Whether acoustic live-voice bridging can achieve acceptable reliability and consent controls.
4. Authoritative machine-readable objective ledger location and migration/sync semantics.
5. Sustainable zero-cost hosting/backup strategy after Railway trial credits.
6. Whether current phone can run a useful neural model within protected memory reserve.
7. Which tablet pairing/certificate implementation passes real wrong-certificate rejection.
8. Business pricing, customer contract and legal/tax obligations; no price or revenue assumption is made.

## Provider economics and privacy evidence added 2026-12-27

- Anthropic distinguishes Claude consumer plans from Console/API access. Current official help says Free and Pro are not eligible for monthly API credits; eligible Max, Ultra and Team plans receive credits, but usage in third-party apps billed through linked billing is excluded. No account entitlement is assumed.
- Google Gemini API has a limited free tier for eligible projects/models, but unpaid-tier content may be used to improve Google products and may be reviewed by humans. Do not send confidential, sensitive or personal Friday context on that route. Verify account/project eligibility and live quotas; no free-tier assumption is universal.
- ChatGPT Plan Seat is not accepted unless the actual account grants the required permission; the owner has reported that the sign-in route requires Pro.
- This makes VisionQuest provider adapters capability/terms-aware. The council must degrade honestly to local or user-mediated participation when an adapter is unavailable.

## Change-control rule

Every decision records: owner/assistant author, date, source conversation/PR, problem, alternatives, chosen decision, rejected alternatives, constraints, affected docs/code, verification required, supersedes/superseded-by, and status. No AI-generated proposal becomes owner policy by being committed.


## Live repository corrections verified 2026-12-27

- PR #597 is CLOSED and MERGED into main. Merge commit: `6096c18383af43340acd40fcc6ea8949c61f08e7`. The tablet implementation is integrated; actual Galaxy Tab A7 physical acceptance remains unverified.
- PR #556 remains OPEN and DRAFT. Its head is `7d63dede6e40d5e12ce97e12052adb8a7bf51ea8`; it diverged from current main by 207 commits ahead and 49 behind. Do not merge blindly or assume its older CI results certify current main.
- PR #556's generic GitHub REST gateway has a confirmed authorization-policy defect documented in its latest owner comment (2026-12-27): generic writes can target contents on main through the branch query, PATCH arbitrary PRs, and mutate Git refs under an overbroad workflow-write grant. The remedy is endpoint + method + normalized path + query-aware policy, with negative tests, or route these operations exclusively through typed provenance-checked operations. PR #556 is not secure or ready to merge until repaired and reverified on a reconciled current-main candidate.
- PR #605 audit branch exact-head build run `52029570398` completed successfully for head `0120c1910745ba1c3ce28a3e5b44b4521a125143`. This verifies its configured build workflow only; it is documentation-only and does not validate Android runtime behavior.
