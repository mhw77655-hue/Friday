# Claude GitHub capability gateway

Status: implementation candidate in PR #556; not merged, built, or runtime-verified.

## Purpose

Claude reaches GitHub through Friday's authenticated MCP command. Friday owns the GitHub credential and executes repository operations locally on the phone. Claude never receives the token.

## Capability surface

The typed tools remain for common tasks and bounded inventory. The additional `claude.github.api` operation exposes the GitHub REST API under the already owner-approved repository root. This makes repository endpoints available without continually adding a bespoke Friday operation for every GitHub resource.

Arguments:
- `method`: GET, POST, PUT, PATCH, DELETE.
- `endpoint`: relative path below `/repos/{owner}/{repo}`; no absolute URL, leading slash, query string, fragment, traversal, encoded path or control characters.
- `query`: up to 20 scalar query parameters.
- `body`: JSON object up to 128 KiB.

Response:
- HTTP status and success flag.
- Parsed JSON object/array where possible.
- Bounded text fallback.
- Explicit `credential_exposed=false`.

## Authorization

- GET requires Claude Companion enabled + GitHub read consent.
- Mutations require GitHub read + write consent.
- Actions endpoints, Git database writes and workflow-file writes require the separate workflow-write grant.
- Direct PR merge endpoints are rejected; existing owner-tap merge approval remains authoritative.
- Release publication is rejected by the generic gateway and remains owner-controlled.
- GitHub itself enforces the actual fine-grained PAT / GitHub App permissions. A 403 is reported as a permission failure, never bypassed.
- Repository selection must pass Friday's on-device owner-approved repository allowlist.

## Security limits

- No arbitrary host or arbitrary URL.
- No cross-repository REST path; the endpoint is rooted to the selected approved repository.
- No credential in tool arguments, results, logs or model context.
- Bounded method, path, query count, request body and response size.
- Path traversal and encoded-path tricks rejected before network I/O.
- Destructive/high-impact merge and release actions remain owner-controlled.
- The GitHub token remains in Android Keystore-backed storage.

## Important scope boundary

This exposes the repository-scoped REST API, not every account-level GitHub surface. Account/org administration, repository creation, billing, enterprise settings and GraphQL are not included in this first gateway. These require distinct endpoint families, explicit account scopes and additional approval policy. The owner-approved repository list must be populated for each additional repository.

## Verification required

1. Node tests: discovery, argument validation, traversal rejection, method constraints and query/body limits.
2. Android JVM tests: independent read/write/workflow grant behavior.
3. Full Android compile, Android Lint and instrumentation.
4. Deploy the updated Live Control MCP server and verify Claude `tools/list` includes `claude.github.api`.
5. Real `tools/call` against a read endpoint, then a controlled write on a disposable branch; confirm token never appears in the MCP response.
6. Verify 403 for a deliberately under-scoped GitHub credential and verify no merge/release bypass.
7. Only then mark Claude's GitHub bridge as operational.

## Current known limitation

This candidate does not yet prove the user's configured GitHub credential grants all desired repository permissions. It only makes the complete repository REST surface available subject to the credential's actual permissions and Friday's owner grants.
