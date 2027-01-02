# Friday Builder gate: extracted algorithms and limitations

**Status:** design and experimental script. Not an enforced CI security boundary.

This document extracts useful mechanisms from Claude's original `FRIDAY_BUILDER_PLAN.md` and `friday-gate.sh`. It is subordinate to `.ralph/FRIDAY_DELIVERY_PLAN.md`.

## Retain

1. **Test-first task contract.** For behavior changes, define an acceptance test before implementation, run it against the baseline and capture the intended failing result, then implement and rerun it. For docs/refactors/build metadata, use an appropriate deterministic check rather than forcing a meaningless behavioral test. The shell gate does not execute tests and cannot prove the red phase; it only flags some diff-integrity risks.
2. **Test integrity diff.** Inspect base-to-head Git changes for deleted/moved tests, newly skipped tests, suspicious assertion removal and edits to protected acceptance-test material.
3. **Protected-path policy.** Require separate owner authorization and independent review for CI/workflow, gate, signing, permissions and security-boundary changes.
4. **Production-to-test traceability.** A production behavior change must name the production entry point and the test that exercises it. Static path matching can flag omissions but cannot prove reachability.
5. **Scope budget.** Enforce a configurable changed-line/file budget; split oversized tasks or require an explicit exception with rationale.
6. **Single-worker lease.** Acquire an atomic task/workspace lock before editing; include owner, task ID, expiry/heartbeat and fencing token so stale workers cannot write after lease loss.
7. **Durable stage checkpoints.** Persist task ID, attempt, base/head SHA, stage, last side effect and redacted diagnostic before/after provider calls, commits, CI dispatch and PR creation. Reconcile ambiguous outcomes before retrying.
8. **Three-attempt circuit breaker.** Count actual failed attempts, preserve exact error/commit/log references, mark blocked and stop. A quota pause or infrastructure outage should be classified separately from an implementation attempt; never evade the cap by changing model.
9. **Exact-head independent review.** Review the same immutable SHA that CI tested. Reviewer must not be the author or merely another turn in the same agent session.
10. **Owner-controlled promotion.** CI can produce candidate artifacts; owner approval gates main promotion, signing/release and physical acceptance.

## Do not treat as proven algorithms

- Assertion-line counting is a weak heuristic; tests may use property checks, fakes, snapshots, custom matchers or non-assertion oracles.
- Regex detection of `Fake`, `Mock`, `Stub`, `TODO` or `NotImplementedError` has false positives and false negatives.
- A newly added file under an `acceptance` path does not prove it invokes the installed app's real production path.
- A file-path allow/deny list cannot establish semantic safety.
- A green build or passing gate does not prove the APK works on the phone.
- A 600-line limit is a task-sizing heuristic, not a quality metric.

## Known defects/limitations in the supplied first draft

- Its path patterns only recognize selected `src/test` and `src/androidTest` layouts; Friday may have tests elsewhere.
- Acceptance-test detection depends on the `acceptance` segment appearing in the expected test path.
- It compares textual assertion counts and can be bypassed by equivalent-looking edits.
- Its production source pattern is limited to `src/main` pathspecs.
- The original draft had no checked-in fixture suite. This PR adds 12 Git-backed regression fixtures in `tools/friday-builder/test_friday_gate.py` for a clean pass, missing acceptance coverage, production deletion without acceptance coverage, test deletion, a tab in a test filename, skip annotations, assertion reduction, protected workflow edits, Android manifest protection, fake production placeholders, post-introduction acceptance edits and scope limits. These run through a dedicated, unprivileged `pull_request` workflow (`.github/workflows/friday-gate-fixtures.yml`) that has only `contents: read`, does not access secrets, pins `actions/checkout` to a full commit SHA, validates shell syntax and runs the fixture suite. The dedicated fixture workflow is the only workflow that executes this gate suite. The Android build separately syntax-compiles Python files and runs other Python tests; it does not execute these gate fixtures. This is useful coverage, not exhaustive proof of every path, false-positive or shallow-history boundary.
- It does not run a newly added acceptance test against the base revision, so it cannot prove test-first red/green behavior; the task runner and CI must capture that evidence separately.
- The supplied workflow was at repository root, while its instructions and script invocation expected `.github/workflows/friday-gate.yml` and `scripts/friday-gate.sh`.
- The workflow used a mutable `actions/checkout@v5` tag. Before any activation, pin third-party actions to verified full commit SHAs, minimize permissions, and verify exact base/head SHAs.
- The gate must inspect PR content as data only. Never execute PR-controlled code in a privileged `pull_request_target` job. GitHub explicitly warns that checking out/building/running untrusted PR code in that context can expose secrets and write-capable tokens: https://docs.github.com/en/actions/reference/security/securely-using-pull_request_target

## Activation criteria

Do not wire this script as a required check until:
- fixture-driven tests cover every rule and known false-positive boundary;
- shell/path handling is tested, including unusual filenames and rename/move behavior;
- base and head are immutable SHAs;
- workflow action dependencies are SHA-pinned and least-privilege;
- an unprivileged/isolated PR run demonstrates the intended trust boundary;
- the exact Friday PR run and required-check configuration are verified.

Until then this script is an experimental reviewer aid only.
