# Friday Builder: free-only plan

**Goal:** the tablet Builder turns small tasks into verified PRs unattended. You check once a day. Cost: nothing.

**The one rule:** models write code. They never decide whether it passed.

## Shape

```
You + free ChatGPT/Claude chats
        │  task + failing test
        ▼
GitHub: queue, attempts, branches, checks, APK
        ▲                          │
        │ PRs                      ▼ candidate APK
Tablet Builder (free models)    Your phone
```

The phone and tablet never connect. GitHub carries everything, so PR #714 (phone-to-tablet link) does not block the Builder. Park it.

## What changed from the last plan

| Before | Now |
|---|---|
| Subscription-backed OmniRoute | Keyless free models only |
| OmniRoute required | Off by default |
| Checkpoints on the tablet | State in GitHub, so a dead tablet loses nothing |
| AI review as verification | Checks are verification, AI review is advice |
| No auto-merge | Auto-merge into `next` only, `main` is yours |
| More plan sections (#722) | Start on #723 |

## 1. Look at the tablet first

Run this where the Builder runs, and keep the output:

```bash
getprop ro.build.version.release
free -h; df -h "$HOME"
opencode --version; opencode models
ps -A -o rss,args | grep -Ei 'opencode|omniroute|node' | grep -v grep
```

Keep whatever agent and scheduler already work. Do not build a second Builder.

## 2. Models

- Use OpenCode's built-in free models. They need no key.
- Connect no paid account or subscription anywhere the Builder can reach. That guarantees zero spend better than any setting.
- The free list rotates. Pick from `opencode models` and try the next one on any error.
- Always set a time limit, because a headless run can hang after an API error.

```bash
# Replace the names with free ones that `opencode models` shows today
for m in MODEL_ONE MODEL_TWO MODEL_THREE; do
  timeout 45m opencode run --auto -m "$m" "$(cat BUILDER.md)" && break
done
```

- Free models may train on what you send. Keep keys and personal data out of the repo, logs and prompts.
- If the OpenCode free list dries up, add OmniRoute with free providers only.

## 3. Tasks: tests come first

Spend your limited ChatGPT and Claude messages here, not on code. Once a week, have them cut the next goal into small tasks, each with one acceptance test.

For each task:
1. Open an issue with the label `builder:ready`: goal, and what is out of scope.
2. Create branch `task/<issue number>` from `next`, and add the test in an `acceptance/` folder under the module's tests.
3. The test must drive the real app entry point. A test that builds its own copy of the engine can pass while the shipped app never uses the code.

## 4. Standing instructions (save as BUILDER.md)

```
You are Friday's Builder. One task per run.

0. Finish old work first. For each builder:working issue: if its PR merged, close the issue. If its checks failed, fix from the log (that is one attempt) and end the run.
1. Take the oldest open builder:ready issue. None: say so and stop.
2. Relabel it builder:working. Check out task/<issue number>. No acceptance test there: comment "needs test", relabel builder:blocked, stop.
3. Read the test, then only the code it needs.
4. Make it pass. Change nothing in acceptance/, .github/, signing files or scripts/friday-gate.sh.
5. Connect the code to the real app path. A class nothing constructs is not done.
6. Push, open a PR into next, turn on auto-merge. GitHub decides whether it passed.
7. After 3 failed attempts, comment what you tried, relabel builder:blocked, stop. Use a different model for each attempt.
8. Never push to next or main. Never merge by hand.
```

## 5. Checks

Every PR into `next` must pass:
- the existing build and tests
- `friday-gate`: blocks deleted, skipped or weakened tests, edited acceptance tests, CI or signing changes, fakes in production code, code with no new acceptance test, and diffs over 600 lines

An optional second free model may comment on the diff. It cannot approve anything.

The gate catches common cheats, not all of them. Read the diff of anything that touches memory or identity.

## 6. Setup once

1. On `main`, add `scripts/friday-gate.sh` and `.github/workflows/friday-gate.yml` (new files).
2. Create `next` from `main`.
3. Make the build and tests run on PRs into `next`.
4. Protect `next`: require `gate` and the build checks, then allow auto-merge.
   **If GitHub will not let you require checks (private repo on the free plan), delete "turn on auto-merge" from step 6 of BUILDER.md and merge by hand.** Otherwise untested code can merge.
5. Sign candidate APKs with one fixed key, so updates install over Friday without wiping her memory.
6. Create labels `builder:ready`, `builder:working`, `builder:blocked`.
7. In the terminal: `termux-wake-lock`, and turn off battery optimisation for it.
8. Schedule a run every 3 hours, never two at once.

## 7. Your daily check

1. Look at merged and blocked tasks.
2. Install the newest candidate APK and talk to her.
3. Good: merge `next` into `main`. Bad: open a task with a test that reproduces it.
4. Blocked task: paste the failure into free ChatGPT or Claude and ask for a smaller task.

## 8. If the tablet cannot cope

A Tab A7 is a small machine, and Android may kill long jobs. If runs keep dying with OmniRoute off, run the same BUILDER.md from a scheduled GitHub Actions workflow (free for public repos). Use one host at a time. Nothing else changes, because the state is in GitHub.

## First success

One task goes from issue to merged PR while you sleep, and the APK from it answers you on your phone.
