# Friday Live Inspection — Engineering Work Log

Last updated: 2026-11-28
Controlling tracker: https://github.com/mhw77655-hue/Friday/issues/188
Status: Cloud bridge deployed and healthy; authenticated ChatGPT-to-phone acceptance remains open.
Architecture constraint: This is temporary bootstrap infrastructure. Advanced Friday REA is intended to own the long-term diagnostic, repair, orchestration, verification, and evolution lifecycle. Do not turn this bridge into a permanent substitute for REA.

## Working protocol (keep this file current)
For every meaningful work session:
1. Read this log and issue #188 before changing anything.
2. Verify current live state; never trust stale notes without rechecking.
3. Record each concrete action, changed file/setting, commit/deployment ID, test result, and evidence.
4. Separate VERIFIED, NOT VERIFIED, BLOCKED, and USER ACTION REQUIRED.
5. Do not claim an end-to-end capability from a partial test (e.g. metadata discovery is not OAuth success; a running replica is not a connected MCP client).
6. Keep user requests and architecture constraints intact; do not require the user to repeat context.
7. Before ending, append the session's actions and the exact next action to this file and issue #188.
8. Continue automatically from the next open step when the user says continue/go; ask only when a user-only action or missing credential is genuinely required.

## Verified foundation
- Railway project: Friday Live Inspection.
- Service: friday-inspection.
- Production URL: https://friday-inspection-production.up.railway.app
- MCP endpoint intended for ChatGPT: https://friday-inspection-production.up.railway.app/mcp
- Supabase project: friday-auth (ref: dtvhwuhmcynpbqfehlvs).
- Railway owner variable reference is present on the service. Do not log its value.
- Supabase OAuth 2.1 discovery endpoint responds.
- Friday health and protected-resource metadata endpoints respond.
- Supabase project is ACTIVE_HEALTHY.
- Supabase migration `20261128024611_friday_mcp_audience_hook` is applied.
- Database function `public.friday_mcp_access_token_hook(event jsonb)` exists. Prior DB inspection found SECURITY INVOKER and restricted execute grants. Its intended logic sets the Friday MCP resource audience only for OAuth/token-refresh methods with a client_id, preserving ordinary auth claims.
- Owner supplied dashboard screenshot confirming **Customize Access Token (JWT) Claims hook — ENABLED**, Postgres function, schema `public`, function `friday_mcp_access_token_hook`. This closes the manual Auth Hook activation requirement.
- Latest previously verified Railway deployment: `1d0ca09f-43ca-430f-b3cd-446c242a63e6`, SUCCESS, source commit `e6a95e38362cb8f61e6f36aeaa532844985ddddd` (recheck before relying on this).
- Supabase security advisors previously returned no findings.

## Session log — 2026-11-28
### Actions completed
1. Loaded Supabase and Railway operating instructions and inspected available connected actions.
2. Rechecked Railway production environment and deployments:
   - service online, one replica running;
   - latest verified deployment SUCCESS at the deployment/commit above;
   - no recent failed deployment reported;
   - owner variable name present (value intentionally not exposed).
3. Rechecked Supabase project and migration inventory:
   - project ACTIVE_HEALTHY;
   - audience-hook migration applied;
   - security advisors returned no findings.
4. Inspected the Auth Hook function in the database:
   - function exists;
   - SECURITY INVOKER;
   - execution grants restricted;
   - intended OAuth-specific audience transformation retained.
5. Recorded the owner's dashboard screenshot confirmation in issue #188. Auth Hook activation is now USER-CONFIRMED, not merely inferred from function existence.
6. Re-fetched live endpoints:
   - Supabase OAuth metadata advertises authorization, token, JWKS and dynamic-registration endpoints;
   - Friday health and protected-resource metadata respond;
   - consent page responds.
7. Inspected Railway build logs. The prior two high-severity npm audit findings remain unresolved because the log did not identify package/advisory names.
8. Confirmed `services/friday-inspection/package-lock.json` is absent. A reproducible lockfile and exact audit report are needed before safe dependency remediation.
9. Re-read current Supabase OAuth 2.1, MCP authentication, Custom Access Token Hook, and Auth Hook documentation. Relevant references:
   - https://supabase.com/docs/guides/auth/oauth-server
   - https://supabase.com/docs/guides/auth/oauth-server/getting-started
   - https://supabase.com/docs/guides/auth/oauth-server/mcp-authentication
   - https://supabase.com/docs/guides/auth/auth-hooks/custom-access-token-hook
   - https://supabase.com/docs/guides/auth/auth-hooks
10. Confirmed Supabase's OAuth server uses authorization code + PKCE, has optional dynamic registration, and redirects to a configured consent UI. The current consent route still needs an actual interactive OAuth flow test; serving HTML is not proof of consent handling.
11. Added the owner-confirmed Auth Hook status and remaining acceptance tasks to GitHub issue #188.
12. Created this persistent work log at `docs/FRIDAY_LIVE_INSPECTION_WORK_LOG.md` (commit `086338b4d3b87dcfec5a728db752ba6037d627d2`) so future "continue/go" requests can resume from recorded state without re-explaining.
13. Reviewed `services/friday-inspection/src/oauth-consent.html` and `src/server.js` from current main:
   - consent page reads `authorization_id`;
   - uses Supabase JS `getAuthorizationDetails`;
   - compares signed-in user email to configured owner email;
   - displays client name, redirect URI and requested scopes;
   - calls Supabase `approveAuthorization` or `denyAuthorization`;
   - server serves this consent page at `/oauth/consent`.
   This is source-level confirmation only. Actual interactive consent and callback remain untested.
14. Confirmed service dependencies are pinned in package.json (`@modelcontextprotocol/sdk@1.32.2`, `ws@8.18.3`, `zod@4.1.12`, `@supabase/supabase-js@2.57.4`), but there is no package-lock.json and no Dockerfile at the expected service path. This means the exact transitive install is not reproducible from the repository at present.
15. Re-read current Supabase docs; they specify OAuth 2.1 authorization-code + PKCE, client registration, and consent UI methods. Documentation references are cited in the assistant response and linked above.

### Important security/implementation findings
- Do not treat OAuth metadata discovery as proof of client registration.
- Dynamic registration must be exercised as a valid POST request and response.
- Do not treat the consent page HTTP 200 or source review as proof of actual consent handling.
- The hook must preserve every required Supabase JWT claim. Test actual issued OAuth and refresh tokens; do not infer the final `aud` claim from SQL source alone.
- Verify exact resource audience, issuer, signature, expiry, subject, client_id, owner identity and any intended scopes on a real issued token.
- Check whether current MCP auth code enforces scope/client authorization, not only owner email and audience.
- The consent page currently exposes a "Create owner account" path; review whether that is appropriate for a single-owner private bridge before production use. Owner email comparison is a second gate, but account creation should not be unnecessarily available.
- No actual ChatGPT MCP authenticated `tools/list` or `tools/call` has yet been accepted.
- No Android device is paired and no live phone snapshot has been retrieved.
- Do not expose secrets, JWTs, owner email, private phone diagnostics, transcripts, or memory in public GitHub comments.

## Remaining work — ordered execution

1. **Owner bootstrap:** create and confirm the Supabase owner account using the exact email configured in Railway `FRIDAY_OWNER_EMAIL`. Current database count is 0 users, 0 OAuth clients, 0 authorizations and 0 consents.
2. **ChatGPT custom MCP connection:** in ChatGPT web, add `https://friday-inspection-production.up.railway.app/mcp` as **Friday Live Inspection**, choose OAuth, review the risk warning, complete DCR/PKCE, sign in as the owner, and approve `openid email`.
3. **MCP acceptance:** verify the two read-only tools are discovered and call `friday_live_status`; inspect the real JWT issuer, exact Friday resource audience, expiry, not-before and OAuth client ID. Confirm refresh-token renewal.
4. **Phone update and pairing:** update the owner's phone from Friday 1.0.610 to official release 1.0.631 (one update only); sign in at `/admin/pairing`, generate the one-time code, then enrol under Settings → Live inspection.
5. **Live snapshot and revocation:** retrieve a fresh timestamped `friday_inspection_snapshot`; test device revocation, OAuth consent revocation and the expected denial behavior.
6. **Closeout:** record end-to-end evidence in issue #188 and this file. Do not claim the bridge complete before the real ChatGPT-to-phone snapshot and revocation test pass.

## Current truthful status

The cloud service and Auth Hook are deployed and verified. Main-branch service tests and dependency audit pass; the Railway service build reports 0 vulnerabilities. The MCP tool definitions now advertise OAuth security requirements and the server sends standards-aligned scope-aware challenges. The owner pairing and OAuth consent pages are live.

The phone is still on Friday 1.0.610 according to the owner. Supabase currently has no owner user or OAuth client, and ChatGPT has not registered or authorized. No phone is enrolled and no live snapshot has been retrieved. The remaining blockers are therefore user-side account bootstrap, ChatGPT authorization, and the one-time phone update/pairing—not cloud deployment.

## Session log — 2026-11-28 (continued: phone version and OAuth hardening)

1. Owner confirmed the installed Android app is **Friday 1.0.610**. Verified that the live-inspection client is in release 1.0.631, not 1.0.610.
2. Verified official GitHub release asset `friday-v1.0.631/app-release.apk`, 129,802,992 bytes, GitHub asset SHA-256 `ef2a34966d87fab617d43882e2678a4c1999ee207046450933fb606f8d557b47`. Release metadata says the APK certificate is checked against the pinned Friday release fingerprint. User must install it over 1.0.610; no uninstall or intermediate APK is required.
3. Re-read current Supabase OAuth 2.1 and Custom Access Token Hook documentation. Supabase documents authorization-code + PKCE, OAuth-specific `client_id` claims, and a refresh-token grant. The custom hook preserves normal password-session audiences and sets the exact Friday MCP resource audience for OAuth authorization-code and refresh-token issuance.
4. Ran fresh read-only Supabase checks:
   - Project `friday-auth` is `ACTIVE_HEALTHY`.
   - `auth.users`: 0.
   - `auth.oauth_clients`: 0.
   - `auth.oauth_authorizations`: 0.
   - `auth.oauth_consents`: 0.
   - Security advisors: no lints.
   - `public.friday_mcp_access_token_hook` is SECURITY INVOKER; `supabase_auth_admin` can execute; `anon` and `authenticated` cannot.
5. Inspected current Supabase Auth JS `getClaims`: it verifies the token signature and expiry but does not itself enforce the MCP resource audience or issuer. Friday's own validator therefore continues to enforce issuer, exact audience, expiry, issued-at, subject, client ID, owner email, and now `nbf`.
6. Reviewed current OpenAI custom MCP docs. They specify protected-resource metadata, per-tool `_meta.securitySchemes`, scope-aware OAuth challenges, resource binding, and PKCE. Updated Friday's MCP descriptors to declare OAuth with `openid email`; narrowed resource metadata from `openid email profile` to `openid email`; added `WWW-Authenticate` with resource metadata and scope for unauthenticated/invalid MCP requests; ensured browser owner-setup routes do not emit an MCP OAuth challenge; and added `nbf` rejection plus tests.
7. Merged PR #202: https://github.com/mhw77655-hue/Friday/pull/202. Merge commit: `c4c3a7ffc7e8d984ed7e03963d1c20cabca39725`.
8. Verified main-branch Friday inspection service tests SUCCESS and dependency audit SUCCESS on the merge commit.
9. Verified Railway deployment `7a5951e4-2166-4008-8813-ed52f6377211` reached SUCCESS for that merge commit. Build output reports 0 vulnerabilities.
10. Fetched live production endpoints after deployment:
    - `/health` returns `status: ok`.
    - `/.well-known/oauth-protected-resource` now advertises exactly `openid email` and the Supabase authorization server.
    - `/admin/pairing` and `/oauth/consent` both serve successfully.
11. Confirmed the actual ChatGPT DCR/PKCE exchange has not happened: OAuth client, authorization, consent and user counts remain zero. No Android device is enrolled and no fresh phone snapshot or revocation test exists.
12. Added the new state and required user-side actions to GitHub issue #188 and updated the deployment status document.

### User action required to unblock the next acceptance stage

- Install the official 1.0.631 APK over the installed 1.0.610 app: https://github.com/mhw77655-hue/Friday/releases/download/friday-v1.0.631/app-release.apk
- Create/confirm the Supabase owner account with the email matching Railway `FRIDAY_OWNER_EMAIL`.
- Add the custom MCP server in ChatGPT web at `https://friday-inspection-production.up.railway.app/mcp`, choose OAuth, and approve the owner consent.
- Then generate the one-time pairing code at `https://friday-inspection-production.up.railway.app/admin/pairing` and enter it in Friday → Settings → Live inspection.

## Current truthful status
Cloud service and Auth Hook configuration are verified. The consent implementation has been reviewed in source, but OAuth server URL configuration, client registration, owner consent, PKCE token issuance, authenticated MCP calls, ChatGPT connector acceptance, physical phone pairing, and fresh phone diagnostics are NOT YET VERIFIED.


## Session continuation — 2026-11-28 (dependency remediation)
### Completed
16. Added dependency audit workflow `.github/workflows/friday-inspection-dependency-audit.yml` (commit `21b0eade36212477b51e149a8fb8578d3ceb963b`). It generates and commits a lockfile, installs with `npm ci`, runs checks/tests, captures npm audit JSON, and uploads the report.
17. First reproducible audit found two direct high-severity packages:
   - `ws@8.18.3`: GHSA-96hv-2xvq-fx4p (high DoS, affected <8.21.0; npm fix 8.23.1) and GHSA-58qx-3vcg-4xpx (moderate).
   - `zod@4.1.12`: GHSA-mrhx-c7xc-m3w5 (high memory exhaustion, affected <4.6.6; npm fix 4.6.7).
18. Updated direct dependencies to patched same-major versions `ws@8.23.1` and `zod@4.6.7` in commit `e54cf85aba11b0889e6cb3e8bf2fd5e815ae03ed`.
19. The audit workflow regenerated the lockfile and ran `npm ci`, `npm run check`, and `npm test`; all 11 tests passed. Final npm audit summary: info 0, low 0, moderate 0, high 0, critical 0, total 0.
20. Workflow committed the corrected lockfile in commit `32c256364c9725f40620f90374df67c6e530dec7`. Audit report artifact ID `15244848492`; workflow run `46100664786` completed SUCCESS.
21. Railway build for intermediate commit `e54cf85` failed because it started before the audit workflow pushed the matching updated lockfile. Exact error: lockfile still had ws 8.18.3 and zod 4.1.12. This is a sequencing failure, not an application test failure.
22. Railway has a newer deployment for corrected lockfile commit `32c2563`, deployment `1eea396b-d084-43d7-9fdb-6c1aff34c9ff`, status NEEDS_APPROVAL at last check. The prior deploy of commit `140b7ac` succeeded; do not claim patched dependencies are live until the lockfile commit's deployment succeeds.
23. Health endpoint still responded during the checks. The currently serving service is still an older successful build until the latest pending deployment is approved and succeeds.

### Next actions
1. Resolve Railway's pending approval for deployment `1eea396b-d084-43d7-9fdb-6c1aff34c9ff` (if the dashboard still shows NEEDS_APPROVAL). User-side approval may be required; do not bypass approval.
2. Verify Railway build uses `npm ci` with the corrected lockfile, reaches SUCCESS, and health + protected-resource metadata respond.
3. Re-run/inspect the npm audit workflow after lockfile commit if needed; verify zero findings remain on the actual main HEAD.
4. Verify Supabase OAuth Server Site URL + Authorization Path + Dynamic Client Registration setting. The Auth Hook screenshot only confirmed Auth Hook, not these OAuth Server settings.
5. Complete real DCR POST, consent, PKCE, token claim inspection, MCP initialize/tools/list/call, then ChatGPT connector and Android pairing.


## Session continuation — 2026-11-28 (confirmed Android enrollment)

Owner corrected the phone version: installed app is **Friday 1.0.631**, not 1.0.610. Treat 1.0.631 as current; do not request another APK update.

### Verified production evidence
- Pairing page and owner status endpoint returned HTTP 200.
- Owner pairing-code generation: POST /admin/pairing-code returned HTTP 200 at 2026-11-28T04:48:37Z.
- Android enrollment: POST /device/enroll returned HTTP 201 at 2026-11-28T04:48:44Z, user-agent okhttp/4.12.0.
- Runtime emitted device_enrolled and device_connected for the same device ID at 2026-11-28T04:48:44Z.
- Production /health returns status ok.
- Latest application deployment remains SUCCESS: 7a5951e4-2166-4008-8813-ed52f6377211, commit c4c3a7ffc7e8d984ed7e03963d1c20cabca39725. Later documentation-only commits were correctly SKIPPED.

### Status correction
Earlier statements that no Android device was enrolled are superseded. Phone pairing is VERIFIED. This does not yet prove ChatGPT OAuth registration/authorization or retrieval of a fresh friday_inspection_snapshot.

### Next acceptance actions
1. Inspect device last-seen/heartbeat state without exposing private diagnostic payloads.
2. Complete ChatGPT MCP OAuth registration/authorization and verify the authenticated tool catalog.
3. Execute friday_live_status and friday_inspection_snapshot through the authorized MCP client; confirm snapshot timestamp and freshness.
4. Test device revocation and OAuth consent/token revocation, then confirm access is denied.


### OAuth state recheck after phone enrollment — 2026-11-28
- Read-only aggregate query now reports: 1 Supabase owner user, 1 registered OAuth client, 1 OAuth authorization, 0 persisted OAuth consents.
- This indicates the owner bootstrap and at least one OAuth client/authorization flow have progressed since the older zero-count notes. Do not repeat owner-account creation.
- Railway HTTP logs show MCP POST probes at 04:24Z returned 401; these were unauthenticated probes, not accepted ChatGPT MCP calls.
- No successful authenticated /mcp request is present in the inspected production HTTP log window yet.
- Next: resolve the outstanding consent/authorization state and capture a successful authenticated MCP initialize/tools/list/call. Do not ask the owner to reinstall or re-pair the phone.


### Consent-screen clarification — 2026-11-28
Owner clarified that opening the previously supplied link showed the already-authenticated **/admin/pairing** page, not the OAuth consent page. This is expected: pairing-page sign-in is only the owner session for generating device pairing codes and does not approve ChatGPT OAuth access.

The actual OAuth consent route is **/oauth/consent?authorization_id=...**, and must be opened by a fresh OAuth authorization request initiated by the ChatGPT Friday connector. The prior authorization request expired while pending; it cannot be approved retroactively.

Source review of `services/friday-inspection/src/oauth-consent.html` confirms:
- It reads `authorization_id` from the query string.
- It uses the already-signed-in Supabase owner session when available.
- It retrieves OAuth authorization details.
- If Supabase returns an already-approved redirect response, it redirects automatically; otherwise it displays client/scopes and Approve/Deny.
- The pairing page and consent page are separate routes and separate flows.

No new owner account, password, phone pairing, or APK update is required. Next acceptance step: trigger a fresh OAuth authorization from the already-installed Friday connector in ChatGPT and confirm the browser lands on the consent route with an authorization_id; then approve if the displayed client and scopes are correct.


## OAuth consent root-cause fix — 2026-11-28

### Evidence and diagnosis
- Production Supabase OAuth client is registered as **ChatGPT**, with authorization-code + refresh-token grants and PKCE-compatible public-client authentication.
- A real ChatGPT authorization request existed with resource `https://friday-inspection-production.up.railway.app/mcp`, scopes `openid email offline_access`, and status `pending`; it expired after 10 minutes without approval.
- Railway logs show consent-route visits from the owner's Android browser and successful `GET /owner/status` responses (HTTP 200). This proves the browser had an authenticated owner session on the consent origin; the problem was after owner-session validation, not missing owner sign-in.
- Root cause found in source: both browser pages loaded `@supabase/supabase-js@2.57.4`. Supabase added OAuth 2.1 consent APIs (`auth.oauth.getAuthorizationDetails`, `approveAuthorization`, `denyAuthorization`) in supabase-js 2.77/2.78. The old pinned CDN version therefore cannot execute the consent UI's OAuth methods. The page could authenticate the owner, then fail at authorization-details retrieval. Supabase's changelog confirms the feature introduction (2.77/2.78).
- This explains why the user reached an already-signed-in Friday page but never saw the approval controls. This was a code defect, not a user mistake.

### Fix committed
- Updated the CDN import in `src/oauth-consent.html` and `src/admin-pairing.html` to `@supabase/supabase-js@2.119.2`, which includes the OAuth consent API.
- Added a clear runtime guard on the consent page for missing OAuth API support.
- Fixed guard initialization ordering before commit.
- Commits: `4cb6af23a416d6115ae148cd2ab20bee4016441d`, `34c06ffe5b0d48d51091f4ffc37deae3772fd2b5`, `61a9a49c8e0cc357018a40d607f83490fae93482`.
- Railway deployment triggered for these changes; at log time latest deployment `ac891402-33bf-49d7-bc54-0af29297657b` was INITIALIZING and two preceding commits BUILDING. Do not claim fix is live until deployment succeeds.

### Next acceptance sequence
1. Confirm the latest Railway deployment succeeds.
2. Start a fresh ChatGPT OAuth connection attempt (expired authorization ID cannot be reused).
3. Confirm consent route loads with a new authorization_id and displays client/scopes plus Approve/Deny controls.
4. Approve explicitly; confirm redirect to ChatGPT with authorization code and successful PKCE token exchange.
5. Confirm valid MCP bearer token accepted, tools/list returns exactly `friday_live_status` and `friday_inspection_snapshot`.
6. Call both tools and verify fresh phone snapshot; then test revocation.


## Session log — 2026-12-02 (read-only diagnostics authorization and live recheck)

### Actions completed
1. Re-read `.ralph/FRIDAY_DELIVERY_PLAN.md`, the latest owner corrections in `.ralph/VISION.md`, `.ralph/OWNER_WORDS.md`, `AGENTS.md`, and this work log before continuing.
2. Reviewed PR #267 exact head `a721a6cafc2e5f9b73ac7b76c7515570961fea52`. Exact-head GitHub Actions completed successfully:
   - Android debug build: SUCCESS.
   - Six JVM shards (0–5): SUCCESS.
   - Aggregate JVM evidence: SUCCESS.
   - Disposable Android phone-twin instrumentation: SUCCESS.
   - Whole-repository source inventory / Kotlin vision audit: SUCCESS.
   - ARM64 native tunnel bridge build: SUCCESS.
3. Merged PR #267 to `main` using the exact expected head. Merge commit: `556b59726004ed4bb95d0fcce641f1ab04ba0a94`.
4. The change permits ten narrowly scoped read-only operational commands over the already enabled signed, expiring, manifest-bound tunnel session without the separate engineering-control toggle. It retains source binding, manifest digest, expiry, idempotency and audit checks. Sensitive memory reads, mutations, model changes, UI actions, inventory refresh and Builder kick remain protected. Task descriptions are not exported.
5. Queried both device inspection paths:
   - Direct Android bridge: READY, tunnel connected, 21 capabilities.
   - Direct snapshot: fresh; installed Friday 1.0.904, version code 1904, source `c7040c34433c4cb79458ada1ec6ebf42f837bd26`, Android API 34, Shizuku/network/voice/speech ready.
   - Separate Live Inspection relay: enrolled but `connected=false`; fresh relay snapshot unavailable. This is a separate service health signal.
6. Confirmed the handset is still running the pre-merge source and old capability manifest digest `27825bf1...`; merged source pins new digest `c3932dd2...`. Therefore the new read-only command authorization is NOT YET active on the phone. No claim of successful typed diagnostics or Builder/objective status calls is made.
7. Snapshot reports model runtime unavailable, zero installed GGUF models, model bootstrap UNKNOWN, and zero recorded structured turns. This is a baseline observation, not a defect finding: the owner has not installed/downloaded models. Do not treat zero models as an unexpected failure.
8. Main merge commit is `556b597...`; the PR-specific exact-head validation is green. A main-push production release and physical installation are still unverified.

### Next actions
1. Verify the main-push build/release workflow for merge commit `556b597...`; if it did not trigger, use the repository's authorized release workflow path rather than claiming a release exists.
2. Verify signed APK provenance, signer and digest against the exact main commit.
3. Publish one consolidated update and ask the owner to install only when the verified artifact is ready.
4. After installation, recheck bridge source revision and manifest digest; then run the ten read-only diagnostics without the separate engineering-control toggle.
5. Retrieve objective ledger, Builder readiness, task metadata, model/provider status, runtime status and safe process-exit evidence. Keep model acquisition as a planned capability task, not a diagnosis of an absent download.
6. Continue parallel source inspection against the canonical objectives, prioritizing the December seed vertical slice: stable Android conversation/voice/continuity, Shizuku app diagnosis and approved package operations, hybrid local/cloud cognition, and the Builder/REA development loop.

### Truthful status
PR #267 is merged and exact-head CI passed. The source change is not yet installed on the phone. Direct bridge is connected; separate Live Inspection relay is disconnected. Physical-device acceptance of the new read-only authorization behavior remains pending.


## Session log — 2026-12-04 (renewable live-inspection lease repair)

### Evidence and root cause
- The production Live Inspection status endpoint became responsive after restarting the Railway `friday-openai-tunnel` service. Its latest device status is `connected=false`, `enrolled=true`, `revoked=false`. A live snapshot request is rejected because the phone is offline or inspection is not enabled. The `friday-inspection` Railway service is online with no reported deployment issues.
- Source review found a deterministic phone-side disconnect: `FridayInspectionRelayStore` writes a 15-minute absolute expiry, and `FridayInspectionRelayClient.start()` scheduled `sessionExpiryJob` to call `disable()` when that timer elapsed. There was no renewal while Friday remained active. The server's 15-second timeout is only for completing device authentication; it does not impose a 15-minute connected-session limit.
- The status endpoint cannot distinguish an owner switch that is OFF from an expired local lease. Therefore the exact local switch state is unknown; do not claim that expiry was observed directly on the handset.

### Repair in PR #309
- Added a 15-minute renewable lease. The client renews every five minutes only while the owner-enabled switch remains on and Friday's relay runtime is active.
- If Friday backgrounds without its runtime service, the socket closes and renewals stop. The lease expires within 15 minutes; a later resume after expiry still requires a fresh owner action.
- Explicit pause and revoke remain immediate. Pairing still does not enable inspection. Task intake remains a separate default-OFF permission. The exported snapshot allowlist is unchanged.
- Added instrumented coverage for lease renewal, preservation of the original consent timestamp and separate task-intake permission, explicit pause, and rejection of expired leases.
- The test-first RED run (#5319) reached Android instrumentation compilation and failed on the expected missing `renewSession` implementation. The current exact-head validation is run #5329 at commit `e05b715b4ce2beed38997be6ee2cdc964e50b2d7`; at log time four of six JVM shards have passed, with the APK build and disposable-phone instrumentation still running.

### Truthful status
PR #309 merged into main as `3de8befdcdbeea7e0d5ae93654731ba854672faa`. Exact PR-head validation run #5331 and main validation run #5332 completed successfully. The main run included six green JVM shards, Android build/lint, source audit, and disposable-phone instrumentation (99 passed, 1 skipped, 0 failed). Production release `friday-v1.0.1043` was published on 2026-12-04 with the permanent signing key; the release workflow passed APK signature verification, metadata generation, source-freshness recheck, and publication. The release contains `app-release.apk`, `friday-release-metadata.json`, and `friday.apk.sha256`. The phone remains enrolled but disconnected, and no physical-handset update or reconnection has yet been verified. Do not repeat pairing or permission checks; after the update is installed, only a fresh owner opt-in is needed if the old local lease has already expired.


## Session log — 2026-12-05 (human-like individual research integration and device diagnosis)

### Research and architecture
- Confirmed the canonical research report exists at `docs/FRIDAY_HUMAN_INDIVIDUAL_RESEARCH.md`; it contains the expanded 26-source synthesis and defines the integrated persistent-individual architecture across multimodal perception, social cognition, autobiographical memory, affective regulation, predictive models, agency, continuous development and adaptive computation.
- Confirmed delivery-plan section 42 carries the research conclusions and section 41 tracks local speech implementation. No duplicate architecture or separate competing world-model is being introduced.
- Acoustic/prosodic production-path work was validated at commit `ded1fc75f7b33fb9fa8e6128be0171c2ec28fa19`, Actions run `47520920117` (success). The recorded matrix includes debug APK, lint, six JVM shards, source audit, emulator instrumentation, installation and launch. This does not prove physical-device speech quality.
- Current plan also records Moonshine v2 Arabic/English local ASR, Silero VAD and incremental TTS. The remaining major speech gap is input-side partial hypotheses/full duplex; current ASR waits for complete utterances.

### Live-device checks performed in this session
- Direct Android bridge health returned `bridge_status=ready`, `mcp_server_status=ready`, `tunnel_transport_status=connected`, 21 advertised capabilities, schema self-test PASS, and source revision `313c6a18908b653ef6075d48bfb08ac122aca477`.
- Direct `friday_inspection_snapshot` call failed with the precise connector error: `Friday v2 model-import snapshot has an invalid shape`. This is now the immediate reproducible blocker; the bridge itself is reachable.
- Separate legacy Live Inspection relay status returned `connected=false, enrolled=true, revoked=false`. This is a separate transport and does not negate the direct bridge's connected status.
- GitHub issue #188 remains open. Its historical acceptance note says the phone was once successfully enrolled and a fresh 1.0.631 snapshot was retrieved; later offline observation was explicitly not proof of lost pairing. Do not ask the owner to pair again without new evidence.
- No phone control, pairing reset, reinstall, data clear, permission change or model install was attempted.

### Verified / not verified
- VERIFIED: repository research report exists; CI run 47520920117 succeeded for the stated commit; direct bridge transport is ready/connected; manifest schema self-test passes.
- BLOCKED: direct inspection snapshot rejected because v2 model-import data has an invalid shape.
- NOT VERIFIED: current phone model/provider readiness, physical acoustic quality, local ASR latency, Egyptian Arabic accuracy, thermal/battery impact, fresh snapshot through the direct inspection surface, and end-to-end ChatGPT relay connectivity.

### Next actions
1. Trace the v2 model-import snapshot data contract from Android producer through bridge serialization and connector parser; identify the exact field/type mismatch rather than masking validation.
2. Add producer/parser contract fixtures and malformed-shape regression tests; fix the real source.
3. Rebuild and run exact-head CI, emulator instrumentation and schema audit.
4. Retrieve a fresh direct phone snapshot and then inspect model/provider, runtime, microphone, speech and process-exit states.
5. Continue local partial ASR/full-duplex work and multimodal episodic memory integration in parallel with source-only tasks.


### Follow-up probe — engineering command queue
- Used the live bridge's documented typed-command transport for six read-only operations: `models.status`, `runtime.status`, `diagnostics.status`, `objectives.status`, `builder.status`, and `diagnostics.process_exits`.
- All six were rejected with `engineering command queue is full`. No operation ran and no device state was modified.
- This establishes a second actionable blocker: queue saturation or broken capacity/expiry accounting. Next source investigation must inspect pending-command enumeration, idempotency-key records, acknowledgement and expiry cleanup, queue bounds, and failure recovery. Do not clear unknown queued work or raise the limit without understanding what is pending.


## Correction — current main already contains the device-side fixes (2026-12-05)
- Cross-checking the canonical delivery plan's earlier sections corrected my initial diagnosis: PR #321's v2 model-import snapshot schema fix is already in main (§43.3), and main also contains the stale approval-proposal queue reclamation fix (§30.45).
- The handset's reported source revision `313c6a18908b653ef6075d48bfb08ac122aca477` is recorded as 70 commits behind main. The observed invalid snapshot and full command queue therefore need to be retested on a current installed build before any further source repair is proposed.
- Current source validation baseline: commit `ded1fc75f7b33fb9fa8e6128be0171c2ec28fa19`, Actions run `47520920117` success. The signed-release workflow is owner-only `workflow_dispatch`; it defaults to a signed candidate, not publication, and requires exact canonical/bundled delivery-plan parity.
- Corrected next sequence: synchronize canonical and APK-bundled delivery plan; validate that exact product commit; build signed candidate; install/update in place; then recheck direct snapshot, read-only command queue, GGUF import, native load and offline token generation. No duplicate fix or queue-clearing action until current-build evidence demonstrates it is still needed.


## 2026-12-05 — Fable architecture review, exact-main CI and signed candidate

### Architecture decision
- Reviewed the proposed persistent-individual architecture against the actual mainline tree. The adjudication is now canonical in delivery-plan §44.
- Keep the central model-independent continuity invariant, unified typed experience history, five logical memory domains, reversible/provenanced developmental updates, model-free continuity floor, visible/budgeted initiative and longitudinal build-SHA-bound acceptance tests.
- Modify the details: five stores are logical domains, not five mandatory databases; charging is an optimization window rather than a prerequisite; four drives are extensible initial categories; Tier 2 requires owner-controlled privacy boundaries; senses are staged, not abandoned.
- Correct predictor description: ExpectationStateEngine models person-scoped situation-to-successor-situation transitions; it does not predict literal next replies.
- Source audit found existing foundations: ExperienceRecord, MemoryConsolidationLoop, MemoryCorrection, ProvenanceLedger, SelfModel, graph/vector memory, social/relationship models, GoalPlanner, ExpectationStateEngine, local Moonshine ASR, Silero VAD and incremental TTS. Integration gaps remain: no demonstrated unified durable multimodal experience stream; LocalTurnJournal is text-only; MemoryConsolidationLoop processes per-session user statements through UserProfile's durability gate; ProvenanceLedger tracks derived artifacts; local ASR waits for completed utterances.
- No parallel feature track should distract from the physical offline-turn gate. Do not rebuild or duplicate the existing organs.

### CI validation
- Exact-main run #5523: 47525996808, commit 1c57ecd1179a8a1197c7db0754a0224057f631f0, completed success on 2026-12-05.
- All jobs passed, including six JVM shards, aggregate JUnit evidence, whole-repository audit, Android lint/debug build, authorization mutation sensitivity and disposable API 35 Android phone-twin instrumentation.
- This is strong CI/emulator validation, not physical handset acceptance and not proof of a real offline model turn on the owner's phone.

### Signed candidate
- Owner-authorized signed-release workflow #1055 dispatched with force_release=true, publish_release=false.
- Run ID 47530811927, target SHA 1c57ecd1179a8a1197c7db0754a0224057f631f0.
- It is building a production-signed candidate only; no GitHub release is being published.
- At last poll, the job was still building the Android tunnel client for both supported ABIs; no candidate artifact or signing verification result existed yet.

### Current phone evidence
- Direct bridge remains ready, tunnel transport connected, 21 capabilities, source revision 313c6a18908b653ef6075d48bfb08ac122aca477.
- Direct inspection snapshot still fails with Friday v2 model-import snapshot has an invalid shape.
- Legacy Live Inspection relay remains connected=false, enrolled=true, revoked=false.
- Do not conflate the connected direct bridge with the disconnected legacy relay. No pairing reset, data wipe, reinstall, permission change or model operation was attempted.
- The bridge advertises events.observe, but typed read-only command operations were previously rejected because the old device queue was full. Re-test only after a current compatible build is installed; do not enqueue more work on the saturated old build.

### Gate
The immediate gate remains one real offline local-model turn on the current production-signed candidate, with input, output and outcome durably recorded. CI success does not satisfy it. The direct bridge offers no package-install operation; a production-signed candidate must be verified before any in-place update. If Android requires an on-device installer confirmation, that is a genuine owner-side boundary; do not claim remote installation or bypass it.


### Release freshness correction — 2026-12-05
- Signed-release run #1055 was dispatched against `1c57ecd` before the Fable architecture adjudication was synchronized into the APK-bundled plan. The bundled-plan update `57e30498562952742ba1eec3a1c1df31113f5c0c` landed after that target.
- The release workflow's final freshness guard treats `mobile/` changes after the target as product changes and must withhold the stale candidate. Do not hand off or install an artifact from #1055 unless its metadata proves the expected source; expected result is freshness rejection.
- Exact-main build #5525 was automatically triggered for `57e30498562952742ba1eec3a1c1df31113f5c0c` at https://github.com/mhw77655-hue/Friday/actions/runs/47530909089. It is in progress across source audit, Android/native build, emulator instrumentation and six JVM shards.
- After #5525 succeeds, dispatch a new signed candidate against that exact verified commit with publication disabled.


### Research and gate review — 2026-12-05 (continued)
- Reviewed new 2026 on-device memory and inference work: the October 2026 on-device agent-memory survey, budget-curated agent memory (net value per byte, separate KEEP/SHARE/TRUST decisions), mobile KV-cache context management, and memory-pressure-aware on-device inference. Architectural implication: budget weights, KV cache, activations, retrieval and OS headroom together; govern memory retention/trust/sharing with provenance and user data-use rules. These are design inputs, not implemented Friday capabilities.
- Exact-main run #5525 (`57e30498562952742ba1eec3a1c1df31113f5c0c`): all six JVM shards, aggregate JUnit evidence and whole-repository source inventory/Kotlin audit passed. Android lint/debug build and disposable phone-twin instrumentation remain in progress at last poll. Overall run is not yet passed.
- Signed candidate #1055 remains in progress against stale SHA `1c57ecd`; do not hand off or install it. Its final guard/result must be checked. A fresh signed candidate must follow exact-main validation.
- Source audit found a concrete durability defect in `LocalTurnJournal`: bounded text-only JSONL; executor uses `DiscardOldestPolicy`, so queue saturation can silently drop the oldest pending write; `logTurn` returns before persistence and provides no durable acknowledgement. It cannot be treated as the authoritative lossless experience stream. Required fix: stable event IDs/typed envelopes, visible bounded backpressure or rejection, durable append acknowledgement for gate-critical events, and tests for saturation, process death/restart and retention compaction. Preserve bounded storage; do not replace it with unbounded RAM or storage.


### Production-signed candidate 1.0.1056 — 2026-12-05
- Latest main revision at candidate build: `43dfd8268bc501a1b13be2fdd22130f7234ef712` (docs-only advancement after exact-main CI #5525 at `57e3049`; release workflow's CI-verified ancestry and Android product freshness gates passed).
- Signed release run #1056: `47532319539`, completed success. Inputs: `force_release=false`, `publish_release=false`; no GitHub release published.
- Workflow version `1.0.1056` / versionCode `2056`; application ID `ai.friday.assistant`; update mode `same-signature-in-place`.
- APK signature verified with APK Signature Scheme v2, one signer, RSA 4096; pinned release certificate SHA-256 `fd84811f911585d8152dc2bfff700d8fce36d5a07df392be89f91d5646a6d1b8` matched. Final Android source freshness check passed.
- Candidate artifact: `friday-signed-release-1056`, artifact ID `15938058002`, 69,817,282 bytes, artifact ZIP SHA-256 `28b50b45e43051a14e23c81af35bcf049c5fb6a6421f222e7862c5485b4aba41`; expires 2027-01-04. The archive includes APK, metadata JSON (with APK SHA-256) and checksum file. Artifact URL: `https://github.com/mhw77655-hue/Friday/actions/runs/47532319539/artifacts/15938058002`.
- Separate run #1057 (`47532522988`) appeared pending/in progress on the same SHA while #1056 completed; it is redundant and not required for the candidate. Do not hand off both or treat duplicate builds as additional validation.

### Physical handset update boundary — 2026-12-05
- Direct Friday bridge health is still ready with connected tunnel transport and 21 capabilities, but packaged handset revision remains stale `313c6a18908b653ef6075d48bfb08ac122aca477`.
- The v2 inspection snapshot still fails with `Friday v2 model-import snapshot has an invalid shape`. The legacy relay remains enrolled but disconnected (`connected=false`, `revoked=false`).
- The current capability manifest exposes bounded UI inspection/actions only inside Friday's own package; it has no package installer or arbitrary APK delivery operation. `friday_submit_task` can submit an engineering proposal, but proposals are approval-gated and the old queue previously rejected commands as full. Do not attempt a cross-package installer action or bypass Android's user confirmation.
- Therefore the production candidate is built and cryptographically verified, but cannot be installed remotely using the currently available bridge. Physical handset update and real local-model inference remain unverified; no user/device data was wiped and no pairing reset was attempted.


### Fresh exact-main validation and signed candidate — 2026-12-05 (latest)
- Mainline validation #5530 (47535153775) completed successfully for merged journal repair commit da5c0704874c0d59d2217d95a0808d631a34c5b0. Verified job results: all six JVM shards and aggregate JUnit evidence passed; whole-repository source inventory/Kotlin audit passed; Android debug build and lint passed; ARMv8 offline inference worker and Android tunnel compiled; disposable Android phone-twin boot/instrumentation passed; verified debug artifact promotion passed.
- Production-signed candidate run #1057 (47532522988) completed successfully against 43dfd8268bc501a1b13be2fdd22130f7234ef712. The release workflow's CI-verified-mainline, bundled-plan parity, signing-secret, Android product freshness and final source freshness checks passed. Main advanced to 5d728c81f during the run, but the workflow confirmed there were no Android product/build-input changes after the target commit.
- Candidate metadata: application ID ai.friday.assistant; version 1.0.1057, versionCode 2057; update mode same-signature-in-place; APK SHA-256 35dd83154ab1c31f975be0958d189f9a5963959e6c8170ee365bdd320b54ef7a; pinned release certificate SHA-256 FD84811F911585D8152DC2BFFF700D8FCE36D5A07DF392BE89F91D5646A6D1B8 matched. APK signature verification passed (APK Signature Scheme v2, one RSA-4096 signer).
- Artifact friday-signed-release-1057, ID 15937324389, 69,817,281 bytes; ZIP SHA-256 c90997a091aab83acfcade2cbf84829a36dae9a736ae2a6b194e200b2b468edc; expires 2027-01-04. Artifact page: https://github.com/mhw77655-hue/Friday/actions/runs/47532522988/artifacts/15937324389. Downloaded archive and independently checked its contents: APK SHA-256 matches metadata and checksum file.
- No GitHub release was published; the workflow explicitly skipped the publish step and retained the signed APK as a workflow artifact. Configuration discrepancy to investigate: the browser dispatch left both force_release and publish_release unchecked, but the signed job log reported environment FORCE_RELEASE=true and PUBLISH_RELEASE=false. No publication occurred, but verify the workflow input/default mapping before the next dispatch.
- Physical handset remains the acceptance blocker. Direct bridge health remains ready (21 capabilities, tunnel connected) but handset source revision is still 313c6a18908b653ef6075d48bfb08ac122aca477; the direct inspection snapshot still fails with invalid v2 model-import snapshot shape; legacy relay remains disconnected but enrolled. The bridge has no package-installer operation. No remote install, user confirmation, or actual offline inference has been claimed.
- Next required evidence: owner-confirmed in-place install of signed candidate 1.0.1057, then fresh snapshot/queue health, local model inventory/import/activation, actual multi-turn generation with network disabled, event-journal persistence after restart, and resource/thermal/latency measurements. Only after this gate should the broader developmental-loop battery be treated as physically demonstrated.
