# Friday evidence-first multi-agent repair protocol

**Purpose:** let ChatGPT, Claude, Gemini and Friday reason over the same failure without pretending they share private conversations or allowing an agent to certify its own patch.

## Shared mailbox and authority

- GitHub Issues are the durable discussion thread for a distinct failure fingerprint. Each case records the exact workflow run, commit SHA, failed jobs/steps and retained artifact names.
- Obsidian/Friday memory may hold an approved summary and links; GitHub Actions and the issue preserve the engineering evidence trail.
- Any agent with authorized GitHub access may read the case and add a separate review comment. Gemini can participate by opening the shared issue link and replying there; there is no assumed consumer-app API or automatic Gemini invocation.
- Friday is the device evidence collector and, where the installed build supports it, the local execution/repair coordinator. It must not convert an unverified suggestion into a completed task.
- The owner retains approval for protected changes, permission changes, signing/release, data export and physical-device actions.

## Owner offline: normal operating state

- **Owner presence is not a health signal.** Do not poll for an owner heartbeat or infer a product, device, network, or worker failure because the owner is offline, the app is closed, or the tablet is powered down.
- Do not impose acknowledgement deadlines on the owner. An unanswered question means `WAITING_FOR_OWNER`, not a failed task.
- Tasks requiring owner approval stay durably queued and resume only after the required authorization is actually received. Do not repeatedly ask, retry the protected action, or escalate merely because time passed.
- Diagnostics may continue only within existing permissions and resource budgets. They record evidence and queue safe work; they do not expand permissions or perform owner-only actions.
- Use bounded retry/backoff and a circuit breaker for worker/network failures. A retry is allowed only when its preconditions changed or a transient failure is classified; never spin on an unchanged failure.
- The workflow creates one issue per stable failure family (workflow + failed jobs/steps), independent of commit SHA. Repeated failures across later commits are correlated to the same open case without duplicate issues, comments, @mentions, or absence-based escalation. Each exact run and SHA remains inspectable in GitHub Actions.
- A materially different failed job/step or a previously closed case can create a new diagnostic case. A failure case is not automatically a release blocker until its impact is classified.
- GitHub's own notification preferences remain under the owner's control; this workflow does not @mention the owner or implement a paging channel.

## Required reviewer response

Every agent comment must use these headings:

1. **Agent / session reference**
2. **Exact SHA inspected**
3. **Observed facts** — file paths, line numbers, test names, log or artifact references
4. **Hypotheses** — explicitly marked, with a falsification test for each
5. **Root-cause candidate** — do not claim root cause until reproduced
6. **Minimal patch proposal**
7. **Regression test first** — exact test and the failure it should demonstrate before the fix
8. **Verification plan** — JVM, instrumentation, emulator, service, and physical-device checks as applicable
9. **Risks / security / compatibility**
10. **Confidence and dissent**

A response that lacks the exact SHA, evidence, or falsification plan is advisory only.

## The repair loop

1. **Capture:** collect exact run ID, SHA, failed job/step, sanitized logs, JUnit XML, emulator screenshots/hierarchy and relevant phone diagnostics. Keep private device data local.
2. **Reproduce:** check out the exact failing SHA in an isolated worktree/branch. Run the failing test unchanged. If it does not fail, record that and investigate environment drift; do not invent a reproduction.
3. **Consult in parallel:** ask independent agents to review the same packet. Give one the implementer perspective, one the adversarial-review perspective, and one the verifier perspective. Rotate roles; provider identity does not imply correctness.
4. **Reconcile:** compare agreement and disagreement. The integrator must explain why a hypothesis is accepted or rejected and cite the test or source evidence.
5. **Patch:** write the regression test first, confirm it fails for the expected reason, then implement the smallest safe, reversible fix. One candidate branch per repair.
6. **Verify outside the model:** run targeted tests, full relevant JVM suite, service tests, lint, APK build, emulator UI walk-through, database/state assertions, crash/log checks, and physical Tab A7 checks where the claim requires them.
7. **Review independently:** an agent that proposed or authored a patch cannot be its sole verifier. Re-run tests on the exact final SHA.
8. **Deliver:** publish a signed installable build with versionCode only after the required CI gates. Record source SHA, artifact SHA-256, test run IDs, versionCode and limitations. Physical acceptance remains a separate status.
9. **Learn:** add the bug as a permanent regression test, update the objective ledger and add a concise Obsidian knowledge entry only after evidence is verified.

## Evidence ladder

- **E0 — assertion:** model or human says it works. Not accepted as proof.
- **E1 — source:** implementation and tests exist on a named SHA.
- **E2 — deterministic CI:** tests/lint pass on that exact SHA.
- **E3 — runtime emulator:** installed app executes the workflow; state and UI postconditions are inspected.
- **E4 — enrolled phone:** Friday phone reports the exact installed source revision and fresh diagnostics; actions are exercised on the actual device.
- **E5 — owner acceptance:** owner confirms the real workflow on the target device.

Never promote an item to a higher evidence level without the corresponding artifact.

## What this protocol does not do

- It does not call ChatGPT, Claude or Gemini APIs, scrape consumer apps, reuse cookies, or bypass subscriptions.
- It does not give GitHub Actions a paid model endpoint. Public-repository Actions are used for deterministic build/test/metadata collection only.
- It does not let an agent merge, release, alter credentials, or perform unrestricted device actions.
- It does not turn an emulator pass into physical Tab A7 proof.
