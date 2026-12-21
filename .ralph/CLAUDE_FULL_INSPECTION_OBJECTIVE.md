# Objective: Claude can inspect the complete Friday connection

**Status:** In progress — implementation and phone verification are not complete.

## Outcome

After the signed Friday update is installed and the owner asks Claude to inspect the new connection, Claude can produce an evidence-based inspection of the live phone and the entire Friday repository. It must know what is verified, what is wrong, what is only a heuristic lead, and what it cannot inspect.

## Required coverage

- Live connection identity: installed version/versionCode/source revision, snapshot freshness, deployed MCP manifest hash/version and operation list, backend deployment revision where exposed, and owner-grant boundaries. Cross-check the runtime-verification flag against model/runtime status; contradictory readiness claims require an end-to-end generation test.
- Phone read surfaces: tasks, objectives, system graph, model/runtime state, diagnostics, failures, process exits, recent events, and privacy-safe updater state (staged/pending candidate identities, progress, post-install health check and failed-recovery evidence).
- Repository: size/license/lifecycle metadata; every branch, issue, pull request, issue comment, review, inline review comment, commit comment, release/asset, workflow, run, paginated job and step, complete bounded log range, artifact and repository commit history.
- Source tree: every directory, module/package, native/build file, manifest, permission, resource, dependency manifest/lockfile, plan, spec, objective/ledger, documentation file and test; record dependency versions/licenses and identify referenced external repositories/services, marking inaccessible dependencies not examined.
- Tests: assertion, failure sensitivity, fixture/stub versus real integration, and reachability from the shipped production entry point.
- Cross-checks: installed revision versus live main, CI run SHA versus tested source, and source-only versus CI-only versus phone-verified status.

## Implementation

1. Expose a paginated read-only `claude.github.inventory` operation for branches, all-state issues/PRs, comments/reviews, releases, workflows/runs, artifacts, PR files/commits, full repository commit history and commit comments; expose repository size/license/lifecycle metadata through `claude.github.status`.
2. Add page-aware repository tree listing and bounded line-range reads for large files.
3. Keep all GitHub reads behind the existing Claude GitHub-read grant and Friday's encrypted repository credential. No new write permissions.
4. Update the Friday Engineering skill and MCP tool description with the mandatory full-inspection procedure.
5. Keep memory content, device package inventory and UI inspection behind their separate owner grants. Never use shell, arbitrary file access, or signing/release privileges for inspection.

## Acceptance

- Every inventory endpoint is tested, pagination works for workflow jobs and steps, log ranges return line/continuation metadata, artifact files can be listed and allowlisted text entries read in bounded line ranges, comments/logs/artifact text are secret-redacted, and file chunks include line/continuation metadata. Binary artifact contents and archives beyond the documented size bounds remain not examined. After installation, exercise each resource family with the live encrypted credential and record exact 401/403/404/rate-limit gaps; a configured-token indicator is not proof of effective permissions.
- Android policy tests prove inventory is blocked without the Claude master switch or GitHub-read grant.
- Service tests prove the operation is read-only, bounded, paginated and uses the updated v5 manifest.
- Full Android CI passes, including JVM shards, source audit, debug APK, disposable phone twin, lint and release-build gates.
- The found/examined/not-examined coverage ledger is maintained at `.ralph/FRIDAY_COVERAGE_LEDGER.md` on `audit/friday-full-coverage-20261221` (or a replacement dedicated `audit/...` branch), never on `main`.
- The existing Railway-backed MCP service automatically deploys the merged `services/friday-live-control-v2/**` change; its deployment reaches `SUCCESS` and the live health/manifest response matches the merged repository.
- A signed in-place update is installed without uninstalling Friday or losing app data.
- After installation, Claude imports/reloads the updated `skills/friday-engineering` skill, enumerates all supported pages and produces a coverage ledger. Each phone check is labelled run/not run; inaccessible surfaces are marked not examined with the exact reason.
- The existing ChatGPT `/mcp` manifest and authorization behavior remain unchanged.

## Reporting and execution

Hold findings while completing Phases 1–4; do not substitute progress narration or a plan for the work. After Phase 4, send one consolidated report in this exact order: (1) top 10 ranked findings with evidence, impact and cost; (2) coverage ledger summary with found/examined/not examined counts and explicit gaps; (3) the first Phase 5 objective being executed. Then begin Phase 5 immediately without waiting for another prompt.

## Evidence discipline

Automated source-audit findings are leads, not confirmed defects. Verify them against actual source and production reachability. A green CI run is not proof of phone behavior. Claude's artifact reader downloads only bounded ZIPs and reads allowlisted text entries; binary contents and archives over the 8 MiB compressed / 32 MiB expanded bounds remain not examined. Do not claim APK/DEX/native/image/PDF internals were reviewed. File line ranges bound returned text, but GitHub's Contents API still transfers the whole blob before Friday slices locally; avoid duplicate reads and mark files not examined if the API size/response limit prevents access. Do not claim complete inspection while any page, file, artifact, test, workflow or permitted phone surface remains unexamined.
