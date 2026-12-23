# Claude-through-Friday Operator Coverage Ledger

Audit branch: `audit/claude-business-operator-20261223`  
Feature branch: `feat/business-site-artifacts-20261223`  
Draft PR: https://github.com/mhw77655-hue/Friday/pull/556  
Scope: the requested Claude GitHub / website / phone operator work. This is not the complete Friday product audit.

## Current evidence

- GitHub server workflow run **51273679658** (Friday Live Control v2) completed successfully at commit `8982d07b0d91446930d5624fefd7d458017cacf4`.
- The current feature branch has additional commits after that run; those later Android changes still require the latest full build.
- Draft PR #556 is not merged. No main-branch write, merge, release or phone installation has been performed.
- No physical phone verification has been performed in this audit.

## Ordered requirements

| Order | Requirement | Status | Evidence / limitation |
|---|---|---|---|
| 2 | Continue commits on an existing candidate branch | Implemented in source; CI test added | Existing candidate head becomes the parent of the next commit; branch update is non-force fast-forward. The previous stale-commit early return was removed. |
| 4 | 1 MiB/file, 5 MiB/commit, 100 files | Implemented in source; CI pending | Limits are enforced in the Android publisher and MCP validator. The live command envelope remains deliberately small; large files must use on-device references/shared-item IDs rather than be pasted through Claude. |
| 5 | Replace, append, create, rename, delete by reference | Implemented in source; CI pending | Friday fetches the current file from the selected branch and applies bounded instructions locally. Replace requires exactly one match. Rename refuses an existing destination. |
| 10 | Share sheet and clipboard; list and commit by ID | Implemented in source; CI pending | Android Share intake accepts text, common documents, photos and binary files. Business Inbox exposes IDs. Claude can list metadata and commit an item by ID; bytes stay on Friday. Clipboard import requires an explicit user tap. |
| 1 | Owner-approved repositories | Implemented in source; CI pending | Android UI persists an allowlist; GitHub client derives the API root and PR owner from the selected repository. The fine-grained token must also include that repository. The primary Friday repo remains pre-approved. |

## Additional work started

- Static website artifact storage, SHA-256 verification, safe path policy, isolated local preview and owner-controlled ZIP export were added to the feature branch.
- Claude can list website artifacts, read/write bounded text files, attach inbox media, request a local preview and prepare an export.
- External UI scope is being expanded from Friday-only to explicitly approved Chrome / Files packages on the isolated virtual display. External-app screenshots are suppressed so visible keys or private content are not copied to Claude. Latest Android build and physical-device verification remain pending.

## Not yet implemented or verified

- Create the private `sites` repository. The connected GitHub action set available in this session has no repository-creation operation; the dynamic repository support is ready, but a private repo cannot be created through the available connector.
- Copy files between branches and repositories.
- Fetch a URL directly into a repository file.
- Create/delete branches; create/comment/close/merge PRs; create/comment issues. Destructive operations and merging remain intentionally unavailable until an owner-tap approval path exists.
- Generic workflow dispatch, workflow re-run, artifact download into Friday, and workflow editing end-to-end. Existing inventory/log-reading and the owner-granted workflow-edit gate are not equivalent to full workflow operation.
- Durable offline command queue beyond the current 120-second command freshness window.
- Cloudflare Pages deployment workflow. Do not deploy customer site content from the public Friday repository; this belongs in the requested private `sites` repository.
- Gemini key entry and prompt-to-commit workflow. It is not implemented; the project-wide zero-cost/on-device constraint needs to be reconciled with this cloud API request before implementation.
- Final signed APK, versionCode, install offer, and phone verification.

## Safety invariants

- Claude never receives the GitHub token or Cloudflare token.
- Candidate writes target a separate branch and PR, not `main`.
- Workflow edits require the separate owner workflow-write grant.
- Secret-like paths and keystore/signing paths are rejected.
- Shared file bytes are read and committed by Friday; Claude receives IDs and metadata.
- Website preview disables JavaScript, file access and remote subresources.
- External app UI actions require the global Friday UI grant plus package approval. Password fields and consequential actions remain blocked/confirmation-gated.
- Merge, install, spend, and deletion of pre-existing user work remain owner-controlled.

## Step log

1. Inspected the actual GitHub publisher, Claude operation dispatch, MCP allowlists/contracts, Android share intake, Business Inbox schema, and UI operator.
2. Reproduced the existing-branch stale-return defect from the implementation and changed the commit parent to the current candidate head.
3. Raised bounded commit limits and opened draft PR #556.
4. Added local reference edit operations and regression tests.
5. Added owner-approved repository storage and dynamic API routing.
6. Extended share intake to common files and photos; added clipboard import and visible inbox IDs.
7. Added Claude inbox list/commit-by-ID operations, including binary base64 blob upload performed on-device.
8. Added approved-app UI scope and launch support; external screenshots are suppressed.
9. Fixed server test failures discovered by CI: stale manifest hash, workflow permission test expectations, read-only classification for shared-item listing, sensitive-path matching, and package-name regex escaping.
10. Latest server workflow run 51273679658 passed. Full Android build for the newest feature-branch head remains pending.

Update this ledger whenever the feature branch or verification state changes. Never mark source-only work as phone-verified.
