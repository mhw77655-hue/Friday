---
name: friday-project-fastlane
description: "Use to accelerate Friday engineering safely: discover tools on demand, batch read-only inspections, test-first implementation, systematic debugging and evidence-based verification."
---

# Friday Project Fastlane

Use this skill whenever changing Friday, its Android runtime, cloud services, GitHub workflows or connected-device integrations.

## Tool use

1. Call `friday_tool_search` with the narrow capability needed. Do not load the entire capability inventory unless doing a full audit.
2. Use `friday_engineering_batch` for up to eight independent read-only operations. It is sequential on the phone and returns compact results. Never put mutations in a batch.
3. Use `friday_engineering_command` for one owner-authorized mutation.
4. Use `friday_tablet_control` for Galaxy Tab A7 status and bounded typed actions. Local voice can cancel an active tablet batch out of band; chat-side cancellation is not yet exposed.
5. Keep ChatGPT, Claude and local voice permissions separate. Never infer a grant from tool visibility.

## Implementation discipline

- Read the actual production entry point and all code it reaches before editing.
- State the observed defect and the exact evidence that demonstrates it.
- Add the regression test first and observe it fail.
- Make the smallest change that fixes the observed defect.
- Run the focused test, then relevant module tests, then the full workflow matrix.
- Review the diff independently for security, scope, concurrency, privacy and compatibility.
- Verify the exact head commit and exact workflow results before claiming success.
- Record source, CI, deployment, installed-build and physical-device evidence separately.

## Debugging

- Reproduce before diagnosing.
- Preserve the exact error and failing commit.
- Trace the failure through the real production call path.
- Do not treat a timeout, missing permission or unavailable device as a code defect without evidence.
- Convert every confirmed defect into a regression test.
- Do not retry blindly or suppress failures.

## Parallel work

- Parallelize independent repository reads, research and isolated test shards.
- Serialize writes to the same branch, state store, device command queue or release identity.
- If no independent agent runtime is available, do not claim that subagents were dispatched.

## Efficiency

- Prefer tool search and read-only batching over repeated full-context calls.
- Filter and aggregate results before returning them to a model.
- Keep screenshots and binary payloads out of text batches.
- Preserve durable session lineage, decisions and task receipts.
- Never trade away authorization, auditability or verification to reduce latency.

## Stop conditions

Do not merge, release or report completion while tests fail, exact-head CI is incomplete, owner grants are missing, or required physical acceptance has not been performed.
